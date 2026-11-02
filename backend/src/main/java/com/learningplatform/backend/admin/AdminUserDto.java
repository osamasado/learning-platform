package com.learningplatform.backend.admin;

import java.time.Instant;
import java.util.UUID;

public record AdminUserDto(
        UUID id,
        String email,
        String fullName,
        String role,
        String status,
        String locale,
        Instant createdAt,
        Instant updatedAt) {
}
