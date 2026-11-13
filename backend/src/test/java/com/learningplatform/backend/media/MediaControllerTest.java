package com.learningplatform.backend.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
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
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
@TestPropertySource(properties = {
        "app.media.local-root=target/test-media",
        "app.media.max-file-size-bytes=1024",
        "app.media.upload-rate-limit-per-minute=5"
})
class MediaControllerTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4 test document body".getBytes(StandardCharsets.US_ASCII);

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
    private MediaSigner mediaSigner;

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

    private void enroll(String email, Course course, String status) {
        User student = userRepository.findByEmail(email).orElseThrow();
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(student);
        enrollment.setStatus(status);
        enrollment.setEnrolledAt(Instant.now());
        enrollment.setCreatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());
        enrollmentRepository.save(enrollment);
    }

    private Lesson persistLesson(Course course, int sequence, String mode) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(LessonStatus.PUBLISHED);
        lesson.setAvailabilityMode(mode);
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private MvcResult upload(MockHttpSession session, String prefix, String filename, String contentType,
            byte[] bytes) throws Exception {
        return mockMvc.perform(multipart("/api/v1/" + prefix + "/media")
                        .file(new MockMultipartFile("file", filename, contentType, bytes))
                        .with(csrf()).session(session))
                .andReturn();
    }

    private UUID uploadPdf(MockHttpSession session, String prefix) throws Exception {
        MvcResult result = upload(session, prefix, "worksheet.pdf", "application/pdf", PDF_BYTES);
        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private void attachPdf(MockHttpSession session, String prefix, Lesson lesson, UUID assetId) throws Exception {
        String url = "teacher".equals(prefix)
                ? "/api/v1/teacher/lessons/" + lesson.getId() + "/content"
                : "/api/v1/admin/lessons/" + lesson.getId() + "/content";
        mockMvc.perform(post(url).with(csrf()).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"contentType":"document","title":"Worksheet","mediaAssetId":"%s"}
                                """.formatted(assetId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mediaAssetId").value(assetId.toString()));
    }

    private String signedUrl(MockHttpSession session, UUID assetId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/media/" + assetId + "/signed-url")
                        .with(csrf()).session(session))
                .andExpect(status().isOk())
                .andReturn();
        return "/api/v1" + JsonPath.<String>read(result.getResponse().getContentAsString(), "$.url");
    }

    @Test
    void uploadAttachSignAndDownloadRoundTripWithoutASession() throws Exception {
        MockHttpSession teacher = login("media-teacher@example.com", Role.TEACHER);
        Course course = persistCourse("media-roundtrip-course");
        assignTeacher("media-teacher@example.com", course);
        Lesson lesson = persistLesson(course, 1, "always");

        UUID assetId = uploadPdf(teacher, "teacher");
        attachPdf(teacher, "teacher", lesson, assetId);

        String url = signedUrl(teacher, assetId);
        // The download carries no session: the signature is the credential.
        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment")))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(PDF_BYTES));
    }

    @Test
    void tamperedExpiredAndForeignSignaturesAreRejected() throws Exception {
        MockHttpSession admin = login("media-sig-admin@example.com", Role.ADMIN);
        UUID assetId = uploadPdf(admin, "admin");
        UUID otherAssetId = uploadPdf(admin, "admin");
        String valid = signedUrl(admin, assetId);

        // Always change the first signature character (it is hex, so it is "0" one time in sixteen).
        int signatureStart = valid.indexOf("signature=") + "signature=".length();
        char flipped = valid.charAt(signatureStart) == '0' ? '1' : '0';
        String tampered = valid.substring(0, signatureStart) + flipped + valid.substring(signatureStart + 1);
        mockMvc.perform(get(tampered)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/media/" + assetId + "/content?expires=" + Instant.now().plusSeconds(300)
                .getEpochSecond() + "&signature=deadbeef")).andExpect(status().isForbidden());

        long expired = Instant.now().minus(Duration.ofMinutes(1)).getEpochSecond();
        mockMvc.perform(get("/api/v1/media/" + assetId + "/content?expires=" + expired + "&signature="
                        + mediaSigner.sign(assetId, expired)))
                .andExpect(status().isForbidden());

        // A signature for one asset must not unlock another.
        long soon = Instant.now().plusSeconds(120).getEpochSecond();
        mockMvc.perform(get("/api/v1/media/" + otherAssetId + "/content?expires=" + soon + "&signature="
                        + mediaSigner.sign(assetId, soon)))
                .andExpect(status().isForbidden());
        // Extending the expiry invalidates the signature.
        mockMvc.perform(get("/api/v1/media/" + assetId + "/content?expires=" + (soon + 86400) + "&signature="
                        + mediaSigner.sign(assetId, soon)))
                .andExpect(status().isForbidden());
        // And the untouched link still works.
        mockMvc.perform(get(valid)).andExpect(status().isOk());
    }

    @Test
    void uploadsAreValidatedByExtensionDeclaredTypeContentSizeAndEmptiness() throws Exception {
        MockHttpSession admin = login("media-validation-admin@example.com", Role.ADMIN);

        // disallowed extension
        assertThat(upload(admin, "admin", "run.exe", "application/octet-stream", PDF_BYTES).getResponse()
                .getStatus()).isEqualTo(400);
        // html disguised as a pdf by extension and declared type
        assertThat(upload(admin, "admin", "page.pdf", "application/pdf",
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)).getResponse()
                .getStatus()).isEqualTo(400);
        // declared type disagrees with the extension
        assertThat(upload(admin, "admin", "worksheet.pdf", "image/png", PDF_BYTES).getResponse().getStatus())
                .isEqualTo(400);
        // empty
        assertThat(upload(admin, "admin", "empty.pdf", "application/pdf", new byte[0]).getResponse().getStatus())
                .isEqualTo(400);
        // over the configured limit (1024 bytes in this test class)
        byte[] big = new byte[2048];
        System.arraycopy(PDF_BYTES, 0, big, 0, PDF_BYTES.length);
        assertThat(upload(admin, "admin", "big.pdf", "application/pdf", big).getResponse().getStatus())
                .isEqualTo(413);
    }

    @Test
    void uploadsAreRateLimitedPerUser() throws Exception {
        MockHttpSession admin = login("media-rate-admin@example.com", Role.ADMIN);

        for (int i = 0; i < 5; i++) {
            assertThat(upload(admin, "admin", "worksheet.pdf", "application/pdf", PDF_BYTES).getResponse()
                    .getStatus()).isEqualTo(201);
        }
        assertThat(upload(admin, "admin", "worksheet.pdf", "application/pdf", PDF_BYTES).getResponse()
                .getStatus()).isEqualTo(429);
    }

    @Test
    void onlyTeachersAndAdminsCanUpload() throws Exception {
        MockHttpSession student = login("media-student-upload@example.com", Role.STUDENT);

        assertThat(upload(student, "teacher", "worksheet.pdf", "application/pdf", PDF_BYTES).getResponse()
                .getStatus()).isEqualTo(403);
        mockMvc.perform(multipart("/api/v1/teacher/media")
                        .file(new MockMultipartFile("file", "worksheet.pdf", "application/pdf", PDF_BYTES))
                        .with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void signedUrlAccessFollowsRoleOwnershipEnrollmentAndLessonAvailability() throws Exception {
        MockHttpSession owner = login("media-owner@example.com", Role.TEACHER);
        MockHttpSession colleague = login("media-colleague@example.com", Role.TEACHER);
        MockHttpSession outsider = login("media-outsider@example.com", Role.TEACHER);
        MockHttpSession admin = login("media-access-admin@example.com", Role.ADMIN);
        MockHttpSession enrolled = login("media-enrolled@example.com", Role.STUDENT);
        MockHttpSession unpaid = login("media-unpaid@example.com", Role.STUDENT);
        MockHttpSession stranger = login("media-stranger@example.com", Role.STUDENT);
        Course course = persistCourse("media-access-course");
        assignTeacher("media-owner@example.com", course);
        assignTeacher("media-colleague@example.com", course);
        enroll("media-enrolled@example.com", course, EnrollmentStatus.ACTIVE);
        enroll("media-unpaid@example.com", course, EnrollmentStatus.PENDING_PAYMENT);

        Lesson openLesson = persistLesson(course, 1, "always");
        Lesson lockedLesson = persistLesson(course, 2, "sequential"); // locked: lesson 1 is not completed
        UUID openAsset = uploadPdf(owner, "teacher");
        UUID lockedAsset = uploadPdf(owner, "teacher");
        attachPdf(owner, "teacher", openLesson, openAsset);
        attachPdf(owner, "teacher", lockedLesson, lockedAsset);

        for (MockHttpSession allowed : List.of(owner, colleague, admin, enrolled)) {
            mockMvc.perform(post("/api/v1/media/" + openAsset + "/signed-url").with(csrf()).session(allowed))
                    .andExpect(status().isOk());
        }
        for (MockHttpSession denied : List.of(outsider, unpaid, stranger)) {
            mockMvc.perform(post("/api/v1/media/" + openAsset + "/signed-url").with(csrf()).session(denied))
                    .andExpect(status().isForbidden());
        }
        // The enrolled student must not get files of a locked lesson.
        mockMvc.perform(post("/api/v1/media/" + lockedAsset + "/signed-url").with(csrf()).session(enrolled))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/media/" + openAsset + "/signed-url").with(csrf()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/media/" + UUID.randomUUID() + "/signed-url").with(csrf()).session(admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void attachingMediaIsRestrictedAndTypeChecked() throws Exception {
        MockHttpSession owner = login("media-attach-owner@example.com", Role.TEACHER);
        MockHttpSession other = login("media-attach-other@example.com", Role.TEACHER);
        Course course = persistCourse("media-attach-course");
        assignTeacher("media-attach-owner@example.com", course);
        assignTeacher("media-attach-other@example.com", course);
        Lesson lesson = persistLesson(course, 1, "always");
        UUID assetId = uploadPdf(owner, "teacher");
        String url = "/api/v1/teacher/lessons/" + lesson.getId() + "/content";

        // a colleague cannot attach someone else's upload
        mockMvc.perform(post(url).with(csrf()).session(other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"document\",\"title\":\"x\",\"mediaAssetId\":\"%s\"}"
                                .formatted(assetId)))
                .andExpect(status().isForbidden());
        // a PDF is not a video
        mockMvc.perform(post(url).with(csrf()).session(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"video\",\"title\":\"x\",\"mediaAssetId\":\"%s\"}"
                                .formatted(assetId)))
                .andExpect(status().isBadRequest());
        // text and link content cannot use an upload
        mockMvc.perform(post(url).with(csrf()).session(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"text\",\"title\":\"x\",\"bodyText\":\"y\",\"mediaAssetId\":\"%s\"}"
                                .formatted(assetId)))
                .andExpect(status().isBadRequest());
        // not both a URL and an upload
        mockMvc.perform(post(url).with(csrf()).session(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"document\",\"title\":\"x\",\"resourceUrl\":\"https://a.example/d.pdf\","
                                + "\"mediaAssetId\":\"%s\"}".formatted(assetId)))
                .andExpect(status().isBadRequest());
        // unknown asset
        mockMvc.perform(post(url).with(csrf()).session(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"document\",\"title\":\"x\",\"mediaAssetId\":\"%s\"}"
                                .formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }
}
