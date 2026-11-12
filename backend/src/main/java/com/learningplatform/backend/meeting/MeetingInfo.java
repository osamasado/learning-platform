package com.learningplatform.backend.meeting;

/** What a provider returns for a created meeting: its id at the provider and the link participants join with. */
public record MeetingInfo(String externalId, String joinUrl) {
}
