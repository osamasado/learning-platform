package com.learningplatform.backend.contact;

import java.util.Map;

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
        notificationService.enqueueStaff(NotificationType.CONTACT_MESSAGE, request.email(), Map.of(
                "fullName", request.fullName(),
                "email", request.email(),
                "message", request.message()));
    }
}
