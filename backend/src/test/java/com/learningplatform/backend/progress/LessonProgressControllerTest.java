package com.learningplatform.backend.progress;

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

import com.jayway.jsonpath.JsonPath;
import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class LessonProgressControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private LessonProgressRepository progressRepository;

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

    private Enrollment enroll(String studentEmail, Course course, String status) {
        User student = userRepository.findByEmail(studentEmail).orElseThrow();
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(student);
        enrollment.setStatus(status);
        enrollment.setEnrolledAt(Instant.now());
        enrollment.setCreatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());
        return enrollmentRepository.save(enrollment);
    }

    private Lesson persistLesson(Course course, int sequence, String lessonStatus, String mode, Instant startsAt) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(lessonStatus);
        lesson.setAvailabilityMode(mode);
        lesson.setStartsAt(startsAt);
        lesson.setEndsAt(startsAt == null ? null : startsAt.plus(Duration.ofHours(1)));
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private void open(MockHttpSession student, Lesson lesson) throws Exception {
        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId()).session(student))
                .andExpect(status().isOk());
    }

    private String complete(MockHttpSession student, Lesson lesson, int expectedStatus) throws Exception {
        return mockMvc.perform(post("/api/v1/student/lessons/" + lesson.getId() + "/complete")
                        .with(csrf()).session(student))
                .andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void openingALessonRecordsInProgressAndTheListingShowsEachLessonsState() throws Exception {
        MockHttpSession student = login("prog-open@example.com", Role.STUDENT);
        Course course = persistCourse("prog-open");
        Enrollment enrollment = enroll("prog-open@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson first = persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);
        Lesson second = persistLesson(course, 2, LessonStatus.PUBLISHED, "always", null);

        mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(student))
                .andExpect(jsonPath("$[0].progressStatus").value("not_started"))
                .andExpect(jsonPath("$[1].progressStatus").value("not_started"));
        assertThat(progressRepository.findByEnrollmentId(enrollment.getId())).isEmpty();

        mockMvc.perform(get("/api/v1/student/lessons/" + first.getId()).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lesson.progressStatus").value("in_progress"));
        Instant openedAt = progressRepository.findByEnrollmentIdAndLessonId(enrollment.getId(), first.getId())
                .orElseThrow().getOpenedAt();

        // Opening again keeps one row and the original opening time.
        open(student, first);
        assertThat(progressRepository.findByEnrollmentId(enrollment.getId())).hasSize(1);
        assertThat(progressRepository.findByEnrollmentIdAndLessonId(enrollment.getId(), first.getId())
                .orElseThrow().getOpenedAt()).isEqualTo(openedAt);

        mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(student))
                .andExpect(jsonPath("$[0].progressStatus").value("in_progress"))
                .andExpect(jsonPath("$[1].progressStatus").value("not_started"));
        assertThat(second.getId()).isNotNull();
    }

    @Test
    void completingALessonRecordsItOnceAndIsIdempotent() throws Exception {
        MockHttpSession student = login("prog-complete@example.com", Role.STUDENT);
        Course course = persistCourse("prog-complete");
        Enrollment enrollment = enroll("prog-complete@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);

        // Completing without opening first works and records both timestamps.
        String body = complete(student, lesson, 200);
        assertThat((String) JsonPath.read(body, "$.status")).isEqualTo("completed");
        assertThat((String) JsonPath.read(body, "$.lessonId")).isEqualTo(lesson.getId().toString());
        LessonProgress row = progressRepository.findByEnrollmentIdAndLessonId(enrollment.getId(), lesson.getId())
                .orElseThrow();
        assertThat(row.getOpenedAt()).isNotNull();
        Instant completedAt = row.getCompletedAt();
        assertThat(completedAt).isNotNull();

        complete(student, lesson, 200);
        open(student, lesson);

        assertThat(progressRepository.findByEnrollmentId(enrollment.getId())).hasSize(1);
        LessonProgress again = progressRepository.findByEnrollmentIdAndLessonId(enrollment.getId(), lesson.getId())
                .orElseThrow();
        assertThat(again.getCompletedAt()).isEqualTo(completedAt);
        assertThat(again.getStatus()).isEqualTo("completed");
        mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(student))
                .andExpect(jsonPath("$[0].progressStatus").value("completed"));
    }

    @Test
    void completingTheFirstLessonUnlocksTheNextSequentialOneForThatStudentOnly() throws Exception {
        MockHttpSession student = login("prog-seq-a@example.com", Role.STUDENT);
        MockHttpSession other = login("prog-seq-b@example.com", Role.STUDENT);
        Course course = persistCourse("prog-seq");
        enroll("prog-seq-a@example.com", course, EnrollmentStatus.ACTIVE);
        enroll("prog-seq-b@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson first = persistLesson(course, 1, LessonStatus.PUBLISHED, "sequential", null);
        Lesson second = persistLesson(course, 2, LessonStatus.PUBLISHED, "sequential", null);

        mockMvc.perform(get("/api/v1/student/lessons/" + second.getId()).session(student))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("previous_lesson_incomplete"));

        complete(student, first, 200);

        mockMvc.perform(get("/api/v1/student/lessons/" + second.getId()).session(student))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/student/lessons/" + second.getId()).session(other))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("previous_lesson_incomplete"));
        mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(other))
                .andExpect(jsonPath("$[1].locked").value(true))
                .andExpect(jsonPath("$[0].progressStatus").value("not_started"));
    }

    @Test
    void aLessonMarkedCompletedByStaffNoLongerUnlocksTheNextOneForStudents() throws Exception {
        MockHttpSession student = login("prog-staff@example.com", Role.STUDENT);
        Course course = persistCourse("prog-staff");
        enroll("prog-staff@example.com", course, EnrollmentStatus.ACTIVE);
        persistLesson(course, 1, LessonStatus.COMPLETED, "sequential", null);
        Lesson second = persistLesson(course, 2, LessonStatus.PUBLISHED, "sequential", null);

        mockMvc.perform(get("/api/v1/student/lessons/" + second.getId()).session(student))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("previous_lesson_incomplete"));
    }

    @Test
    void lockedCancelledNotStartedAndDraftLessonsCannotBeCompleted() throws Exception {
        MockHttpSession student = login("prog-locked@example.com", Role.STUDENT);
        Course course = persistCourse("prog-locked");
        Enrollment enrollment = enroll("prog-locked@example.com", course, EnrollmentStatus.ACTIVE);
        persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);
        Lesson sequentialLocked = persistLesson(course, 2, LessonStatus.PUBLISHED, "sequential", null);
        Lesson cancelled = persistLesson(course, 3, LessonStatus.CANCELLED, "always", null);
        Lesson future = persistLesson(course, 4, LessonStatus.PUBLISHED, "scheduled",
                Instant.now().plus(Duration.ofDays(3)));
        Lesson draft = persistLesson(course, 5, LessonStatus.DRAFT, "always", null);

        assertThat(JsonPath.<String>read(complete(student, sequentialLocked, 403), "$.reason"))
                .isEqualTo("previous_lesson_incomplete");
        assertThat(JsonPath.<String>read(complete(student, cancelled, 403), "$.reason")).isEqualTo("cancelled");
        assertThat(JsonPath.<String>read(complete(student, future, 403), "$.reason")).isEqualTo("not_started");
        complete(student, draft, 404);
        mockMvc.perform(post("/api/v1/student/lessons/" + UUID.randomUUID() + "/complete")
                        .with(csrf()).session(student))
                .andExpect(status().isNotFound());

        assertThat(progressRepository.findByEnrollmentId(enrollment.getId())).isEmpty();
    }

    @Test
    void onlyStudentsWithAnActiveEnrollmentCanCompleteLessons() throws Exception {
        MockHttpSession unpaid = login("prog-unpaid@example.com", Role.STUDENT);
        MockHttpSession stranger = login("prog-stranger@example.com", Role.STUDENT);
        MockHttpSession teacher = login("prog-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("prog-access");
        enroll("prog-unpaid@example.com", course, EnrollmentStatus.PENDING_PAYMENT);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);

        complete(unpaid, lesson, 403);
        complete(stranger, lesson, 403);
        complete(teacher, lesson, 403);
        mockMvc.perform(post("/api/v1/student/lessons/" + lesson.getId() + "/complete").with(csrf()))
                .andExpect(status().isUnauthorized());
        assertThat(progressRepository.count()).isZero();
    }

    @Test
    void completingRequiresTheCsrfToken() throws Exception {
        MockHttpSession student = login("prog-csrf@example.com", Role.STUDENT);
        Course course = persistCourse("prog-csrf");
        enroll("prog-csrf@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);

        mockMvc.perform(post("/api/v1/student/lessons/" + lesson.getId() + "/complete").session(student))
                .andExpect(status().isForbidden());
        assertThat(progressRepository.count()).isZero();
    }

    @Test
    void progressBelongsToTheEnrollmentSoACancelledOneNoLongerCounts() throws Exception {
        MockHttpSession student = login("prog-reenroll@example.com", Role.STUDENT);
        Course course = persistCourse("prog-reenroll");
        Enrollment old = enroll("prog-reenroll@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson first = persistLesson(course, 1, LessonStatus.PUBLISHED, "sequential", null);
        Lesson second = persistLesson(course, 2, LessonStatus.PUBLISHED, "sequential", null);
        complete(student, first, 200);
        mockMvc.perform(get("/api/v1/student/lessons/" + second.getId()).session(student)).andExpect(status().isOk());

        old.setStatus(EnrollmentStatus.CANCELLED);
        enrollmentRepository.saveAndFlush(old);
        enroll("prog-reenroll@example.com", course, EnrollmentStatus.ACTIVE);

        mockMvc.perform(get("/api/v1/student/lessons/" + second.getId()).session(student))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("previous_lesson_incomplete"));
    }
}
