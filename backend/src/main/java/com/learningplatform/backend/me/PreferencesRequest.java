package com.learningplatform.backend.me;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Only locale is a persisted preference today - theme is frontend-only
 * (localStorage) until there's a broader user-preferences model.
 */
public record PreferencesRequest(
        @NotBlank @Pattern(regexp = "^(en|ar|de)$", message = "locale must be one of: en, ar, de") String locale) {
}
