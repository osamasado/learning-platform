package com.learningplatform.backend.meeting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.lesson.CancelLessonRequest;
import com.learningplatform.backend.lesson.CreateLessonRequest;
import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonDto;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonService;
import com.learningplatform.backend.lesson.LessonStatus;
import com.learningplatform.backend.lesson.LessonWorkflowService;
import com.learningplatform.backend.lesson.MakeupLessonRequest;
import com.learningplatform.backend.lesson.UpdateLessonRequest;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

/**
 * Sync rules are tested by calling {@link MeetingSyncService#sync} directly: these tests run inside a
 * rolled-back transaction, in which after-commit listeners never fire. The after-commit behavior
 * itself is covered by {@link MeetingSyncAfterCommitTest}.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, MeetingTestConfig.class})
@Transactional
@RecordApplicationEvents
class MeetingSyncServiceTest {

    @Autowired
    private MeetingSyncService syncService;

    @Autowired
    private FakeMeetingProvider provider;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private LessonService lessonService;

    @Autowired
    private LessonWorkflowService workflowService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApplicationEvents events;

    @BeforeEach
    void resetProvider() {
        provider.reset();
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

    private Lesson persistLesson(Course course, int sequence, String status, String meetingUrl, boolean scheduled) {
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle("Greetings");
        lesson.setSequenceNumber(sequence);
        lesson.setStatus(status);
        lesson.setAvailabilityMode("always");
        lesson.setMeetingUrl(meetingUrl);
        if (scheduled) {
            lesson.setStartsAt(Instant.now().plus(Duration.ofDays(2)));
            lesson.setEndsAt(Instant.now().plus(Duration.ofDays(2)).plus(Duration.ofMinutes(90)));
        }
        lesson.setCreatedAt(Instant.now());
        lesson.setUpdatedAt(Instant.now());
        return lessonRepository.save(lesson);
    }

    private static LessonMeetingEvent sync(Lesson lesson) {
        return new LessonMeetingEvent(lesson.getId(), LessonMeetingEvent.Action.SYNC);
    }

    @Test
    void createsAMeetingForAPublishedScheduledLessonWithoutALink() {
        Course course = persistCourse("meeting-create");
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, null, true);

        syncService.sync(sync(lesson));

        assertThat(provider.calls).containsExactly("create");
        assertThat(provider.details.get(0).topic()).isEqualTo("meeting-create: Greetings");
        assertThat(provider.details.get(0).durationMinutes()).isEqualTo(90);
        Lesson reloaded = lessonRepository.findById(lesson.getId()).orElseThrow();
        assertThat(reloaded.getMeetingExternalId()).isEqualTo("fake-1");
        assertThat(reloaded.getMeetingUrl()).isEqualTo("https://fake.example/j/1");
    }

    @Test
    void updatesTheExistingMeetingInsteadOfCreatingAnother() {
        Course course = persistCourse("meeting-update");
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, null, true);

        syncService.sync(sync(lesson));
        syncService.sync(sync(lesson));

        assertThat(provider.calls).containsExactly("create", "update:fake-1");
    }

    @Test
    void aManuallyEnteredLinkWinsAndNoMeetingIsCreated() {
        Course course = persistCourse("meeting-manual");
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, "https://my.zoom.example/j/42", true);

        syncService.sync(sync(lesson));

        assertThat(provider.calls).isEmpty();
        assertThat(lessonRepository.findById(lesson.getId()).orElseThrow().getMeetingUrl())
                .isEqualTo("https://my.zoom.example/j/42");
    }

    @Test
    void draftsAndUnscheduledLessonsGetNoMeeting() {
        Course course = persistCourse("meeting-skip");
        Lesson draft = persistLesson(course, 1, LessonStatus.DRAFT, null, true);
        Lesson unscheduled = persistLesson(course, 2, LessonStatus.PUBLISHED, null, false);

        syncService.sync(sync(draft));
        syncService.sync(sync(unscheduled));

        assertThat(provider.calls).isEmpty();
    }

    @Test
    void cancellingDeletesTheMeetingAndClearsTheProviderLink() {
        Course course = persistCourse("meeting-cancel");
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, null, true);
        syncService.sync(sync(lesson));
        lesson.setStatus(LessonStatus.CANCELLED);
        lessonRepository.save(lesson);

        syncService.sync(new LessonMeetingEvent(lesson.getId(), LessonMeetingEvent.Action.CANCEL));

        assertThat(provider.calls).containsExactly("create", "cancel:fake-1");
        Lesson reloaded = lessonRepository.findById(lesson.getId()).orElseThrow();
        assertThat(reloaded.getMeetingExternalId()).isNull();
        assertThat(reloaded.getMeetingUrl()).isNull();
    }

    @Test
    void cancellingALessonWithAManualLinkCallsNoProviderAndKeepsTheLink() {
        Course course = persistCourse("meeting-cancel-manual");
        Lesson lesson = persistLesson(course, 1, LessonStatus.CANCELLED, "https://my.zoom.example/j/7", true);

        syncService.sync(new LessonMeetingEvent(lesson.getId(), LessonMeetingEvent.Action.CANCEL));

        assertThat(provider.calls).isEmpty();
        assertThat(lessonRepository.findById(lesson.getId()).orElseThrow().getMeetingUrl())
                .isEqualTo("https://my.zoom.example/j/7");
    }

    @Test
    void aProviderFailureSurfacesFromSyncAndLeavesTheLessonUntouched() {
        Course course = persistCourse("meeting-failure");
        Lesson lesson = persistLesson(course, 1, LessonStatus.PUBLISHED, null, true);
        provider.failing = true;

        assertThatThrownBy(() -> syncService.sync(sync(lesson))).isInstanceOf(MeetingProviderException.class);

        Lesson reloaded = lessonRepository.findById(lesson.getId()).orElseThrow();
        assertThat(reloaded.getMeetingExternalId()).isNull();
        assertThat(reloaded.getMeetingUrl()).isNull();
    }

    @Test
    void anUnknownLessonIsIgnored() {
        syncService.sync(new LessonMeetingEvent(UUID.randomUUID(), LessonMeetingEvent.Action.SYNC));

        assertThat(provider.calls).isEmpty();
    }

    @Test
    void lessonChangesPublishTheMatchingEvents() {
        Course course = persistCourse("meeting-events");
        User admin = userRepository.save(TestUsers.build("meeting-events-admin@example.com", "hashed", Role.ADMIN,
                UserStatus.ACTIVE));

        LessonDto created = lessonService.createLesson(course.getId(), new CreateLessonRequest("Greetings", null, 1,
                Instant.now().plus(Duration.ofDays(2)), Instant.now().plus(Duration.ofDays(2)).plusSeconds(3600),
                null, "published", null));
        assertThat(events.stream(LessonMeetingEvent.class)).containsExactly(
                new LessonMeetingEvent(created.id(), LessonMeetingEvent.Action.SYNC));

        events.clear();
        lessonService.updateLesson(created.id(), new UpdateLessonRequest("Greetings 2", null, null, null, null,
                null, null, null));
        assertThat(events.stream(LessonMeetingEvent.class)).containsExactly(
                new LessonMeetingEvent(created.id(), LessonMeetingEvent.Action.SYNC));

        events.clear();
        workflowService.cancelLesson(admin, created.id(), new CancelLessonRequest("Illness"));
        assertThat(events.stream(LessonMeetingEvent.class)).containsExactly(
                new LessonMeetingEvent(created.id(), LessonMeetingEvent.Action.CANCEL));

        events.clear();
        LessonDto makeup = workflowService.scheduleMakeup(admin, created.id(), new MakeupLessonRequest(
                Instant.now().plus(Duration.ofDays(5)), Instant.now().plus(Duration.ofDays(5)).plusSeconds(3600),
                null, null));
        assertThat(events.stream(LessonMeetingEvent.class)).containsExactly(
                new LessonMeetingEvent(makeup.id(), LessonMeetingEvent.Action.SYNC));
    }

    @Test
    void aMakeupDoesNotInheritTheDeadProviderLinkSoItGetsAFreshMeeting() {
        Course course = persistCourse("meeting-makeup");
        User admin = userRepository.save(TestUsers.build("meeting-makeup-admin@example.com", "hashed", Role.ADMIN,
                UserStatus.ACTIVE));
        Lesson original = persistLesson(course, 1, LessonStatus.PUBLISHED, null, true);
        syncService.sync(sync(original)); // provider meeting fake-1 with a provider-managed link

        workflowService.cancelLesson(admin, original.getId(), new CancelLessonRequest("Holiday"));
        LessonDto makeup = workflowService.scheduleMakeup(admin, original.getId(), new MakeupLessonRequest(
                Instant.now().plus(Duration.ofDays(5)), Instant.now().plus(Duration.ofDays(5)).plusSeconds(3600),
                null, null));

        assertThat(makeup.meetingUrl()).isNull();

        // Simulate the after-commit handlers: the original meeting is deleted, the makeup gets its own.
        syncService.sync(new LessonMeetingEvent(original.getId(), LessonMeetingEvent.Action.CANCEL));
        syncService.sync(new LessonMeetingEvent(makeup.id(), LessonMeetingEvent.Action.SYNC));
        assertThat(provider.calls).containsExactly("create", "cancel:fake-1", "create");
        assertThat(lessonRepository.findById(makeup.id()).orElseThrow().getMeetingUrl())
                .isEqualTo("https://fake.example/j/2");
    }
}
