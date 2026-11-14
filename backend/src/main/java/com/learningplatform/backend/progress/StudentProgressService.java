package com.learningplatform.backend.progress;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.assignment.Assignment;
import com.learningplatform.backend.assignment.AssignmentAttempt;
import com.learningplatform.backend.assignment.AssignmentAttemptRepository;
import com.learningplatform.backend.assignment.AssignmentRepository;
import com.learningplatform.backend.assignment.AssignmentResultService;
import com.learningplatform.backend.assignment.AttemptStatus;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTitles;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.lesson.StudentLessonDto;
import com.learningplatform.backend.lesson.StudentLessonService;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Student dashboard data (CLAUDE.md section 6 and 8): the courses the student is actively enrolled in, and
 * progress inside one course. Lock states come from {@link StudentLessonService}, so the dashboard can never
 * disagree with what the lesson endpoints allow.
 */
@Service
@RequiredArgsConstructor
public class StudentProgressService {

    private final StudentLessonService studentLessonService;
    private final EnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentAttemptRepository attemptRepository;
    private final AssignmentResultService resultService;

    /** Active enrollments only; a student sees nothing of courses they are not (or no longer) active in. */
    @Transactional(readOnly = true)
    public List<StudentCourseSummaryDto> listCourses(User student) {
        return enrollmentRepository.findByStudentIdWithDetails(student.getId()).stream()
                .filter(e -> EnrollmentStatus.ACTIVE.equals(e.getStatus()))
                .map(e -> {
                    List<StudentLessonDto> lessons = studentLessonService.listLessons(student, e.getCourse().getId());
                    return new StudentCourseSummaryDto(e.getCourse().getId(), e.getCourse().getSlug(),
                            CourseTitles.resolve(e.getCourse(), student.getLocale()), total(lessons),
                            completed(lessons), percent(completed(lessons), total(lessons)), nextLesson(lessons));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentCourseProgressDto getCourseProgress(User student, UUID courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new NoSuchElementException("No course found with id '" + courseId + "'"));
        Enrollment enrollment = studentLessonService.requireActiveEnrollment(student, courseId);
        List<StudentLessonDto> lessons = studentLessonService.listLessons(student, courseId);

        Set<UUID> unlocked = new HashSet<>();
        lessons.stream().filter(l -> !l.locked()).forEach(l -> unlocked.add(l.id()));
        List<StudentCourseProgressDto.AssignmentProgress> assignments = assignmentRepository
                .findPublishedByCourseId(courseId).stream()
                .filter(a -> unlocked.contains(a.getLesson().getId()))
                .map(a -> toProgress(a, enrollment))
                .toList();
        return new StudentCourseProgressDto(courseId, course.getSlug(),
                CourseTitles.resolve(course, student.getLocale()), total(lessons), completed(lessons),
                percent(completed(lessons), total(lessons)), nextLesson(lessons), lessons, assignments);
    }

    private StudentCourseProgressDto.AssignmentProgress toProgress(Assignment assignment, Enrollment enrollment) {
        List<AssignmentAttempt> attempts = attemptRepository.findByAssignmentAndEnrollment(assignment.getId(),
                enrollment.getId());
        String status;
        if (attempts.stream().anyMatch(a -> AttemptStatus.GRADED.equals(a.getStatus()))) {
            status = AttemptStatus.GRADED;
        } else if (attempts.stream().anyMatch(a -> AttemptStatus.IN_PROGRESS.equals(a.getStatus()))) {
            status = AttemptStatus.IN_PROGRESS;
        } else if (!attempts.isEmpty()) {
            status = AttemptStatus.SUBMITTED;
        } else {
            status = "not_started";
        }
        BigDecimal score = resultService.resultScore(assignment, enrollment.getId());
        return new StudentCourseProgressDto.AssignmentProgress(assignment.getId(), assignment.getLesson().getId(),
                assignment.getTitle(), assignment.getDueAt(), assignment.isRequiredToUnlock(),
                assignment.getMaxAttempts(), attempts.size(), status, score,
                resultService.maxScore(assignment.getId()), assignment.getPassPercentage(),
                resultService.passed(assignment, enrollment.getId()));
    }

    /** Cancelled lessons do not count: they are replaced by makeup lessons. */
    private static int total(List<StudentLessonDto> lessons) {
        return (int) lessons.stream().filter(l -> !LessonStatus.CANCELLED.equals(l.status())).count();
    }

    private static int completed(List<StudentLessonDto> lessons) {
        return (int) lessons.stream().filter(l -> !LessonStatus.CANCELLED.equals(l.status()))
                .filter(l -> LessonProgressStatus.COMPLETED.equals(l.progressStatus())).count();
    }

    static int percent(int done, int total) {
        return total == 0 ? 0 : done * 100 / total;
    }

    /** The first open lesson the student has not completed yet. */
    private static StudentLessonDto nextLesson(List<StudentLessonDto> lessons) {
        return lessons.stream().filter(l -> !LessonStatus.CANCELLED.equals(l.status())).filter(l -> !l.locked())
                .filter(l -> !LessonProgressStatus.COMPLETED.equals(l.progressStatus())).findFirst().orElse(null);
    }
}
