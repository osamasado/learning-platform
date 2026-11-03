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
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Creates and transitions {@code enrollments} rows (#37). Real activation is tied to a verified
 * payment webhook in Phase 6, which doesn't exist yet, so {@link #activateEnrollment} is an
 * explicit admin override standing in for that webhook rather than a fake payment flow, per
 * CLAUDE.md §9/§10. This is the data Phase 4+ {@code /student/**} endpoints will check against to
 * verify a student has an active enrollment in the course they're trying to touch, per CLAUDE.md §6.
 */
@Service
@RequiredArgsConstructor
public class AdminEnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

    public List<AdminEnrollmentDto> listEnrollments(UUID courseId, UUID studentId) {
        List<Enrollment> enrollments;
        if (courseId != null) {
            enrollments = enrollmentRepository.findByCourseIdWithDetails(courseId);
        } else if (studentId != null) {
            enrollments = enrollmentRepository.findByStudentIdWithDetails(studentId);
        } else {
            enrollments = enrollmentRepository.findAllWithDetails();
        }
        return enrollments.stream().map(this::toDto).toList();
    }

    public AdminEnrollmentDto getEnrollment(UUID id) {
        return toDto(findOrThrow(id));
    }

    @Transactional
    public AdminEnrollmentDto createEnrollment(CreateEnrollmentRequest request) {
        Course course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new NoSuchElementException("No course found with id '" + request.courseId() + "'"));
        User student = userRepository.findById(request.studentId())
                .orElseThrow(() -> new NoSuchElementException("No user found with id '" + request.studentId() + "'"));
        if (!Role.STUDENT.equals(student.getRole())) {
            throw new InvalidRequestException("User '" + student.getEmail() + "' is not a student.");
        }
        if (enrollmentRepository.existsByCourseIdAndStudentIdAndStatusNot(request.courseId(), request.studentId(),
                EnrollmentStatus.CANCELLED)) {
            throw new InvalidRequestException("This student already has an active or pending enrollment in this course.");
        }

        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(student);
        enrollment.setStatus(EnrollmentStatus.PENDING_PAYMENT);
        Instant now = Instant.now();
        enrollment.setEnrolledAt(now);
        enrollment.setCreatedAt(now);
        enrollment.setUpdatedAt(now);
        enrollmentRepository.save(enrollment);

        return toDto(enrollmentRepository.findByIdWithDetails(enrollment.getId()).orElseThrow());
    }

    @Transactional
    public AdminEnrollmentDto activateEnrollment(UUID id) {
        Enrollment enrollment = findOrThrow(id);
        if (EnrollmentStatus.CANCELLED.equals(enrollment.getStatus())) {
            throw new InvalidRequestException("A cancelled enrollment cannot be activated.");
        }
        if (EnrollmentStatus.ACTIVE.equals(enrollment.getStatus())) {
            throw new InvalidRequestException("This enrollment is already active.");
        }
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setActivatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());

        return toDto(enrollmentRepository.save(enrollment));
    }

    @Transactional
    public AdminEnrollmentDto cancelEnrollment(UUID id) {
        Enrollment enrollment = findOrThrow(id);
        if (EnrollmentStatus.CANCELLED.equals(enrollment.getStatus())) {
            throw new InvalidRequestException("This enrollment is already cancelled.");
        }
        enrollment.setStatus(EnrollmentStatus.CANCELLED);
        enrollment.setUpdatedAt(Instant.now());

        return toDto(enrollmentRepository.save(enrollment));
    }

    private Enrollment findOrThrow(UUID id) {
        return enrollmentRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new NoSuchElementException("No enrollment found with id '" + id + "'"));
    }

    private AdminEnrollmentDto toDto(Enrollment enrollment) {
        return new AdminEnrollmentDto(
                enrollment.getId(),
                enrollment.getCourse().getId(),
                enrollment.getCourse().getSlug(),
                enrollment.getStudent().getId(),
                enrollment.getStudent().getEmail(),
                enrollment.getStudent().getFullName(),
                enrollment.getStatus(),
                enrollment.getEnrolledAt(),
                enrollment.getActivatedAt(),
                enrollment.getCreatedAt(),
                enrollment.getUpdatedAt());
    }
}
