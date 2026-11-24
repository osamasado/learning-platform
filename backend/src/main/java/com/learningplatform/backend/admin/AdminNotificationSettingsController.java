package com.learningplatform.backend.admin;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.notification.ConfiguredNotificationSender;
import com.learningplatform.backend.notification.NotificationSettingsDto;
import com.learningplatform.backend.notification.NotificationSettingsService;
import com.learningplatform.backend.notification.UpdateNotificationSettingsRequest;
import com.learningplatform.backend.security.User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Admin-only notification settings (#103); the SMTP password is accepted but never returned. */
@RestController
@RequestMapping("/api/v1/admin/settings/notifications")
@RequiredArgsConstructor
@Slf4j
public class AdminNotificationSettingsController {

    private final NotificationSettingsService settingsService;
    private final ConfiguredNotificationSender sender;

    public record TestEmailRequest(@NotBlank @Email String to) {
    }

    public record TestEmailResult(boolean ok, String message) {
    }

    @GetMapping
    public NotificationSettingsDto read() {
        return settingsService.read();
    }

    @PutMapping
    public NotificationSettingsDto update(@AuthenticationPrincipal User admin,
            @Valid @RequestBody UpdateNotificationSettingsRequest request) {
        return settingsService.update(admin, request);
    }

    /** Sends a real message with the saved SMTP settings and reports what the mail server said. */
    @PostMapping("/test-email")
    public TestEmailResult sendTestEmail(@Valid @RequestBody TestEmailRequest request) {
        try {
            sender.sendTestEmail(request.to());
            return new TestEmailResult(true, "Test email sent to " + request.to() + ".");
        } catch (InvalidRequestException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("Test email failed: {}", e.toString());
            String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return new TestEmailResult(false, detail.length() > 500 ? detail.substring(0, 500) : detail);
        }
    }
}
