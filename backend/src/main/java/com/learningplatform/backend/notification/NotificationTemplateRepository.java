package com.learningplatform.backend.notification;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, NotificationTemplateId> {
}
