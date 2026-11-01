package com.learningplatform.backend.contact;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.notification.Notification;
import com.learningplatform.backend.notification.NotificationRepository;
import com.learningplatform.backend.notification.NotificationStatus;
import com.learningplatform.backend.notification.NotificationType;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ContactServiceTest {

    @Autowired
    private ContactService contactService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void submitContactEnqueuesPendingNotification() {
        ContactRequest request = new ContactRequest("Test Visitor", "visitor@example.com", "Hello there");

        contactService.submitContact(request);

        List<Notification> notifications = notificationRepository.findAll();
        assertTrue(notifications.stream().anyMatch(n -> n.getType().equals(NotificationType.CONTACT_MESSAGE)
                && n.getReplyToEmail().equals("visitor@example.com")
                && n.getStatus().equals(NotificationStatus.PENDING)
                && n.getBody().contains("Hello there")));
    }
}
