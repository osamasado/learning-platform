package com.learningplatform.backend.trial;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.notification.Notification;
import com.learningplatform.backend.notification.NotificationRepository;
import com.learningplatform.backend.notification.NotificationStatus;
import com.learningplatform.backend.notification.NotificationType;

/**
 * Exercises the real flow against Postgres: a trial booking for a real,
 * published course slug persists a trial_bookings row and enqueues a
 * pending notification; an unknown slug is rejected before anything is
 * written. @Transactional both keeps the Course proxy's session open for
 * assertions and rolls each test back, so tests don't leak state into
 * each other.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class TrialBookingServiceTest {

    @Autowired
    private TrialBookingService trialBookingService;

    @Autowired
    private TrialBookingRepository trialBookingRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void bookTrialPersistsBookingAndEnqueuesNotification() {
        TrialBookingRequest request = new TrialBookingRequest(
                "Test Student", "student@example.com", "arabic-for-beginners", "Looking forward to it");

        trialBookingService.bookTrial(request);

        List<TrialBooking> bookings = trialBookingRepository.findAll();
        assertTrue(bookings.stream().anyMatch(b -> b.getEmail().equals("student@example.com")
                && b.getCourse().getSlug().equals("arabic-for-beginners")
                && b.getStatus().equals(TrialBookingStatus.NEW)));

        List<Notification> notifications = notificationRepository.findAll();
        assertTrue(notifications.stream().anyMatch(n -> n.getType().equals(NotificationType.TRIAL_BOOKING)
                && n.getReplyToEmail().equals("student@example.com")
                && n.getStatus().equals(NotificationStatus.PENDING)));
    }

    @Test
    void bookTrialRejectsUnknownCourseSlug() {
        TrialBookingRequest request = new TrialBookingRequest(
                "Test Student", "student@example.com", "does-not-exist", null);

        assertThrows(InvalidRequestException.class, () -> trialBookingService.bookTrial(request));
    }

    @Test
    void bookTrialWithoutMessageStoresNullMessage() {
        TrialBookingRequest request = new TrialBookingRequest(
                "No Message Student", "no-message@example.com", "german-a1", null);

        trialBookingService.bookTrial(request);

        TrialBooking saved = trialBookingRepository.findAll().stream()
                .filter(b -> b.getEmail().equals("no-message@example.com"))
                .findFirst()
                .orElseThrow();
        assertNull(saved.getMessage());
    }
}
