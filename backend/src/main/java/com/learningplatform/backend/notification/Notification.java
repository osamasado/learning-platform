package com.learningplatform.backend.notification;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * An outbound notification. {@link NotificationDeliveryService} sends 'pending' rows and marks them
 * 'sent', or 'failed' once {@code attempts} reaches the configured limit.
 */
@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String recipient;

    @Column(name = "reply_to_email")
    private String replyToEmail;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false)
    private String body;

    @Column(nullable = false)
    private String status;

    /** When set, at most one notification with this key ever exists (unique index). */
    @Column(name = "dedup_key")
    private String dedupKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    /** How many times delivery has been tried. */
    @Column(nullable = false)
    private int attempts;

    /** Message of the most recent delivery failure; cleared on success. */
    @Column(name = "last_error")
    private String lastError;
}
