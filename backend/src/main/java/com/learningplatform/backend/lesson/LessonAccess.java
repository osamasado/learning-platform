package com.learningplatform.backend.lesson;

import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Teacher ownership checks for {@code /teacher/**} lesson endpoints (CLAUDE.md §6: every teacher
 * endpoint must verify assignment to the relevant course). Unknown lesson gives 404; a known
 * lesson in a course the teacher is not assigned to gives 403.
 */
@Component
@RequiredArgsConstructor
public class LessonAccess {

    private final CourseTeacherRepository courseTeacherRepository;
    private final LessonRepository lessonRepository;

    public void requireTeacherOfCourse(User teacher, UUID courseId) {
        if (!courseTeacherRepository.existsByTeacherIdAndCourseId(teacher.getId(), courseId)) {
            throw new AccessDeniedException("You are not assigned to this course.");
        }
    }

    public void requireTeacherOfLesson(User teacher, UUID lessonId) {
        UUID courseId = lessonRepository.findCourseIdById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("No lesson found with id '" + lessonId + "'"));
        requireTeacherOfCourse(teacher, courseId);
    }
}
