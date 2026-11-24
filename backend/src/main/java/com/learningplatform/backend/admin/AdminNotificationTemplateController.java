package com.learningplatform.backend.admin;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.notification.NotificationTemplateDto;
import com.learningplatform.backend.notification.NotificationTemplateService;
import com.learningplatform.backend.notification.SaveNotificationTemplateRequest;
import com.learningplatform.backend.security.User;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Admin-only editing of the notification email texts (#103). */
@RestController
@RequestMapping("/api/v1/admin/settings/notification-templates")
@RequiredArgsConstructor
public class AdminNotificationTemplateController {

    private final NotificationTemplateService templateService;

    @GetMapping
    public List<NotificationTemplateDto> list() {
        return templateService.list();
    }

    @PutMapping("/{type}/{locale}")
    public NotificationTemplateDto save(@AuthenticationPrincipal User admin, @PathVariable String type,
            @PathVariable String locale, @Valid @RequestBody SaveNotificationTemplateRequest request) {
        return templateService.save(admin, type, locale, request);
    }

    /** Removes the custom text so the built-in default applies again. */
    @DeleteMapping("/{type}/{locale}")
    public NotificationTemplateDto reset(@AuthenticationPrincipal User admin, @PathVariable String type,
            @PathVariable String locale) {
        return templateService.reset(admin, type, locale);
    }
}
