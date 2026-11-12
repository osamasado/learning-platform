package com.learningplatform.backend.lesson;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.audit.AuditEvent;
import com.learningplatform.backend.audit.AuditEventRepository;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.notification.Notification;
import com.learningplatform.backend.notification.NotificationRepository;
import com.learningplatform.backend.notification.NotificationService;
import com.learningplatform.backend.notification.NotificationType;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class LessonWorkflowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseTeacherRepository courseTeacherRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private LessonContentRepository lessonContentRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockHttpSession login(String email, String role) throws Exception {
        userRepository.save(TestUsers.build(email, passwordEncoder.encode("correct-password"), role,
                UserStatus.ACTIVE));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"correct-password"}
                                """.formatted(email)))
                .andExpect(status().isNoContent())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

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
        CourseTeacher assignment = new CourseTeacher();
        assignment.setCourse(course);
        assignment.setTeacher(userRepository.findByEmail(email).orElseThrow());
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

    private Lesson persistLesson(Course course, int sequence, String status) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson " + sequence);
        lesson.setDescription("About lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(status);
        lesson.setAvailabilityMode("always");
        lesson.setStartsAt(Instant.now().plus(Duration.ofDays(1)));
        lesson.setEndsAt(Instant.now().plus(Duration.ofDays(1)).plusSeconds(3600));
        lesson.setMeetingUrl("https://zoom.example/j/" + sequence);
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private static String makeupJson(Instant startsAt) {
        return """
                {"startsAt":"%s","endsAt":"%s"}
                """.formatted(startsAt, startsAt.plusSeconds(3600));
    }

    private List<Notification> notificationsOfType(String type) {
        return notificationRepository.findAll().stream().filter(n -> type.equals(n.getType())).toList();
    }

    @Test
    void assignedTeacherCancelsLessonWithAuditRowAndStudentNotifications() throws Exception {
        MockHttpSession teacher = login("wf-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("wf-cancel-course");
        assignTeacher("wf-teacher@example.com", course);
        enrollStudent("wf-active-student@example.com", course, EnrollmentStatus.ACTIVE);
        enrollStudent("wf-unpaid-student@example.com", course, EnrollmentStatus.PENDING_PAYMENT);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/teacher/lessons/" + lesson.getId() + "/cancel")
                        .with(csrf()).session(teacher).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Teacher is ill\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"))
                .andExpect(jsonPath("$.cancellationReason").value("Teacher is ill"))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty());

        List<AuditEvent> audit = auditEventRepository.findByEntityTypeAndEntityIdOrderByCreatedAt("lesson",
                lesson.getId());
        assertThat(audit).hasSize(1);
        assertThat(audit.get(0).getAction()).isEqualTo("lesson.cancelled");
        assertThat(audit.get(0).getActorId())
                .isEqualTo(userRepository.findByEmail("wf-teacher@example.com").orElseThrow().getId());
        assertThat(audit.get(0).getDetail()).contains("Teacher is ill");

        List<Notification> notifications = notificationsOfType(NotificationType.LESSON_CANCELLED);
        assertThat(notifications).extracting(Notification::getRecipient)
                .containsExactly("wf-active-student@example.com");
    }

    @Test
    void cancellingTwiceFailsAndDoesNotDuplicateNotificationsOrAudit() throws Exception {
        MockHttpSession admin = login("wf-admin-twice@example.com", Role.ADMIN);
        Course course = persistCourse("wf-twice-course");
        enrollStudent("wf-twice-student@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED);
        String url = "/api/v1/admin/lessons/" + lesson.getId() + "/cancel";

        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Holiday\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post(url).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Holiday again\"}"))
                .andExpect(status().isBadRequest());

        assertThat(notificationsOfType(NotificationType.LESSON_CANCELLED)).hasSize(1);
        assertThat(auditEventRepository.findByEntityTypeAndEntityIdOrderByCreatedAt("lesson", lesson.getId()))
                .hasSize(1);
    }

    @Test
    void notificationDedupKeyPreventsDuplicateRows() {
        boolean first = notificationService.enqueueOnce(NotificationType.LESSON_CANCELLED, "dedup@example.com",
                "Subject", "Body", "dedup-test:key");
        boolean second = notificationService.enqueueOnce(NotificationType.LESSON_CANCELLED, "dedup@example.com",
                "Subject", "Body", "dedup-test:key");

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(notificationRepository.findAll().stream()
                .filter(n -> "dedup-test:key".equals(n.getDedupKey())).count()).isEqualTo(1);
    }

    @Test
    void onlyPublishedLessonsCanBeCancelledAndReasonIsRequired() throws Exception {
        MockHttpSession admin = login("wf-admin-states@example.com", Role.ADMIN);
        Course course = persistCourse("wf-states-course");
        Lesson draft = persistLesson(course, 1, LessonStatus.DRAFT);
        Lesson completed = persistLesson(course, 2, LessonStatus.COMPLETED);
        Lesson published = persistLesson(course, 3, LessonStatus.PUBLISHED);

        for (Lesson lesson : List.of(draft, completed)) {
            mockMvc.perform(post("/api/v1/admin/lessons/" + lesson.getId() + "/cancel")
                            .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"Nope\"}"))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/api/v1/admin/lessons/" + published.getId() + "/cancel")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/admin/lessons/" + UUID.randomUUID() + "/cancel")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Unknown\"}"))
                .andExpect(status().isNotFound());
        assertThat(auditEventRepository.findAll()).isEmpty();
    }

    @Test
    void unassignedTeacherStudentAndAnonymousCannotCancelOrScheduleMakeups() throws Exception {
        login("wf-owner@example.com", Role.TEACHER);
        MockHttpSession outsider = login("wf-outsider@example.com", Role.TEACHER);
        MockHttpSession student = login("wf-role-student@example.com", Role.STUDENT);
        Course course = persistCourse("wf-forbidden-course");
        assignTeacher("wf-owner@example.com", course);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED);
        String cancelUrl = "/api/v1/teacher/lessons/" + lesson.getId() + "/cancel";
        String makeupUrl = "/api/v1/teacher/lessons/" + lesson.getId() + "/makeup";
        String reason = "{\"reason\":\"x\"}";
        String makeup = makeupJson(Instant.now().plus(Duration.ofDays(3)));

        mockMvc.perform(post(cancelUrl).with(csrf()).session(outsider).contentType(MediaType.APPLICATION_JSON)
                .content(reason)).andExpect(status().isForbidden());
        mockMvc.perform(post(makeupUrl).with(csrf()).session(outsider).contentType(MediaType.APPLICATION_JSON)
                .content(makeup)).andExpect(status().isForbidden());
        mockMvc.perform(post(cancelUrl).with(csrf()).session(student).contentType(MediaType.APPLICATION_JSON)
                .content(reason)).andExpect(status().isForbidden());
        mockMvc.perform(post(cancelUrl).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(reason))
                .andExpect(status().isUnauthorized());

        assertThat(lessonRepository.findById(lesson.getId()).orElseThrow().getStatus())
                .isEqualTo(LessonStatus.PUBLISHED);
        assertThat(auditEventRepository.findAll()).isEmpty();
    }

    @Test
    void makeupReusesSequenceNumberCopiesContentAndIsAuditedAndNotified() throws Exception {
        MockHttpSession teacher = login("wf-makeup-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("wf-makeup-course");
        assignTeacher("wf-makeup-teacher@example.com", course);
        enrollStudent("wf-makeup-student@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson original = persistLesson(course, 4, LessonStatus.PUBLISHED);
        LessonContent content = new LessonContent();
        content.setLesson(original);
        content.setContentType("text");
        content.setTitle("Notes");
        content.setBodyText("Original notes");
        content.setSortOrder(0);
        content.setCreatedAt(Instant.now());
        content.setUpdatedAt(Instant.now());
        lessonContentRepository.save(content);

        mockMvc.perform(post("/api/v1/teacher/lessons/" + original.getId() + "/cancel")
                        .with(csrf()).session(teacher).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Public holiday\"}"))
                .andExpect(status().isOk());

        MvcResult result = mockMvc.perform(post("/api/v1/teacher/lessons/" + original.getId() + "/makeup")
                        .with(csrf()).session(teacher).contentType(MediaType.APPLICATION_JSON)
                        .content(makeupJson(Instant.now().plus(Duration.ofDays(5)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sequenceNumber").value(4))
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.title").value("Makeup: Lesson 4"))
                .andExpect(jsonPath("$.replacesLessonId").value(original.getId().toString()))
                .andExpect(jsonPath("$.meetingUrl").value("https://zoom.example/j/4"))
                .andReturn();
        UUID makeupId = UUID.fromString(com.jayway.jsonpath.JsonPath
                .read(result.getResponse().getContentAsString(), "$.id"));

        assertThat(lessonContentRepository.findByLessonId(makeupId)).extracting(LessonContent::getBodyText)
                .containsExactly("Original notes");
        assertThat(auditEventRepository.findByEntityTypeAndEntityIdOrderByCreatedAt("lesson", makeupId))
                .extracting(AuditEvent::getAction).containsExactly("lesson.makeup_scheduled");
        assertThat(notificationsOfType(NotificationType.LESSON_MAKEUP_SCHEDULED)).hasSize(1);

        // The makeup now occupies the sequence slot, and a second one is refused.
        mockMvc.perform(post("/api/v1/teacher/lessons/" + original.getId() + "/makeup")
                        .with(csrf()).session(teacher).contentType(MediaType.APPLICATION_JSON)
                        .content(makeupJson(Instant.now().plus(Duration.ofDays(6)))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidMakeupsAreRejected() throws Exception {
        MockHttpSession admin = login("wf-admin-makeup@example.com", Role.ADMIN);
        Course course = persistCourse("wf-invalid-makeup-course");
        Lesson published = persistLesson(course, 1, LessonStatus.PUBLISHED);
        Lesson cancelled = persistLesson(course, 2, LessonStatus.CANCELLED);
        Instant future = Instant.now().plus(Duration.ofDays(3));

        // original is not cancelled
        mockMvc.perform(post("/api/v1/admin/lessons/" + published.getId() + "/makeup")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(makeupJson(future)))
                .andExpect(status().isBadRequest());
        // starts in the past
        mockMvc.perform(post("/api/v1/admin/lessons/" + cancelled.getId() + "/makeup")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(makeupJson(Instant.now().minus(Duration.ofDays(1)))))
                .andExpect(status().isBadRequest());
        // ends before it starts
        mockMvc.perform(post("/api/v1/admin/lessons/" + cancelled.getId() + "/makeup")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startsAt\":\"%s\",\"endsAt\":\"%s\"}".formatted(future, future.minusSeconds(60))))
                .andExpect(status().isBadRequest());
        // missing times
        mockMvc.perform(post("/api/v1/admin/lessons/" + cancelled.getId() + "/makeup")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void studentSeesCancelledLessonLockedAndMakeupInTheListing() throws Exception {
        MockHttpSession admin = login("wf-admin-student-view@example.com", Role.ADMIN);
        Course course = persistCourse("wf-student-view-course");
        enrollStudent("wf-view-student@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson original = persistLesson(course, 1, LessonStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/admin/lessons/" + original.getId() + "/cancel")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Illness\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/lessons/" + original.getId() + "/makeup")
                        .with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(makeupJson(Instant.now().plus(Duration.ofDays(4)))))
                .andExpect(status().isCreated());

        // Log the student in with a known password to read their own listing.
        User student = userRepository.findByEmail("wf-view-student@example.com").orElseThrow();
        student.setPasswordHash(passwordEncoder.encode("correct-password"));
        userRepository.saveAndFlush(student);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"wf-view-student@example.com\",\"password\":\"correct-password\"}"))
                .andExpect(status().isNoContent()).andReturn();
        MockHttpSession studentSession = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.status=='cancelled')].lockReason").value("cancelled"))
                .andExpect(jsonPath("$[?(@.status=='published')].locked").value(false));
    }
}
