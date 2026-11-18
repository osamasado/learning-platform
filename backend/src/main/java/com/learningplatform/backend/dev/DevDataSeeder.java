package com.learningplatform.backend.dev;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.assignment.Assignment;
import com.learningplatform.backend.assignment.AssignmentRepository;
import com.learningplatform.backend.assignment.AssignmentStatus;
import com.learningplatform.backend.assignment.Question;
import com.learningplatform.backend.assignment.QuestionOption;
import com.learningplatform.backend.assignment.QuestionRepository;
import com.learningplatform.backend.assignment.QuestionType;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseTeacher;
import com.learningplatform.backend.course.CourseTeacherRepository;
import com.learningplatform.backend.course.CourseTranslation;
import com.learningplatform.backend.enrollment.Enrollment;
import com.learningplatform.backend.enrollment.EnrollmentRepository;
import com.learningplatform.backend.enrollment.EnrollmentStatus;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonContent;
import com.learningplatform.backend.lesson.LessonContentRepository;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

import lombok.RequiredArgsConstructor;

/**
 * Local development data: accounts for every role and one small course, so the platform can be used end to end
 * without going through the admin API first.
 *
 * <p>{@link DevDataSeedRunner} calls this at startup only when {@code app.dev-seed.enabled=true}, which only
 * {@code application-dev.properties} sets. It also refuses to run when the {@code prod} profile is active. The
 * password for all seeded accounts is {@code app.dev-seed.password}. Running again does nothing once the admin
 * account exists.
 *
 * <p>No attempts or uploaded files are seeded: a student creates those through the UI, which is the flow worth testing.
 */
@Component
@RequiredArgsConstructor
public class DevDataSeeder {

    public static final String ADMIN_EMAIL = "admin@learning.test";
    public static final String TEACHER_EMAIL = "teacher@learning.test";
    public static final String STUDENT_EMAIL = "student@learning.test";
    public static final String STUDENT2_EMAIL = "student2@learning.test";
    public static final String COURSE_SLUG = "dev-german-a1";

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CourseRepository courseRepository;
    private final CourseTeacherRepository courseTeacherRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final LessonRepository lessonRepository;
    private final LessonContentRepository lessonContentRepository;
    private final AssignmentRepository assignmentRepository;
    private final QuestionRepository questionRepository;
    private final Environment environment;

    @Transactional
    public void seed() {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("The dev seed must never run with the prod profile.");
        }
        String password = environment.getProperty("app.dev-seed.password");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("app.dev-seed.password must be set when the dev seed is enabled.");
        }
        if (userRepository.existsByEmail(ADMIN_EMAIL)) {
            log.info("Dev seed data already present, skipping.");
            return;
        }

        String hash = passwordEncoder.encode(password);
        saveUser(ADMIN_EMAIL, "Dev Admin", Role.ADMIN, hash);
        User teacher = saveUser(TEACHER_EMAIL, "Dev Teacher", Role.TEACHER, hash);
        User student = saveUser(STUDENT_EMAIL, "Dev Student", Role.STUDENT, hash);
        User student2 = saveUser(STUDENT2_EMAIL, "Dev Student Two", Role.STUDENT, hash);

        Course course = saveCourse();
        CourseTeacher assignment = new CourseTeacher();
        assignment.setCourse(course);
        assignment.setTeacher(teacher);
        assignment.setCreatedAt(Instant.now());
        courseTeacherRepository.save(assignment);
        enroll(course, student);
        enroll(course, student2);

        Lesson first = saveLesson(course, 1, "Greetings", "always");
        saveLesson(course, 2, "Introducing yourself", "sequential");
        saveLesson(course, 3, "Numbers and dates", "sequential");
        saveContent(first, "text", "Welcome", "Read the greetings below, then take the quiz.", null, 0);
        saveContent(first, "link", "Pronunciation guide", null, "https://en.wikipedia.org/wiki/German_phonology", 1);
        saveQuiz(first);

        log.info("Dev seed data created. Log in as {}, {}, {} or {} with app.dev-seed.password.", ADMIN_EMAIL,
                TEACHER_EMAIL, STUDENT_EMAIL, STUDENT2_EMAIL);
    }

    private User saveUser(String email, String fullName, String role, String hash) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(hash);
        user.setFullName(fullName);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setLocale("en");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return userRepository.save(user);
    }

    private Course saveCourse() {
        Course course = new Course();
        course.setSlug(COURSE_SLUG);
        course.setStatus("published");
        course.setLevel("A1");
        course.setLanguage("de");
        course.setDurationWeeks(4);
        course.setSyllabusHighlights(List.of("Greetings", "Introductions", "Numbers"));
        course.setCreatedAt(Instant.now());
        course.setUpdatedAt(Instant.now());
        CourseTranslation en = new CourseTranslation();
        en.setCourse(course);
        en.setLocale("en");
        en.setTitle("German A1 (dev sample)");
        en.setDescription("A small sample course for local development.");
        course.setTranslations(new java.util.ArrayList<>(List.of(en)));
        return courseRepository.save(course);
    }

    private void enroll(Course course, User student) {
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setStudent(student);
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setEnrolledAt(Instant.now());
        enrollment.setActivatedAt(Instant.now());
        enrollment.setCreatedAt(Instant.now());
        enrollment.setUpdatedAt(Instant.now());
        enrollmentRepository.save(enrollment);
    }

    private Lesson saveLesson(Course course, int sequence, String title, String mode) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle(title);
        lesson.setDescription("Dev sample lesson " + sequence);
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(LessonStatus.PUBLISHED);
        lesson.setAvailabilityMode(mode);
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private void saveContent(Lesson lesson, String type, String title, String body, String url, int order) {
        LessonContent content = new LessonContent();
        content.setLesson(lesson);
        content.setContentType(type);
        content.setTitle(title);
        content.setBodyText(body);
        content.setResourceUrl(url);
        content.setSortOrder(order);
        content.setCreatedAt(Instant.now());
        content.setUpdatedAt(Instant.now());
        lessonContentRepository.save(content);
    }

    /** Required to unlock lesson 2; four auto-graded questions plus a file upload that a teacher grades. */
    private void saveQuiz(Lesson lesson) {
        Assignment quiz = new Assignment();
        quiz.setLesson(lesson);
        quiz.setTitle("Greetings quiz");
        quiz.setInstructions("Answer every question. The last one is graded by your teacher.");
        quiz.setMaxAttempts(3);
        quiz.setAttemptScoring("highest");
        quiz.setRequiredToUnlock(true);
        quiz.setPassPercentage(50);
        quiz.setStatus(AssignmentStatus.PUBLISHED);
        quiz.setCreatedAt(Instant.now());
        quiz.setUpdatedAt(Instant.now());
        quiz = assignmentRepository.save(quiz);

        saveQuestion(quiz, QuestionType.SINGLE_CHOICE, "How do you say good morning?", 0, true,
                new String[] {"Guten Morgen", "Gute Nacht", "Auf Wiedersehen"}, 0);
        saveQuestion(quiz, QuestionType.MULTIPLE_CHOICE, "Which are greetings?", 1, true,
                new String[] {"Hallo", "Tschüss", "Danke", "Guten Tag"}, 0, 3);
        saveQuestion(quiz, QuestionType.TRUE_FALSE, "\"Danke\" means thank you.", 2, true,
                new String[] {"True", "False"}, 0);
        Question shortText = saveQuestion(quiz, QuestionType.SHORT_TEXT, "Write \"hello\" in German.", 3, true,
                new String[0]);
        shortText.setAcceptedAnswers(List.of("Hallo"));
        questionRepository.save(shortText);
        saveQuestion(quiz, QuestionType.FILE_UPLOAD, "Upload a photo of your handwritten introduction (PDF, PNG or JPG).",
                4, false, new String[0]);
    }

    private Question saveQuestion(Assignment assignment, String type, String prompt, int order, boolean autoGraded,
            String[] optionTexts, int... correctIndexes) {
        Question question = new Question();
        question.setAssignment(assignment);
        question.setQuestionType(type);
        question.setPrompt(prompt);
        question.setPoints(new BigDecimal("2.00"));
        question.setSortOrder(order);
        question.setAutoGraded(autoGraded);
        question.setCreatedAt(Instant.now());
        question.setUpdatedAt(Instant.now());
        for (int i = 0; i < optionTexts.length; i++) {
            QuestionOption option = new QuestionOption();
            option.setQuestion(question);
            option.setOptionText(optionTexts[i]);
            option.setSortOrder(i);
            for (int correct : correctIndexes) {
                option.setCorrect(option.isCorrect() || correct == i);
            }
            question.getOptions().add(option);
        }
        return questionRepository.save(question);
    }
}
