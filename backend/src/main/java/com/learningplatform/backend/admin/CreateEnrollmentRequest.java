package com.learningplatform.backend.admin;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record CreateEnrollmentRequest(@NotNull UUID courseId, @NotNull UUID studentId) {
}
