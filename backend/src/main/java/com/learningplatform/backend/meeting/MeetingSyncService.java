package com.learningplatform.backend.meeting;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.learningplatform.backend.lesson.Lesson;
import com.learningplatform.backend.lesson.LessonRepository;
import com.learningplatform.backend.lesson.LessonStatus;

import lombok.RequiredArgsConstructor;

/**
 * Applies the meeting rules to a lesson using the configured {@link MeetingProvider}. Runs in the
 * caller's transaction (the listener supplies a fresh one after the original change committed).
 *
 * <p>Rules (all no-ops for the manual provider):
 * <ul>
 *   <li>Only {@code published} lessons with both a start and an end time get a meeting.</li>
 *   <li>A lesson that already has a provider meeting has it updated (topic, start, duration).</li>
 *   <li>A lesson with a manually entered link and no provider meeting is left alone: the manual link wins.</li>
 *   <li>Otherwise a meeting is created and its id and join link are stored on the lesson.</li>
 *   <li>A cancelled lesson has its provider meeting deleted; the provider-managed link is cleared.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class MeetingSyncService {

    private final MeetingProvider meetingProvider;
    private final LessonRepository lessonRepository;

    public void sync(LessonMeetingEvent event) {
        if (!meetingProvider.isAutomatic()) {
            return;
        }
        Lesson lesson = lessonRepository.findById(event.lessonId()).orElse(null);
        if (lesson == null) {
            return;
        }

        if (event.action() == LessonMeetingEvent.Action.CANCEL || LessonStatus.CANCELLED.equals(lesson.getStatus())) {
            cancelMeeting(lesson);
        } else if (LessonStatus.PUBLISHED.equals(lesson.getStatus())) {
            createOrUpdateMeeting(lesson);
        }
    }

    private void createOrUpdateMeeting(Lesson lesson) {
        if (lesson.getStartsAt() == null || lesson.getEndsAt() == null) {
            return;
        }
        MeetingDetails details = new MeetingDetails(lesson.getCourse().getSlug() + ": " + lesson.getTitle(),
                lesson.getStartsAt(),
                (int) Math.max(1, Duration.between(lesson.getStartsAt(), lesson.getEndsAt()).toMinutes()));

        if (lesson.getMeetingExternalId() != null) {
            meetingProvider.updateMeeting(lesson.getMeetingExternalId(), details);
        } else if (lesson.getMeetingUrl() == null || lesson.getMeetingUrl().isBlank()) {
            MeetingInfo info = meetingProvider.createMeeting(details);
            lesson.setMeetingExternalId(info.externalId());
            lesson.setMeetingUrl(info.joinUrl());
            lesson.setUpdatedAt(Instant.now());
            lessonRepository.save(lesson);
        }
    }

    private void cancelMeeting(Lesson lesson) {
        if (lesson.getMeetingExternalId() == null) {
            return;
        }
        meetingProvider.cancelMeeting(lesson.getMeetingExternalId());
        // With a provider meeting present the stored link is provider-managed and now dead.
        lesson.setMeetingExternalId(null);
        lesson.setMeetingUrl(null);
        lesson.setUpdatedAt(Instant.now());
        lessonRepository.save(lesson);
    }
}
