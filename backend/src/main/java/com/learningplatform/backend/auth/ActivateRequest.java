package com.learningplatform.backend.auth;

import jakarta.validation.constraints.NotBlank;

public record ActivateRequest(@NotBlank String token) {
}
