package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record QuestionDto(
        UUID id,
        UUID assignmentId,
        String questionType,
        String prompt,
        BigDecimal points,
        int sortOrder,
        boolean autoGraded,
        List<OptionDto> options,
        List<String> acceptedAnswers) {

    public record OptionDto(UUID id, String text, int sortOrder, boolean correct) {
    }
}
