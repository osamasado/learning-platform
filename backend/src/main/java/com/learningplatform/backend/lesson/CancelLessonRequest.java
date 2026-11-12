package com.learningplatform.backend.lesson;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelLessonRequest(@NotBlank @Size(max = 1000) String reason) {
}
