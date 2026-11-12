package com.learningplatform.backend.meeting;

import java.time.Instant;

public record MeetingDetails(String topic, Instant startsAt, int durationMinutes) {
}
