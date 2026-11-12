package com.learningplatform.backend.lesson;

import java.util.List;

/** An unlocked lesson with its meeting link and content; only built after the availability check passes. */
public record StudentLessonDetailDto(
        StudentLessonDto lesson,
        String meetingUrl,
        List<LessonContentDto> contents) {
}
