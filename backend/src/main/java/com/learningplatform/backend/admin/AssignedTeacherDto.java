package com.learningplatform.backend.admin;

import java.util.UUID;

public record AssignedTeacherDto(UUID teacherId, String email, String fullName) {
}
