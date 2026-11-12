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
 * An outbound notification waiting to be delivered. TODO(Phase 8, issue
 * #12-adjacent): add the worker that actually sends 'pending' rows (email,
 * most likely) and marks them 'sent'/'failed' with retry/dedup logic. Until
 * then, rows just sit here as an auditable record of what staff should have
 * been told about.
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
}
