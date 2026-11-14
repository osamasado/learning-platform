package com.learningplatform.backend.assignment;

import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.learningplatform.backend.lesson.LessonAccess;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Teacher ownership check for {@code /teacher/assignments/**}: unknown assignment gives 404, an
 * assignment in a course the teacher is not assigned to gives 403 (CLAUDE.md section 6).
 */
@Component
@RequiredArgsConstructor
public class AssignmentAccess {

    private final AssignmentRepository assignmentRepository;
    private final LessonAccess lessonAccess;
    private final AssignmentAttemptRepository attemptRepository;

    /** Unknown attempt gives 404; an attempt of an assignment in an unassigned course gives 403. */
    public void requireTeacherOfAttempt(User teacher, UUID attemptId) {
        UUID assignmentId = attemptRepository.findAssignmentIdById(attemptId)
                .orElseThrow(() -> new NoSuchElementException("No attempt found with id '" + attemptId + "'"));
        requireTeacherOfAssignment(teacher, assignmentId);
    }

    public void requireTeacherOfAssignment(User teacher, UUID assignmentId) {
        UUID courseId = assignmentRepository.findCourseIdById(assignmentId)
                .orElseThrow(() -> new NoSuchElementException("No assignment found with id '" + assignmentId + "'"));
        lessonAccess.requireTeacherOfCourse(teacher, courseId);
    }
}
