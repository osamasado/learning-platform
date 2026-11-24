package com.learningplatform.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.audit.AuditEvent;
import com.learningplatform.backend.audit.AuditEventRepository;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class NotificationSettingsServiceTest {

    @Autowired
    private NotificationSettingsService settingsService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AppSettingRepository appSettingRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private UserRepository userRepository;

    private User admin() {
        return userRepository.findByEmail("settings-admin@example.com").orElseGet(() -> userRepository.save(
                TestUsers.build("settings-admin@example.com", "hash", Role.ADMIN, UserStatus.ACTIVE)));
    }

    private static UpdateNotificationSettingsRequest.Smtp smtp(String host, String password, boolean clear) {
        return new UpdateNotificationSettingsRequest.Smtp(host, 2525, "mailer", password, clear, true, true);
    }

    private static UpdateNotificationSettingsRequest request(String sender, String staff, String from,
            UpdateNotificationSettingsRequest.Smtp smtp, Map<String, Boolean> types) {
        return new UpdateNotificationSettingsRequest(sender, true, 7, staff, from, "School", smtp, types);
    }

    @Test
    void withNothingSavedThePropertyDefaultsApply() {
        NotificationSettings current = settingsService.effective();

        assertThat(current.sender()).isEqualTo("log");
        assertThat(current.maxAttempts()).isEqualTo(5);
        assertThat(current.smtpHost()).isEmpty();
        assertThat(current.smtpPasswordSet()).isFalse();
        assertThat(settingsService.isTypeEnabled(NotificationType.TRIAL_BOOKING)).isTrue();
        assertThat(settingsService.deliveryBlockedReason()).isEmpty();
    }

    @Test
    void savedValuesOverrideTheDefaultsAndAreAuditedWithoutTheirSecrets() {
        User admin = admin();

        NotificationSettingsDto saved = settingsService.update(admin, request("smtp",
                "a@school.test, b@school.test", "noreply@school.test", smtp("smtp.school.test", "pw-123", false),
                Map.of(NotificationType.LESSON_REMINDER, false)));

        assertThat(saved.sender()).isEqualTo("smtp");
        assertThat(saved.maxAttempts()).isEqualTo(7);
        assertThat(saved.staffAddress()).isEqualTo("a@school.test, b@school.test");
        assertThat(saved.fromName()).isEqualTo("School");
        assertThat(saved.smtp().host()).isEqualTo("smtp.school.test");
        assertThat(saved.smtp().port()).isEqualTo(2525);
        assertThat(saved.smtp().passwordSet()).isTrue();
        assertThat(saved.types()).filteredOn(type -> type.type().equals(NotificationType.LESSON_REMINDER))
                .singleElement().satisfies(type -> assertThat(type.enabled()).isFalse());
        assertThat(settingsService.effective().sender()).isEqualTo("smtp");

        AuditEvent audit = auditEventRepository.findAll().stream()
                .filter(event -> NotificationSettingsService.AUDIT_ACTION.equals(event.getAction())).findFirst()
                .orElseThrow();
        assertThat(audit.getActorId()).isEqualTo(admin.getId());
        assertThat(audit.getDetail()).contains("sender", "smtp host", "smtp password (changed)", "lesson_reminder disabled")
                .doesNotContain("pw-123");
    }

    @Test
    void theSmtpPasswordIsStoredEncryptedAndCanBeReadBackOnlyInternally() {
        settingsService.update(admin(), request("smtp", "", "noreply@school.test", smtp("h", "pw-123", false),
                Map.of()));

        String stored = appSettingRepository.findById("smtp_password").orElseThrow().getValue();

        assertThat(stored).isNotBlank().doesNotContain("pw-123");
        assertThat(settingsService.smtpPassword()).isEqualTo("pw-123");
    }

    @Test
    void aMissingPasswordKeepsTheSavedOneAndClearRemovesIt() {
        User admin = admin();
        settingsService.update(admin, request("smtp", "", "noreply@school.test", smtp("h", "pw-123", false), Map.of()));

        NotificationSettingsDto kept = settingsService.update(admin,
                request("smtp", "", "noreply@school.test", smtp("h2", null, false), Map.of()));
        assertThat(kept.smtp().passwordSet()).isTrue();
        assertThat(settingsService.smtpPassword()).isEqualTo("pw-123");

        NotificationSettingsDto cleared = settingsService.update(admin,
                request("smtp", "", "noreply@school.test", smtp("h2", null, true), Map.of()));
        assertThat(cleared.smtp().passwordSet()).isFalse();
        assertThat(settingsService.smtpPassword()).isEmpty();
    }

    @Test
    void invalidAddressesTypesAndPasswordCombinationsAreRejectedBeforeAnythingIsSaved() {
        User admin = admin();

        assertThatThrownBy(() -> settingsService.update(admin,
                request("log", "ok@school.test, not-an-email", "", smtp("", null, false), Map.of())))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("not-an-email");
        assertThatThrownBy(() -> settingsService.update(admin,
                request("log", "", "bad from", smtp("", null, false), Map.of())))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("sender email");
        assertThatThrownBy(() -> settingsService.update(admin,
                request("log", "", "", smtp("", null, false), Map.of("nope", true))))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("nope");
        assertThatThrownBy(() -> settingsService.update(admin,
                request("log", "", "", smtp("", "new", true), Map.of())))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("not both");
        assertThat(appSettingRepository.count()).isZero();
    }

    @Test
    void smtpWithoutAHostOrSenderAddressBlocksDelivery() {
        settingsService.update(admin(), request("smtp", "", "", smtp("", null, false), Map.of()));
        assertThat(settingsService.deliveryBlockedReason()).hasValueSatisfying(reason ->
                assertThat(reason).contains("host"));

        settingsService.update(admin(), request("smtp", "", "", smtp("smtp.school.test", null, false), Map.of()));
        assertThat(settingsService.deliveryBlockedReason()).hasValueSatisfying(reason ->
                assertThat(reason).contains("from"));

        settingsService.update(admin(), request("smtp", "", "noreply@school.test",
                smtp("smtp.school.test", null, false), Map.of()));
        assertThat(settingsService.deliveryBlockedReason()).isEmpty();
    }

    @Test
    void aNotificationTypeThatIsSwitchedOffIsNotQueued() {
        settingsService.update(admin(), request("log", "", "", smtp("", null, false),
                Map.of(NotificationType.CONTACT_MESSAGE, false)));
        long before = notificationRepository.count();

        notificationService.enqueueStaff(NotificationType.CONTACT_MESSAGE, "s@example.com",
                Map.of("fullName", "Sam", "email", "s@example.com", "message", "Hi"));
        boolean queued = notificationService.enqueueOnceFromTemplate(NotificationType.CONTACT_MESSAGE, "x@example.com",
                "en", Map.of("fullName", "Sam", "email", "s@example.com", "message", "Hi"), "key-1");

        assertThat(queued).isFalse();
        assertThat(notificationRepository.count()).isEqualTo(before);

        settingsService.update(admin(), request("log", "", "", smtp("", null, false),
                Map.of(NotificationType.CONTACT_MESSAGE, true)));
        notificationService.enqueueStaff(NotificationType.CONTACT_MESSAGE, "s@example.com",
                Map.of("fullName", "Sam", "email", "s@example.com", "message", "Hi"));
        assertThat(notificationRepository.count()).isEqualTo(before + 1);
    }
}
