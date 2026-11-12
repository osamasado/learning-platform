package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Teacher calendar: scheduled lessons in {@code [from, to)} for the courses the teacher is assigned
 * to. Ownership is built into the query, so lessons of other courses can never be returned.
 */
@RestController
@RequestMapping("/api/v1/teacher/lessons")
@RequiredArgsConstructor
public class TeacherCalendarController {

    private final LessonCalendarService calendarService;

    @GetMapping
    public List<CalendarLessonDto> calendar(@AuthenticationPrincipal User teacher, @RequestParam Instant from,
            @RequestParam Instant to) {
        return calendarService.teacherCalendar(teacher.getId(), from, to);
    }
}
