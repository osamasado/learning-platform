package com.learningplatform.backend.meeting;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Default provider: no external calls; teachers and admins enter the meeting link on the lesson themselves. */
@Component
@ConditionalOnProperty(prefix = "app.meetings", name = "provider", havingValue = "manual", matchIfMissing = true)
public class ManualMeetingProvider implements MeetingProvider {

    @Override
    public boolean isAutomatic() {
        return false;
    }

    @Override
    public MeetingInfo createMeeting(MeetingDetails details) {
        throw new UnsupportedOperationException("The manual meeting provider does not create meetings.");
    }

    @Override
    public void updateMeeting(String externalId, MeetingDetails details) {
        throw new UnsupportedOperationException("The manual meeting provider does not update meetings.");
    }

    @Override
    public void cancelMeeting(String externalId) {
        throw new UnsupportedOperationException("The manual meeting provider does not cancel meetings.");
    }
}
