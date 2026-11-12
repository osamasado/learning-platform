package com.learningplatform.backend.meeting;

import java.util.UUID;

/**
 * Published inside the transaction that changed a lesson; handled only after that transaction
 * commits (see {@link MeetingSyncListener}), so a provider call never runs for a change that rolls back.
 */
public record LessonMeetingEvent(UUID lessonId, Action action) {

    public enum Action {
        /** The lesson was created or edited: create or update its meeting if the rules say so. */
        SYNC,
        /** The lesson was cancelled: delete its meeting. */
        CANCEL
    }
}
