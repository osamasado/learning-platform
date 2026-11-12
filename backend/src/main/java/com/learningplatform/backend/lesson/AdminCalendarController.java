package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

/** Admin calendar: scheduled lessons across all courses in {@code [from, to)}, optionally for one course. */
@RestController
@RequestMapping("/api/v1/admin/lessons/calendar")
@RequiredArgsConstructor
public class AdminCalendarController {

    private final LessonCalendarService calendarService;

    @GetMapping
    public List<CalendarLessonDto> calendar(@RequestParam Instant from, @RequestParam Instant to,
            @RequestParam(required = false) UUID courseId) {
        return calendarService.adminCalendar(from, to, courseId);
    }
}
