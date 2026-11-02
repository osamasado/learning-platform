package com.learningplatform.backend.me;

import java.util.UUID;

public record MeDto(UUID id, String email, String fullName, String role, String locale) {
}
