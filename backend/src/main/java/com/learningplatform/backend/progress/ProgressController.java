package com.learningplatform.backend.progress;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.lesson.LessonAccess;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Dashboard data (CLAUDE.md section 6 and 8). Student routes verify an active enrollment in the service;
 * teacher routes verify assignment to the course first. The URL prefix decides the role (SecurityConfig).
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ProgressController {

    private final StudentProgressService studentProgressService;
    private final TeacherDashboardService teacherDashboardService;
    private final LessonAccess lessonAccess;

    @GetMapping("/student/courses")
    public List<StudentCourseSummaryDto> studentCourses(@AuthenticationPrincipal User student) {
        return studentProgressService.listCourses(student);
    }

    @GetMapping("/student/courses/{courseId}/progress")
    public StudentCourseProgressDto studentCourseProgress(@AuthenticationPrincipal User student,
            @PathVariable UUID courseId) {
        return studentProgressService.getCourseProgress(student, courseId);
    }

    @GetMapping("/teacher/dashboard")
    public TeacherDashboardDto teacherDashboard(@AuthenticationPrincipal User teacher) {
        return teacherDashboardService.getDashboard(teacher);
    }

    @GetMapping("/teacher/courses/{courseId}/progress")
    public TeacherCourseProgressDto teacherCourseProgress(@AuthenticationPrincipal User teacher,
            @PathVariable UUID courseId) {
        lessonAccess.requireTeacherOfCourse(teacher, courseId);
        return teacherDashboardService.getCourseProgress(teacher, courseId);
    }
}
