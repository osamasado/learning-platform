package com.learningplatform.backend.admin;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record AssignTeacherRequest(@NotNull UUID teacherId) {
}
