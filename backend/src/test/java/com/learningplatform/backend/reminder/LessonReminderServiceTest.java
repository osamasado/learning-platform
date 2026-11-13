package com.learningplatform.backend.reminder;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.notification.Notification;
import com.learningplatform.backend.notification.NotificationRepository;
import com.learningplatform.backend.notification.NotificationType;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

/**
 * The service takes "now" as a parameter, so every test controls the clock exactly. The background timer
 * is switched off for tests (src/test/resources/config/application.properties).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class LessonReminderServiceTest {

    private static final Instant NOW = Instant.parse("2030-06-10T08:00:00Z");

    @Autowired
    private LessonReminderService reminderService;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseTeacherRepository courseTeacherRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    private Course persistCourse(String slug) {
        Course course = new Course();
        course.setSlug(slug);
        course.setStatus("published");
        course.setLevel("Beginner");
        course.setLanguage("en");
        course.setDurationWeeks(4);
        course.setSyllabusHighlights(List.of());
        course.setCreatedAt(Instant.now());
        course.setUpdatedAt(Instant.now());
        return courseRepository.save(course);
    }

    private void assignTeacher(String email, Course course) {
        User teacher = userRepository.save(TestUsers.build(email, "hashed", Role.TEACHER, UserStatus.ACTIVE));
        CourseTeacher assignment = new CourseTeacher();
        assignment.setCourse(course);
        assignment.setTeacher(teacher);
        assignment.setCreatedAt(Instant.now());
        courseTeacherRepository.save(assignment);
    }

    private void enrollStudent(String email, Course course, String status) {
        User student = userRepository.save(TestUsers.build(email, "hashed", Role.STUDENT, UserStatus.ACTIVE));
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(student);
        enrollment.setStatus(status);
        enrollment.setEnrolledAt(Instant.now());
        enrollment.setCreatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());
        enrollmentRepository.save(enrollment);
    }

    private Lesson persistLesson(Course course, int sequence, String status, Instant startsAt) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(status);
        lesson.setAvailabilityMode("always");
        lesson.setStartsAt(startsAt);
        lesson.setEndsAt(startsAt.plusSeconds(3600));
        lesson.setMeetingUrl("https://zoom.example/j/" + sequence);
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private List<Notification> reminders() {
        return notificationRepository.findAll().stream()
                .filter(n -> NotificationType.LESSON_REMINDER.equals(n.getType())).toList();
    }

    @Test
    void remindsTheAssignedTeacherAndActiveStudentsOnly() {
        Course course = persistCourse("rem-recipients");
        assignTeacher("rem-teacher@example.com", course);
        enrollStudent("rem-active@example.com", course, EnrollmentStatus.ACTIVE);
        enrollStudent("rem-unpaid@example.com", course, EnrollmentStatus.PENDING_PAYMENT);
        persistLesson(course, 1, LessonStatus.PUBLISHED, NOW.plus(Duration.ofHours(3)));

        int created = reminderService.sendDueReminders(NOW);

        assertThat(created).isEqualTo(2);
        assertThat(reminders()).extracting(Notification::getRecipient)
                .containsExactlyInAnyOrder("rem-teacher@example.com", "rem-active@example.com");
        Notification any = reminders().get(0);
        assertThat(any.getSubject()).isEqualTo("Lesson reminder: Lesson 1");
        assertThat(any.getBody()).contains("2030-06-10T11:00:00Z").contains("https://zoom.example/j/1");
    }

    @Test
    void runningAgainCreatesNoDuplicates() {
        Course course = persistCourse("rem-dedup");
        assignTeacher("rem-dedup-teacher@example.com", course);
        enrollStudent("rem-dedup-student@example.com", course, EnrollmentStatus.ACTIVE);
        persistLesson(course, 1, LessonStatus.PUBLISHED, NOW.plus(Duration.ofHours(3)));

        assertThat(reminderService.sendDueReminders(NOW)).isEqualTo(2);
        assertThat(reminderService.sendDueReminders(NOW.plusSeconds(60))).isZero();
        assertThat(reminderService.sendDueReminders(NOW.plus(Duration.ofHours(2)))).isZero();

        assertThat(reminders()).hasSize(2);
    }

    @Test
    void cancelledAndDraftLessonsAreNeverReminded() {
        Course course = persistCourse("rem-status");
        enrollStudent("rem-status-student@example.com", course, EnrollmentStatus.ACTIVE);
        persistLesson(course, 1, LessonStatus.CANCELLED, NOW.plus(Duration.ofHours(3)));
        persistLesson(course, 2, LessonStatus.DRAFT, NOW.plus(Duration.ofHours(4)));

        assertThat(reminderService.sendDueReminders(NOW)).isZero();
        assertThat(reminders()).isEmpty();
    }

    @Test
    void aLessonCancelledAfterBeingScannedButBeforeRemindingIsSkipped() {
        Course course = persistCourse("rem-cancel-later");
        enrollStudent("rem-cancel-student@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, NOW.plus(Duration.ofHours(3)));
        lesson.setStatus(LessonStatus.CANCELLED);
        lessonRepository.save(lesson);

        assertThat(reminderService.sendDueReminders(NOW)).isZero();
    }

    @Test
    void aRescheduledLessonIsRemindedAgainForTheNewTimeOnly() {
        Course course = persistCourse("rem-resched");
        enrollStudent("rem-resched-student@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, NOW.plus(Duration.ofHours(3)));
        assertThat(reminderService.sendDueReminders(NOW)).isEqualTo(1);

        lesson.setStartsAt(NOW.plus(Duration.ofHours(5)));
        lesson.setEndsAt(NOW.plus(Duration.ofHours(6)));
        lessonRepository.save(lesson);

        assertThat(reminderService.sendDueReminders(NOW)).isEqualTo(1);
        assertThat(reminderService.sendDueReminders(NOW)).isZero();
        assertThat(reminders()).hasSize(2);
        assertThat(reminders()).anyMatch(n -> n.getBody().contains("2030-06-10T13:00:00Z"));
    }

    @Test
    void theWindowIsAfterNowUpToAndIncludingTheLeadTime() {
        Course course = persistCourse("rem-window");
        enrollStudent("rem-window-student@example.com", course, EnrollmentStatus.ACTIVE);
        persistLesson(course, 1, LessonStatus.PUBLISHED, NOW); // already started
        persistLesson(course, 2, LessonStatus.PUBLISHED, NOW.minusSeconds(1)); // in the past
        persistLesson(course, 3, LessonStatus.PUBLISHED, NOW.plusSeconds(1)); // due
        persistLesson(course, 4, LessonStatus.PUBLISHED, NOW.plus(Duration.ofHours(24))); // due, edge
        persistLesson(course, 5, LessonStatus.PUBLISHED, NOW.plus(Duration.ofHours(24)).plusSeconds(1)); // too far

        assertThat(reminderService.sendDueReminders(NOW)).isEqualTo(2);
        assertThat(reminders()).extracting(Notification::getSubject)
                .containsExactlyInAnyOrder("Lesson reminder: Lesson 3", "Lesson reminder: Lesson 4");
    }

    @Test
    void theWindowIsMeasuredInInstantsSoADaylightSavingChangeDoesNotShiftIt() {
        // Berlin switches to summer time on 2027-03-28 at 02:00, so "the same wall-clock time tomorrow"
        // is only 23 real hours away, and 13:00 local is exactly 24 real hours away.
        ZoneId berlin = ZoneId.of("Europe/Berlin");
        Instant now = ZonedDateTime.of(2027, 3, 27, 12, 0, 0, 0, berlin).toInstant();
        Course course = persistCourse("rem-dst");
        enrollStudent("rem-dst-student@example.com", course, EnrollmentStatus.ACTIVE);
        persistLesson(course, 1, LessonStatus.PUBLISHED,
                ZonedDateTime.of(2027, 3, 28, 12, 0, 0, 0, berlin).toInstant()); // 23 h: due
        persistLesson(course, 2, LessonStatus.PUBLISHED,
                ZonedDateTime.of(2027, 3, 28, 13, 0, 0, 0, berlin).toInstant()); // 24 h: due
        persistLesson(course, 3, LessonStatus.PUBLISHED,
                ZonedDateTime.of(2027, 3, 28, 13, 0, 1, 0, berlin).toInstant()); // 24 h + 1 s: not yet

        assertThat(reminderService.sendDueReminders(now)).isEqualTo(2);
        assertThat(reminderService.sendDueReminders(now.plusSeconds(1))).isEqualTo(1);
    }
}
