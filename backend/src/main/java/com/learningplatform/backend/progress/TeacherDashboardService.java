package com.learningplatform.backend.progress;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.assignment.Assignment;
import com.learningplatform.backend.assignment.AssignmentAttempt;
import com.learningplatform.backend.assignment.AssignmentAttemptRepository;
import com.learningplatform.backend.assignment.AssignmentRepository;
import com.learningplatform.backend.assignment.AssignmentResultService;
import com.learningplatform.backend.assignment.TeacherAttemptDto;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.course.CourseTitles;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Teacher overview and per-course progress (CLAUDE.md section 8: today's lessons, assigned courses, pending
 * grading). Callers verify the teacher is assigned to the course for per-course data; the dashboard only ever
 * reads the teacher's own courses.
 */
@Service
@RequiredArgsConstructor
public class TeacherDashboardService {

    static final int MAX_PENDING_SHOWN = 10;

    private final CourseTeacherRepository courseTeacherRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressService progressService;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentAttemptRepository attemptRepository;
    private final AssignmentResultService resultService;

    @Transactional(readOnly = true)
    public TeacherDashboardDto getDashboard(User teacher) {
        List<Course> courses = courseTeacherRepository.findCoursesByTeacherId(teacher.getId());
        List<TeacherDashboardDto.CourseEntry> entries = courses.stream().map(course -> {
            List<Lesson> lessons = countableLessons(course.getId());
            List<Enrollment> active = activeEnrollments(course.getId());
            int sum = 0;
            for (Enrollment enrollment : active) {
                sum += StudentProgressService.percent(completedCount(enrollment, lessons), lessons.size());
            }
            return new TeacherDashboardDto.CourseEntry(course.getId(), course.getSlug(),
                    CourseTitles.resolve(course, teacher.getLocale()), active.size(), lessons.size(),
                    active.isEmpty() ? 0 : sum / active.size(),
                    attemptRepository.countSubmittedByCourseId(course.getId()));
        }).toList();

        List<TeacherDashboardDto.PendingSubmission> pending = List.of();
        if (!courses.isEmpty()) {
            pending = attemptRepository.findSubmittedByCourseIds(courses.stream().map(Course::getId).toList(),
                    PageRequest.of(0, MAX_PENDING_SHOWN)).stream().map(this::toPending).toList();
        }
        return new TeacherDashboardDto(entries.stream().mapToLong(TeacherDashboardDto.CourseEntry::pendingGrading).sum(),
                entries, pending);
    }

    @Transactional(readOnly = true)
    public TeacherCourseProgressDto getCourseProgress(User teacher, UUID courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new NoSuchElementException("No course found with id '" + courseId + "'"));
        List<Lesson> lessons = countableLessons(courseId);
        List<Assignment> required = assignmentRepository.findPublishedByCourseId(courseId).stream()
                .filter(Assignment::isRequiredToUnlock).toList();

        List<TeacherCourseProgressDto.StudentEntry> students = activeEnrollments(courseId).stream().map(enrollment -> {
            int completed = completedCount(enrollment, lessons);
            int passed = (int) required.stream().filter(a -> resultService.passed(a, enrollment.getId())).count();
            Optional<Instant> last = progressService.progressByLesson(enrollment.getId()).values().stream()
                    .flatMap(p -> java.util.stream.Stream.of(p.openedAt(), p.completedAt()))
                    .filter(t -> t != null).max(Comparator.naturalOrder());
            User student = enrollment.getStudent();
            return new TeacherCourseProgressDto.StudentEntry(student.getId(), student.getFullName(),
                    student.getEmail(), completed, StudentProgressService.percent(completed, lessons.size()), passed,
                    last.orElse(null));
        }).toList();
        return new TeacherCourseProgressDto(courseId, course.getSlug(),
                CourseTitles.resolve(course, teacher.getLocale()), lessons.size(), required.size(), students);
    }

    private TeacherDashboardDto.PendingSubmission toPending(AssignmentAttempt attempt) {
        User student = attempt.getEnrollment().getStudent();
        return new TeacherDashboardDto.PendingSubmission(attempt.getId(), attempt.getAssignment().getId(),
                attempt.getAssignment().getTitle(), attempt.getAssignment().getLesson().getCourse().getId(),
                attempt.getAttemptNumber(),
                new TeacherAttemptDto.StudentRef(student.getId(), student.getFullName(), student.getEmail()),
                attempt.getSubmittedAt());
    }

    /** Lessons that count towards progress: not drafts, not cancelled. */
    private List<Lesson> countableLessons(UUID courseId) {
        return lessonRepository.findByCourseId(courseId).stream()
                .filter(l -> !LessonStatus.DRAFT.equals(l.getStatus()) && !LessonStatus.CANCELLED.equals(l.getStatus()))
                .toList();
    }

    private List<Enrollment> activeEnrollments(UUID courseId) {
        return enrollmentRepository.findByCourseIdWithDetails(courseId).stream()
                .filter(e -> EnrollmentStatus.ACTIVE.equals(e.getStatus())).toList();
    }

    private int completedCount(Enrollment enrollment, List<Lesson> lessons) {
        Set<UUID> completed = progressService.progressByLesson(enrollment.getId()).values().stream()
                .filter(p -> LessonProgressStatus.COMPLETED.equals(p.status())).map(LessonProgressDto::lessonId)
                .collect(Collectors.toSet());
        return (int) lessons.stream().filter(l -> completed.contains(l.getId())).count();
    }
}
