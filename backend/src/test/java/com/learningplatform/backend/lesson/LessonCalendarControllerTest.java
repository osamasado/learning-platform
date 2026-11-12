package com.learningplatform.backend.lesson;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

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
import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.course.CourseTranslation;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class LessonCalendarControllerTest {

    private static final String FROM = "2030-03-01T00:00:00Z";
    private static final String TO = "2030-04-01T00:00:00Z";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseTeacherRepository courseTeacherRepository;

    @Autowired
    private LessonRepository lessonRepository;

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

    private Course persistCourse(String slug, String titleEn) {
        Course course = new Course();
        course.setSlug(slug);
        course.setStatus("published");
        course.setLevel("Beginner");
        course.setLanguage("en");
        course.setDurationWeeks(4);
        course.setSyllabusHighlights(List.of());
        course.setCreatedAt(Instant.now());
        course.setUpdatedAt(Instant.now());
        CourseTranslation translation = new CourseTranslation();
        translation.setCourse(course);
        translation.setLocale("en");
        translation.setTitle(titleEn);
        translation.setDescription("Description");
        course.setTranslations(new java.util.ArrayList<>(List.of(translation)));
        return courseRepository.save(course);
    }

    private void assign(String teacherEmail, Course course) {
        CourseTeacher assignment = new CourseTeacher();
        assignment.setCourse(course);
        assignment.setTeacher(userRepository.findByEmail(teacherEmail).orElseThrow());
        assignment.setCreatedAt(Instant.now());
        courseTeacherRepository.save(assignment);
    }

    private Lesson lesson(Course course, int sequence, String title, Instant startsAt) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle(title);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(LessonStatus.PUBLISHED);
        lesson.setAvailabilityMode("always");
        lesson.setStartsAt(startsAt);
        lesson.setEndsAt(startsAt == null ? null : startsAt.plusSeconds(3600));
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    @Test
    void teacherCalendarContainsOnlyLessonsOfAssignedCourses() throws Exception {
        MockHttpSession teacher = login("calendar-teacher@example.com", Role.TEACHER);
        Course mine = persistCourse("calendar-mine", "Mine");
        Course others = persistCourse("calendar-others", "Others");
        assign("calendar-teacher@example.com", mine);
        lesson(mine, 1, "My lesson", Instant.parse("2030-03-10T10:00:00Z"));
        lesson(others, 1, "Someone else's lesson", Instant.parse("2030-03-10T11:00:00Z"));

        mockMvc.perform(get("/api/v1/teacher/lessons").param("from", FROM).param("to", TO).session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("My lesson"))
                .andExpect(jsonPath("$[0].courseSlug").value("calendar-mine"));
    }

    @Test
    void rangeIsHalfOpenAndSkipsUnscheduledLessons() throws Exception {
        MockHttpSession admin = login("calendar-boundary-admin@example.com", Role.ADMIN);
        Course course = persistCourse("calendar-boundary", "Boundary");
        lesson(course, 1, "Exactly at from", Instant.parse(FROM));
        lesson(course, 2, "Just before to", Instant.parse("2030-03-31T23:59:59Z"));
        lesson(course, 3, "Exactly at to", Instant.parse(TO));
        lesson(course, 4, "Just before from", Instant.parse("2030-02-28T23:59:59Z"));
        lesson(course, 5, "Unscheduled", null);

        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", FROM).param("to", TO).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Exactly at from"))
                .andExpect(jsonPath("$[1].title").value("Just before to"));
    }

    @Test
    void localDayBoundaryIsDecidedByTheInstantsTheClientSends() throws Exception {
        // 23:30 UTC on 9 March is already 10 March in Berlin (UTC+1 in early March).
        MockHttpSession admin = login("calendar-tz-admin@example.com", Role.ADMIN);
        Course course = persistCourse("calendar-tz", "Timezone");
        lesson(course, 1, "Late evening UTC", Instant.parse("2030-03-09T23:30:00Z"));

        String utcDayStart = "2030-03-10T00:00:00Z";
        String utcDayEnd = "2030-03-11T00:00:00Z";
        String berlinDayStart = "2030-03-09T23:00:00Z";
        String berlinDayEnd = "2030-03-10T23:00:00Z";

        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", utcDayStart).param("to", utcDayEnd)
                        .session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", berlinDayStart).param("to", berlinDayEnd)
                        .session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void adminCalendarCanBeFilteredByCourse() throws Exception {
        MockHttpSession admin = login("calendar-filter-admin@example.com", Role.ADMIN);
        Course first = persistCourse("calendar-first", "First");
        Course second = persistCourse("calendar-second", "Second");
        lesson(first, 1, "First course lesson", Instant.parse("2030-03-05T10:00:00Z"));
        lesson(second, 1, "Second course lesson", Instant.parse("2030-03-06T10:00:00Z"));

        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", FROM).param("to", TO)
                        .param("courseId", second.getId().toString()).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Second course lesson"));
    }

    @Test
    void invalidRangesAreRejected() throws Exception {
        MockHttpSession admin = login("calendar-range-admin@example.com", Role.ADMIN);

        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", TO).param("to", FROM).session(admin))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", "2030-01-01T00:00:00Z")
                        .param("to", "2030-12-31T00:00:00Z").session(admin))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", "not-a-date").param("to", TO)
                        .session(admin))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", FROM).session(admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void calendarsRejectAnonymousAndWrongRoles() throws Exception {
        MockHttpSession student = login("calendar-student@example.com", Role.STUDENT);
        MockHttpSession teacher = login("calendar-role-teacher@example.com", Role.TEACHER);

        mockMvc.perform(get("/api/v1/teacher/lessons").param("from", FROM).param("to", TO))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", FROM).param("to", TO))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/teacher/lessons").param("from", FROM).param("to", TO).session(student))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/lessons/calendar").param("from", FROM).param("to", TO).session(teacher))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherSeesOnlyAssignedCoursesWithLocalizedTitle() throws Exception {
        MockHttpSession teacher = login("courses-teacher@example.com", Role.TEACHER);
        Course mine = persistCourse("courses-mine", "German A1");
        persistCourse("courses-not-mine", "Hidden");
        assign("courses-teacher@example.com", mine);

        mockMvc.perform(get("/api/v1/teacher/courses").session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].slug").value("courses-mine"))
                .andExpect(jsonPath("$[0].title").value("German A1"));
    }

    @Test
    void teacherCoursesRejectsOtherRolesAndAnonymous() throws Exception {
        MockHttpSession student = login("courses-student@example.com", Role.STUDENT);

        mockMvc.perform(get("/api/v1/teacher/courses")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/teacher/courses").session(student)).andExpect(status().isForbidden());
    }
}
