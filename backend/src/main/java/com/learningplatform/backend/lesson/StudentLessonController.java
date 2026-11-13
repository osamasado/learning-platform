package com.learningplatform.backend.lesson;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.progress.LessonProgressDto;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/** Student lesson API (CLAUDE.md §6). Ownership, active enrollment, and availability are checked in the service. */
@RestController
@RequestMapping("/api/v1/student")
@RequiredArgsConstructor
public class StudentLessonController {

    private final StudentLessonService studentLessonService;

    @GetMapping("/courses/{courseId}/lessons")
    public List<StudentLessonDto> listLessons(@AuthenticationPrincipal User student, @PathVariable UUID courseId) {
        return studentLessonService.listLessons(student, courseId);
    }

    @PostMapping("/lessons/{lessonId}/complete")
    public LessonProgressDto completeLesson(@AuthenticationPrincipal User student, @PathVariable UUID lessonId) {
        return studentLessonService.completeLesson(student, lessonId);
    }

    @GetMapping("/lessons/{lessonId}")
    public StudentLessonDetailDto getLesson(@AuthenticationPrincipal User student, @PathVariable UUID lessonId) {
        return studentLessonService.getLesson(student, lessonId);
    }
}
