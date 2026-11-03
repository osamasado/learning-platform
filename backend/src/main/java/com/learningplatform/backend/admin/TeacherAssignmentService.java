package com.learningplatform.backend.admin;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Assigns/unassigns teachers to courses via the {@code course_teachers} join
 * table (#36). This is the data Phase 4+ {@code /teacher/**} endpoints will
 * check against (via {@code @PreAuthorize} and method security, enabled by
 * #26) to verify a teacher is assigned to the course they're touching, per
 * CLAUDE.md §6.
 */
@Service
@RequiredArgsConstructor
public class TeacherAssignmentService {

    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final CourseTeacherRepository courseTeacherRepository;

    public List<AssignedTeacherDto> listTeachers(UUID courseId) {
        requireCourse(courseId);
        return courseTeacherRepository.findByCourseId(courseId).stream()
                .map(ct -> toDto(ct.getTeacher()))
                .toList();
    }

    @Transactional
    public AssignedTeacherDto assignTeacher(UUID courseId, UUID teacherId) {
        Course course = requireCourse(courseId);
        User teacher = userRepository.findById(teacherId)
                .orElseThrow(() -> new NoSuchElementException("No user found with id '" + teacherId + "'"));
        if (!Role.TEACHER.equals(teacher.getRole())) {
            throw new InvalidRequestException("User '" + teacher.getEmail() + "' is not a teacher.");
        }
        if (courseTeacherRepository.existsByCourseIdAndTeacherId(courseId, teacherId)) {
            throw new InvalidRequestException("This teacher is already assigned to this course.");
        }

        CourseTeacher assignment = new CourseTeacher();
        assignment.setCourse(course);
        assignment.setTeacher(teacher);
        assignment.setCreatedAt(Instant.now());
        courseTeacherRepository.save(assignment);

        return toDto(teacher);
    }

    @Transactional
    public void unassignTeacher(UUID courseId, UUID teacherId) {
        requireCourse(courseId);
        CourseTeacher assignment = courseTeacherRepository.findByCourseIdAndTeacherId(courseId, teacherId)
                .orElseThrow(() -> new NoSuchElementException(
                        "Teacher '" + teacherId + "' is not assigned to course '" + courseId + "'"));
        courseTeacherRepository.delete(assignment);
    }

    private Course requireCourse(UUID courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new NoSuchElementException("No course found with id '" + courseId + "'"));
    }

    private AssignedTeacherDto toDto(User teacher) {
        return new AssignedTeacherDto(teacher.getId(), teacher.getEmail(), teacher.getFullName());
    }
}
