package com.learningplatform.backend.notification;

import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The full settings document. {@code smtp.password} null keeps the saved password. */
public record UpdateNotificationSettingsRequest(
        @NotNull @Pattern(regexp = "log|smtp", message = "must be log or smtp") String sender,
        @NotNull Boolean workerEnabled,
        @NotNull @Min(1) @Max(20) Integer maxAttempts,
        @NotNull @Size(max = 1000) String staffAddress,
        @NotNull @Size(max = 320) String fromAddress,
        @NotNull @Size(max = 100) String fromName,
        @NotNull @Valid Smtp smtp,
        @NotNull Map<String, Boolean> typeEnabled) {

    public record Smtp(
            @NotNull @Size(max = 255) String host,
            @NotNull @Min(1) @Max(65535) Integer port,
            @NotNull @Size(max = 255) String username,
            @Size(max = 500) String password,
            boolean clearPassword,
            @NotNull Boolean auth,
            @NotNull Boolean startTls) {
    }
}
