package com.learningplatform.backend.meeting;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.lesson.CreateLessonRequest;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonDto;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonService;

/**
 * Deliberately NOT {@code @Transactional}: after-commit listeners only fire for real commits, so these
 * tests commit for real and clean up after themselves.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, MeetingTestConfig.class})
class MeetingSyncAfterCommitTest {

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private LessonService lessonService;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private FakeMeetingProvider provider;

    private final List<UUID> createdCourseIds = new ArrayList<>();

    @BeforeEach
    void resetProvider() {
        provider.reset();
    }

    @AfterEach
    void cleanUp() {
        for (UUID courseId : createdCourseIds) {
            lessonRepository.deleteAll(lessonRepository.findByCourseId(courseId));
        }
        courseRepository.deleteAllById(createdCourseIds);
        createdCourseIds.clear();
    }

    private UUID persistCourse() {
        Course course = new Course();
        course.setSlug("after-commit-" + UUID.randomUUID());
        course.setStatus("published");
        course.setLevel("Beginner");
        course.setLanguage("en");
        course.setDurationWeeks(4);
        course.setSyllabusHighlights(List.of());
        course.setCreatedAt(Instant.now());
        course.setUpdatedAt(Instant.now());
        UUID id = courseRepository.save(course).getId();
        createdCourseIds.add(id);
        return id;
    }

    private CreateLessonRequest publishedLesson() {
        Instant start = Instant.now().plus(Duration.ofDays(2));
        return new CreateLessonRequest("Greetings", null, 1, start, start.plusSeconds(3600), null, "published", null);
    }

    @Test
    void theProviderRunsAfterCommitAndItsResultIsPersisted() {
        UUID courseId = persistCourse();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        LessonDto created = tx.execute(status -> lessonService.createLesson(courseId, publishedLesson()));

        assertThat(provider.calls).containsExactly("create");
        Lesson reloaded = lessonRepository.findById(created.id()).orElseThrow();
        assertThat(reloaded.getMeetingExternalId()).isEqualTo("fake-1");
        assertThat(reloaded.getMeetingUrl()).isEqualTo("https://fake.example/j/1");
    }

    @Test
    void aRolledBackChangeNeverCallsTheProvider() {
        UUID courseId = persistCourse();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        tx.executeWithoutResult(status -> {
            lessonService.createLesson(courseId, publishedLesson());
            status.setRollbackOnly();
        });

        assertThat(provider.calls).isEmpty();
        assertThat(lessonRepository.findByCourseId(courseId)).isEmpty();
    }

    @Test
    void aProviderOutageDoesNotStopTheLessonFromBeingSaved() {
        UUID courseId = persistCourse();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        provider.failing = true;

        LessonDto created = tx.execute(status -> lessonService.createLesson(courseId, publishedLesson()));

        Lesson reloaded = lessonRepository.findById(created.id()).orElseThrow();
        assertThat(reloaded.getTitle()).isEqualTo("Greetings");
        assertThat(reloaded.getMeetingExternalId()).isNull();
        assertThat(reloaded.getMeetingUrl()).isNull();
    }
}
