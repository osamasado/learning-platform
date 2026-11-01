package com.learningplatform.backend.contact;

import org.springframework.stereotype.Service;

import com.learningplatform.backend.notification.NotificationService;
import com.learningplatform.backend.notification.NotificationType;

import lombok.RequiredArgsConstructor;

/**
 * No dedicated `contact_messages` table: CLAUDE.md's data model doesn't list
 * one, and a contact submission's only job is to reach staff, which the
 * notifications table (already in the data model) covers. See
 * Documentation/tasks/03-persist-trial-bookings-and-contact.md for the
 * reasoning.
 */
@Service
@RequiredArgsConstructor
public class ContactService {

    private final NotificationService notificationService;

    public void submitContact(ContactRequest request) {
        String subject = "New contact message from " + request.fullName();
        String body = "Full name: " + request.fullName() + "\n"
                + "Email: " + request.email() + "\n"
                + "Message: " + request.message();
        notificationService.enqueue(NotificationType.CONTACT_MESSAGE, request.email(), subject, body);
    }
}
