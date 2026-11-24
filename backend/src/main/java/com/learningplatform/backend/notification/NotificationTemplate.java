package com.learningplatform.backend.notification;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An admin's replacement for the built-in email text of one notification type and language. */
@Entity
@Table(name = "notification_templates")
@IdClass(NotificationTemplateId.class)
@Getter
@Setter
@NoArgsConstructor
public class NotificationTemplate {

    @Id
    private String type;

    @Id
    private String locale;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false)
    private String body;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by")
    private UUID updatedBy;
}
