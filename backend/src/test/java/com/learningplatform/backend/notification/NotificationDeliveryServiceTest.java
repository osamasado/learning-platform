package com.learningplatform.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {
        "app.notifications.enabled=true",
        // The background timer must not fire during the tests; they call the service directly.
        "app.notifications.poll-interval-ms=3600000",
        "app.notifications.staff-address=staff@school.test",
        "app.notifications.max-attempts=3"
})
@Transactional
class NotificationDeliveryServiceTest {

    @Autowired
    private NotificationDeliveryService deliveryService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationSettingsService settingsService;

    @Autowired
    private UserRepository userRepository;

    // The concrete type, so it replaces the one NotificationSender bean the admin controller also needs.
    @MockitoBean
    private ConfiguredNotificationSender sender;

    private void saveSettings(String senderName, boolean workerEnabled, int maxAttempts, String host, String from) {
        User admin = userRepository.findByEmail("delivery-admin@example.com").orElseGet(() -> userRepository.save(
                TestUsers.build("delivery-admin@example.com", "hash", Role.ADMIN, UserStatus.ACTIVE)));
        settingsService.update(admin, new UpdateNotificationSettingsRequest(senderName, workerEnabled, maxAttempts,
                "saved-staff@school.test", from, "", new UpdateNotificationSettingsRequest.Smtp(host, 587, "", null,
                        false, false, false), java.util.Map.of()));
    }

    @BeforeEach
    void resetSender() {
        reset(sender);
    }

    private Notification pending(String recipient, String replyTo, String subject, Instant createdAt) {
        Notification notification = new Notification();
        notification.setType(NotificationType.TRIAL_BOOKING);
        notification.setRecipient(recipient);
        notification.setReplyToEmail(replyTo);
        notification.setSubject(subject);
        notification.setBody("Body of " + subject);
        notification.setStatus(NotificationStatus.PENDING);
        notification.setCreatedAt(createdAt);
        return notificationRepository.save(notification);
    }

    @Test
    void sendsPendingNotificationAndMarksItSent() {
        Notification notification = pending("student@example.com", null, "Hello", Instant.now());

        int sent = deliveryService.deliverPending();

        assertThat(sent).isEqualTo(1);
        verify(sender).send("student@example.com", null, "Hello", "Body of Hello");
        Notification saved = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(saved.getSentAt()).isNotNull();
        assertThat(saved.getAttempts()).isEqualTo(1);
        assertThat(saved.getLastError()).isNull();
    }

    @Test
    void routesStaffNotificationsToTheConfiguredAddressKeepingReplyTo() {
        pending("staff", "visitor@example.com", "Trial request", Instant.now());

        deliveryService.deliverPending();

        verify(sender).send("staff@school.test", "visitor@example.com", "Trial request", "Body of Trial request");
    }

    @Test
    void doesNotSendSentOrFailedNotificationsAgain() {
        Notification sentRow = pending("a@example.com", null, "Already sent", Instant.now());
        sentRow.setStatus(NotificationStatus.SENT);
        Notification failedRow = pending("b@example.com", null, "Already failed", Instant.now());
        failedRow.setStatus(NotificationStatus.FAILED);
        notificationRepository.saveAll(java.util.List.of(sentRow, failedRow));

        assertThat(deliveryService.deliverPending()).isZero();

        verify(sender, never()).send(any(), any(), any(), any());
    }

    @Test
    void failureKeepsTheNotificationPendingUntilTheAttemptLimit() {
        Notification notification = pending("student@example.com", null, "Flaky", Instant.now());
        doThrow(new IllegalStateException("mail server down")).when(sender).send(any(), any(), any(), any());

        assertThat(deliveryService.deliverPending()).isZero();
        Notification afterFirst = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(afterFirst.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(afterFirst.getAttempts()).isEqualTo(1);
        assertThat(afterFirst.getLastError()).isEqualTo("IllegalStateException: mail server down");

        deliveryService.deliverPending();
        Notification afterSecond = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(afterSecond.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(afterSecond.getAttempts()).isEqualTo(2);

        deliveryService.deliverPending();
        Notification afterThird = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(afterThird.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(afterThird.getAttempts()).isEqualTo(3);

        // A failed row is never retried.
        deliveryService.deliverPending();
        assertThat(notificationRepository.findById(notification.getId()).orElseThrow().getAttempts()).isEqualTo(3);
    }

    @Test
    void aSuccessfulRetryClearsTheLastError() {
        Notification notification = pending("student@example.com", null, "Recovers", Instant.now());
        doThrow(new IllegalStateException("temporary")).when(sender).send(any(), any(), any(), any());
        deliveryService.deliverPending();

        doNothing().when(sender).send(any(), any(), any(), any());
        assertThat(deliveryService.deliverPending()).isEqualTo(1);

        Notification saved = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(saved.getAttempts()).isEqualTo(2);
        assertThat(saved.getLastError()).isNull();
    }

    @Test
    void oneFailingNotificationDoesNotStopTheOthers() {
        Instant now = Instant.now();
        Notification bad = pending("bad@example.com", null, "Bad", now.minusSeconds(20));
        Notification good = pending("good@example.com", null, "Good", now.minusSeconds(10));
        doThrow(new IllegalStateException("rejected")).when(sender).send(eq("bad@example.com"), any(), any(), any());

        int sent = deliveryService.deliverPending();

        assertThat(sent).isEqualTo(1);
        assertThat(notificationRepository.findById(bad.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationStatus.PENDING);
        assertThat(notificationRepository.findById(good.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void aSwitchedOffWorkerSendsNothing() {
        pending("student@example.com", null, "Hello", Instant.now());
        saveSettings("log", false, 3, "", "");

        assertThat(deliveryService.deliverPending()).isZero();

        verify(sender, never()).send(any(), any(), any(), any());
    }

    @Test
    void whileSmtpIsNotConfiguredNotificationsStayPendingWithoutUsingUpAttempts() {
        Notification notification = pending("student@example.com", null, "Hello", Instant.now());
        saveSettings("smtp", true, 3, "", "");

        assertThat(deliveryService.deliverPending()).isZero();

        verify(sender, never()).send(any(), any(), any(), any());
        Notification saved = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(saved.getAttempts()).isZero();

        saveSettings("smtp", true, 3, "smtp.school.test", "noreply@school.test");
        assertThat(deliveryService.deliverPending()).isEqualTo(1);
    }

    @Test
    void savedSettingsWinOverThePropertiesForTheStaffAddressAndAttemptLimit() {
        Notification notification = pending("staff", "visitor@example.com", "Trial", Instant.now());
        saveSettings("log", true, 1, "", "");
        doThrow(new IllegalStateException("down")).when(sender).send(any(), any(), any(), any());

        deliveryService.deliverPending();

        verify(sender).send(eq("saved-staff@school.test"), eq("visitor@example.com"), eq("Trial"), any());
        Notification saved = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(saved.getAttempts()).isEqualTo(1);
    }
}
