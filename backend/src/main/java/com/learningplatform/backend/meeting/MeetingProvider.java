package com.learningplatform.backend.meeting;

/**
 * Creates, updates, and cancels online meetings for lessons. Implementations are selected with
 * {@code app.meetings.provider}: {@code manual} (default; staff paste a link) or {@code zoom}.
 */
public interface MeetingProvider {

    /** False for the manual provider: the application never calls out and lesson links are entered by hand. */
    boolean isAutomatic();

    MeetingInfo createMeeting(MeetingDetails details);

    void updateMeeting(String externalId, MeetingDetails details);

    /** Cancelling an already-deleted meeting is not an error. */
    void cancelMeeting(String externalId);
}
