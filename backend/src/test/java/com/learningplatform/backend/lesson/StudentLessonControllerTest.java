package com.learningplatform.backend.lesson;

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
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class StudentLessonControllerTest {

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
    private LessonContentRepository lessonContentRepository;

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

    private void enroll(String studentEmail, Course course, String status) {
        User student = userRepository.findByEmail(studentEmail).orElseThrow();
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(student);
        enrollment.setStatus(status);
        enrollment.setEnrolledAt(Instant.now());
        enrollment.setCreatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());
        enrollmentRepository.save(enrollment);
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
        lesson.setMeetingUrl("https://zoom.example/j/" + sequence);
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private void addTextContent(Lesson lesson) {
        LessonContent content = new LessonContent();
        content.setLesson(lesson);
        content.setContentType("text");
        content.setTitle("Notes");
        content.setBodyText("Today we learn greetings.");
        content.setSortOrder(0);
        content.setCreatedAt(Instant.now());
        content.setUpdatedAt(Instant.now());
        lessonContentRepository.save(content);
    }

    @Test
    void enrolledStudentSeesUnlockedLessonWithContentAndMeetingLink() throws Exception {
        MockHttpSession student = login("student-a@example.com", Role.STUDENT);
        Course course = persistCourse("student-a-course");
        enroll("student-a@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);
        addTextContent(lesson);

        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId()).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lesson.title").value("Lesson 1"))
                .andExpect(jsonPath("$.lesson.locked").value(false))
                .andExpect(jsonPath("$.meetingUrl").value("https://zoom.example/j/1"))
                .andExpect(jsonPath("$.contents[0].bodyText").value("Today we learn greetings."));
    }

    @Test
    void studentCannotReadAnotherStudentsCourseOrUnpaidEnrollment() throws Exception {
        login("student-owner@example.com", Role.STUDENT);
        MockHttpSession outsider = login("student-b@example.com", Role.STUDENT);
        MockHttpSession unpaid = login("student-unpaid@example.com", Role.STUDENT);
        Course course = persistCourse("owned-course");
        enroll("student-owner@example.com", course, EnrollmentStatus.ACTIVE);
        enroll("student-unpaid@example.com", course, EnrollmentStatus.PENDING_PAYMENT);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);

        for (MockHttpSession session : List.of(outsider, unpaid)) {
            mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId()).session(session))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(session))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void cancelledEnrollmentLosesAccess() throws Exception {
        MockHttpSession student = login("student-cancelled@example.com", Role.STUDENT);
        Course course = persistCourse("cancelled-enrollment-course");
        enroll("student-cancelled@example.com", course, EnrollmentStatus.CANCELLED);
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);

        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId()).session(student))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousAndNonStudentRolesAreRejected() throws Exception {
        MockHttpSession teacher = login("student-api-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("role-check-course");
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);

        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId())).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/student/lessons/" + lesson.getId()).session(teacher))
                .andExpect(status().isForbidden());
    }

    @Test
    void draftLessonsAreInvisibleToStudents() throws Exception {
        MockHttpSession student = login("student-draft@example.com", Role.STUDENT);
        Course course = persistCourse("draft-course");
        enroll("student-draft@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson draft = persistLesson(course, 1, LessonStatus.DRAFT, "always", null);
        persistLesson(course, 2, LessonStatus.PUBLISHED, "always", null);

        mockMvc.perform(get("/api/v1/student/lessons/" + draft.getId()).session(student))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Lesson 2"));
    }

    @Test
    void scheduledLessonIsLockedUntilItsStartTime() throws Exception {
        MockHttpSession student = login("student-scheduled@example.com", Role.STUDENT);
        Course course = persistCourse("scheduled-course");
        enroll("student-scheduled@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson future = persistLesson(course, 1, LessonStatus.PUBLISHED, "scheduled",
                Instant.now().plus(Duration.ofDays(2)));
        Lesson past = persistLesson(course, 2, LessonStatus.PUBLISHED, "scheduled",
                Instant.now().minus(Duration.ofDays(2)));
        Lesson noTime = persistLesson(course, 3, LessonStatus.PUBLISHED, "scheduled", null);

        mockMvc.perform(get("/api/v1/student/lessons/" + future.getId()).session(student))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("not_started"));
        mockMvc.perform(get("/api/v1/student/lessons/" + noTime.getId()).session(student))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("no_start_time"));
        mockMvc.perform(get("/api/v1/student/lessons/" + past.getId()).session(student))
                .andExpect(status().isOk());
    }

    @Test
    void sequentialLessonRequiresPreviousLessonToBeCompleted() throws Exception {
        MockHttpSession student = login("student-sequential@example.com", Role.STUDENT);
        Course course = persistCourse("sequential-course");
        enroll("student-sequential@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson first = persistLesson(course, 1, LessonStatus.PUBLISHED, "sequential", null);
        Lesson second = persistLesson(course, 2, LessonStatus.PUBLISHED, "sequential", null);

        mockMvc.perform(get("/api/v1/student/lessons/" + first.getId()).session(student))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/student/lessons/" + second.getId()).session(student))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("previous_lesson_incomplete"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/student/lessons/" + first.getId() + "/complete")
                        .with(csrf()).session(student))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/student/lessons/" + second.getId()).session(student))
                .andExpect(status().isOk());
    }

    @Test
    void cancelledLessonIsListedAsLockedAndNeverServed() throws Exception {
        MockHttpSession student = login("student-cancelled-lesson@example.com", Role.STUDENT);
        Course course = persistCourse("cancelled-lesson-course");
        enroll("student-cancelled-lesson@example.com", course, EnrollmentStatus.ACTIVE);
        Lesson cancelled = persistLesson(course, 1, LessonStatus.CANCELLED, "always", null);

        mockMvc.perform(get("/api/v1/student/lessons/" + cancelled.getId()).session(student))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("cancelled"));
        mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].locked").value(true))
                .andExpect(jsonPath("$[0].lockReason").value("cancelled"));
    }

    @Test
    void listingShowsLockStateButNeverMeetingLinksOrContent() throws Exception {
        MockHttpSession student = login("student-listing@example.com", Role.STUDENT);
        Course course = persistCourse("listing-course");
        enroll("student-listing@example.com", course, EnrollmentStatus.ACTIVE);
        persistLesson(course, 1, LessonStatus.PUBLISHED, "always", null);
        persistLesson(course, 2, LessonStatus.PUBLISHED, "sequential", null);

        mockMvc.perform(get("/api/v1/student/courses/" + course.getId() + "/lessons").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].locked").value(false))
                .andExpect(jsonPath("$[1].locked").value(true))
                .andExpect(jsonPath("$[1].lockReason").value("previous_lesson_incomplete"))
                .andExpect(jsonPath("$[0].meetingUrl").doesNotExist())
                .andExpect(jsonPath("$[0].contents").doesNotExist());
    }

    @Test
    void unknownLessonAndCourseReturnNotFound() throws Exception {
        MockHttpSession student = login("student-notfound@example.com", Role.STUDENT);

        mockMvc.perform(get("/api/v1/student/lessons/" + UUID.randomUUID()).session(student))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/student/courses/" + UUID.randomUUID() + "/lessons").session(student))
                .andExpect(status().isNotFound());
    }
}
