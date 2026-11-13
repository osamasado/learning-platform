package com.learningplatform.backend.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

/** File and audio answers (issue #65): authoring, upload rules, submission, and private access. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
@TestPropertySource(properties = {
        "app.media.local-root=target/test-media",
        "app.media.upload-rate-limit-per-minute=8"
})
class SubmissionUploadControllerTest {

    private static final byte[] PDF = "%PDF-1.4 homework".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] MP3 = "ID3 audio recording".getBytes(StandardCharsets.US_ASCII);

    private record Fixture(Assignment assignment, Question file, Question audio, Question single) {
    }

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
    private AssignmentRepository assignmentRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private AnswerRepository answerRepository;

    @Autowired
    private AssignmentAttemptRepository attemptRepository;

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

    private void enroll(String studentEmail, Course course) {
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(userRepository.findByEmail(studentEmail).orElseThrow());
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setEnrolledAt(Instant.now());
        enrollment.setCreatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());
        enrollmentRepository.save(enrollment);
    }

    private void assignTeacher(String teacherEmail, Course course) {
        CourseTeacher link = new CourseTeacher();
        link.setCourse(course);
        link.setTeacher(userRepository.findByEmail(teacherEmail).orElseThrow());
        link.setCreatedAt(Instant.now());
        courseTeacherRepository.save(link);
    }

    private Fixture persistAssignment(Course course) {
        return persistAssignment(course, 1);
    }

    private Fixture persistAssignment(Course course, int sequence) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(LessonStatus.PUBLISHED);
        lesson.setAvailabilityMode("always");
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        lesson = lessonRepository.save(lesson);

        Assignment assignment = new Assignment();
        assignment.setLesson(lesson);
        assignment.setTitle("Homework");
        assignment.setMaxAttempts(3);
        assignment.setAttemptScoring("highest");
        assignment.setStatus(AssignmentStatus.PUBLISHED);
        assignment.setCreatedAt(Instant.now());
        assignment.setUpdatedAt(Instant.now());
        assignment = assignmentRepository.save(assignment);

        Question file = persistQuestion(assignment, QuestionType.FILE_UPLOAD, "Upload your worksheet", 0, false);
        Question audio = persistQuestion(assignment, QuestionType.AUDIO_UPLOAD, "Record yourself", 1, false);
        Question single = persistQuestion(assignment, QuestionType.SINGLE_CHOICE, "Pick one", 2, true);
        QuestionOption option = new QuestionOption();
        option.setQuestion(single);
        option.setOptionText("Yes");
        option.setCorrect(true);
        single.getOptions().add(option);
        QuestionOption other = new QuestionOption();
        other.setQuestion(single);
        other.setOptionText("No");
        other.setSortOrder(1);
        single.getOptions().add(other);
        questionRepository.saveAndFlush(single);
        return new Fixture(assignment, file, audio, single);
    }

    private Question persistQuestion(Assignment assignment, String type, String prompt, int order,
            boolean autoGraded) {
        Question question = new Question();
        question.setAssignment(assignment);
        question.setQuestionType(type);
        question.setPrompt(prompt);
        question.setPoints(new BigDecimal("5.00"));
        question.setSortOrder(order);
        question.setAutoGraded(autoGraded);
        question.setCreatedAt(Instant.now());
        question.setUpdatedAt(Instant.now());
        return questionRepository.saveAndFlush(question);
    }

    private String startAttempt(MockHttpSession student, Fixture f) throws Exception {
        String json = mockMvc.perform(post("/api/v1/student/assignments/" + f.assignment().getId() + "/attempts")
                        .with(csrf()).session(student))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private String fileUrl(String attemptId, Question question) {
        return "/api/v1/student/attempts/" + attemptId + "/questions/" + question.getId() + "/file";
    }

    private org.springframework.test.web.servlet.ResultActions upload(MockHttpSession student, String attemptId,
            Question question, String filename, String contentType, byte[] bytes) throws Exception {
        return mockMvc.perform(multipart(fileUrl(attemptId, question))
                .file(new MockMultipartFile("file", filename, contentType, bytes)).with(csrf()).session(student));
    }

    @Test
    void uploadQuestionsAreAuthoredWithoutAnOptionsOrAnAnswerKeyAndNeedATeacher() throws Exception {
        MockHttpSession admin = login("up-admin@example.com", Role.ADMIN);
        Course course = persistCourse("up-author");
        String base = "/api/v1/admin/assignments/" + persistAssignment(course).assignment().getId() + "/questions";

        for (String type : new String[] {"file_upload", "audio_upload"}) {
            mockMvc.perform(post(base).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionType\":\"" + type + "\",\"prompt\":\"Upload\",\"points\":5}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.questionType").value(type))
                    .andExpect(jsonPath("$.autoGraded").value(false));
            mockMvc.perform(post(base).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionType\":\"" + type + "\",\"prompt\":\"Upload\",\"points\":5,"
                                    + "\"options\":[{\"text\":\"A\",\"correct\":true},{\"text\":\"B\"}]}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post(base).with(csrf()).session(admin).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionType\":\"" + type + "\",\"prompt\":\"Upload\",\"points\":5,"
                                    + "\"acceptedAnswers\":[\"x\"]}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void aStudentUploadsReplacesAndRemovesAFileAnswer() throws Exception {
        MockHttpSession student = login("up-student@example.com", Role.STUDENT);
        Course course = persistCourse("up-flow");
        enroll("up-student@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = startAttempt(student, f);

        MvcResult first = upload(student, attemptId, f.file(), "worksheet.pdf", "application/pdf", PDF)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answers", hasSize(1)))
                .andExpect(jsonPath("$.answers[0].questionId").value(f.file().getId().toString()))
                .andExpect(jsonPath("$.answers[0].fileName").value("worksheet.pdf"))
                .andExpect(jsonPath("$.answers[0].selectedOptionIds", hasSize(0)))
                .andReturn();
        String firstAsset = JsonPath.read(first.getResponse().getContentAsString(), "$.answers[0].mediaAssetId");

        upload(student, attemptId, f.audio(), "voice.mp3", "audio/mpeg", MP3).andExpect(status().isOk())
                .andExpect(jsonPath("$.answers", hasSize(2)));

        // Replacing keeps one answer per question and points it at the new file.
        MvcResult replaced = upload(student, attemptId, f.file(), "second.pdf", "application/pdf", PDF)
                .andExpect(status().isOk()).andExpect(jsonPath("$.answers", hasSize(2))).andReturn();
        List<String> secondAssets = JsonPath.read(replaced.getResponse().getContentAsString(),
                "$.answers[?(@.questionId=='" + f.file().getId() + "')].mediaAssetId");
        String secondAsset = secondAssets.get(0);
        assertThat(secondAsset).isNotEqualTo(firstAsset);
        assertThat(answerRepository.findByAttemptId(UUID.fromString(attemptId))).hasSize(2);

        mockMvc.perform(delete(fileUrl(attemptId, f.file())).with(csrf()).session(student))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answers", hasSize(1)));
    }

    @Test
    void uploadsAreCheckedAgainstTheQuestionTypeAndTheMediaRules() throws Exception {
        MockHttpSession student = login("up-rules@example.com", Role.STUDENT);
        Course course = persistCourse("up-rules");
        enroll("up-rules@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = startAttempt(student, f);

        // A document where audio is expected, and audio where a document is expected.
        upload(student, attemptId, f.audio(), "voice.pdf", "application/pdf", PDF).andExpect(status().isBadRequest());
        upload(student, attemptId, f.file(), "voice.mp3", "audio/mpeg", MP3).andExpect(status().isBadRequest());
        // Not allowed at all, and content that does not match its extension.
        upload(student, attemptId, f.file(), "run.exe", "application/octet-stream", PDF)
                .andExpect(status().isBadRequest());
        upload(student, attemptId, f.file(), "fake.pdf", "application/pdf",
                "<html>not a pdf</html>".getBytes(StandardCharsets.US_ASCII)).andExpect(status().isBadRequest());
        upload(student, attemptId, f.file(), "empty.pdf", "application/pdf", new byte[0])
                .andExpect(status().isBadRequest());
        // A choice question is not answered with a file, and an upload question not with JSON.
        upload(student, attemptId, f.single(), "worksheet.pdf", "application/pdf", PDF)
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/student/attempts/" + attemptId + "/answers").with(csrf()).session(student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"" + f.file().getId()
                                + "\",\"textResponse\":\"see my file\"}]}"))
                .andExpect(status().isBadRequest());
        // A question of another assignment is not a valid target.
        upload(student, attemptId, persistAssignment(course, 2).file(), "worksheet.pdf", "application/pdf", PDF)
                .andExpect(status().isBadRequest());
        assertThat(answerRepository.findByAttemptId(UUID.fromString(attemptId))).isEmpty();
    }

    @Test
    void aSubmittedFileKeepsTheAttemptWaitingForATeacherAndLocksTheUpload() throws Exception {
        MockHttpSession student = login("up-submit@example.com", Role.STUDENT);
        Course course = persistCourse("up-submit");
        enroll("up-submit@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = startAttempt(student, f);
        upload(student, attemptId, f.file(), "worksheet.pdf", "application/pdf", PDF).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/student/attempts/" + attemptId + "/submit").with(csrf()).session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("submitted"))
                .andExpect(jsonPath("$.score").doesNotExist())
                .andExpect(jsonPath("$.answers[0].fileName").value("worksheet.pdf"));
        AssignmentAttempt stored = attemptRepository.findAll().get(0);
        assertThat(stored.getGradedAt()).isNull();

        upload(student, attemptId, f.file(), "again.pdf", "application/pdf", PDF).andExpect(status().isBadRequest());
        mockMvc.perform(delete(fileUrl(attemptId, f.file())).with(csrf()).session(student))
                .andExpect(status().isBadRequest());

        // Without a file the same assignment has nothing for a teacher, so the next attempt is graded.
        String secondAttempt = startAttempt(student, f);
        mockMvc.perform(post("/api/v1/student/attempts/" + secondAttempt + "/submit").with(csrf()).session(student))
                .andExpect(jsonPath("$.status").value("graded"))
                .andExpect(jsonPath("$.score").value(0.0));
    }

    @Test
    void onlyTheOwnerTheAssignedTeacherAndAdminsCanOpenASubmittedFile() throws Exception {
        MockHttpSession owner = login("up-owner@example.com", Role.STUDENT);
        MockHttpSession otherStudent = login("up-other@example.com", Role.STUDENT);
        MockHttpSession teacher = login("up-teacher@example.com", Role.TEACHER);
        MockHttpSession outsider = login("up-outsider@example.com", Role.TEACHER);
        MockHttpSession admin = login("up-root@example.com", Role.ADMIN);
        Course course = persistCourse("up-access");
        enroll("up-owner@example.com", course);
        enroll("up-other@example.com", course); // same course, same lesson, still no access to others' work
        assignTeacher("up-teacher@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = startAttempt(owner, f);
        String attempt = upload(owner, attemptId, f.file(), "worksheet.pdf", "application/pdf", PDF)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String assetId = JsonPath.read(attempt, "$.answers[0].mediaAssetId");

        for (MockHttpSession allowed : List.of(owner, teacher, admin)) {
            MvcResult signed = mockMvc.perform(post("/api/v1/media/" + assetId + "/signed-url").with(csrf())
                            .session(allowed))
                    .andExpect(status().isOk()).andReturn();
            String url = "/api/v1" + JsonPath.<String>read(signed.getResponse().getContentAsString(), "$.url");
            byte[] downloaded = mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse()
                    .getContentAsByteArray();
            assertThat(downloaded).isEqualTo(PDF);
        }
        for (MockHttpSession denied : List.of(otherStudent, outsider)) {
            mockMvc.perform(post("/api/v1/media/" + assetId + "/signed-url").with(csrf()).session(denied))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/v1/media/" + assetId + "/signed-url").with(csrf()))
                .andExpect(status().isUnauthorized());

        // The other student cannot touch the owner's attempt either.
        upload(otherStudent, attemptId, f.file(), "mine.pdf", "application/pdf", PDF)
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(fileUrl(attemptId, f.file())).with(csrf()).session(otherStudent))
                .andExpect(status().isForbidden());
    }

    @Test
    void uploadsAreRateLimitedPerUser() throws Exception {
        MockHttpSession student = login("up-limit@example.com", Role.STUDENT);
        Course course = persistCourse("up-limit");
        enroll("up-limit@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = startAttempt(student, f);

        for (int i = 0; i < 8; i++) {
            upload(student, attemptId, f.file(), "w" + i + ".pdf", "application/pdf", PDF)
                    .andExpect(status().isOk());
        }
        upload(student, attemptId, f.file(), "w5.pdf", "application/pdf", PDF).andExpect(status().isTooManyRequests());
    }

    @Test
    void uploadEndpointsRequireAStudentAndAnActiveEnrollment() throws Exception {
        MockHttpSession teacher = login("up-t2@example.com", Role.TEACHER);
        MockHttpSession withdrawn = login("up-gone@example.com", Role.STUDENT);
        MockHttpSession student = login("up-here@example.com", Role.STUDENT);
        Course course = persistCourse("up-guard");
        enroll("up-here@example.com", course);
        Fixture f = persistAssignment(course);
        String attemptId = startAttempt(student, f);

        upload(teacher, attemptId, f.file(), "worksheet.pdf", "application/pdf", PDF)
                .andExpect(status().isForbidden());
        upload(withdrawn, attemptId, f.file(), "worksheet.pdf", "application/pdf", PDF)
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart(fileUrl(attemptId, f.file()))
                        .file(new MockMultipartFile("file", "worksheet.pdf", "application/pdf", PDF)).with(csrf()))
                .andExpect(status().isUnauthorized());
    }
}
