package com.learningplatform.backend.meeting;

import java.util.ArrayList;
import java.util.List;

/** Records calls instead of talking to a real provider; can be told to fail. */
public class FakeMeetingProvider implements MeetingProvider {

    public final List<String> calls = new ArrayList<>();
    public final List<MeetingDetails> details = new ArrayList<>();
    public boolean failing;
    private int counter;

    public void reset() {
        calls.clear();
        details.clear();
        failing = false;
        counter = 0;
    }

    @Override
    public boolean isAutomatic() {
        return true;
    }

    @Override
    public MeetingInfo createMeeting(MeetingDetails meeting) {
        failIfRequested();
        counter++;
        calls.add("create");
        details.add(meeting);
        return new MeetingInfo("fake-" + counter, "https://fake.example/j/" + counter);
    }

    @Override
    public void updateMeeting(String externalId, MeetingDetails meeting) {
        failIfRequested();
        calls.add("update:" + externalId);
        details.add(meeting);
    }

    @Override
    public void cancelMeeting(String externalId) {
        failIfRequested();
        calls.add("cancel:" + externalId);
    }

    private void failIfRequested() {
        if (failing) {
            throw new MeetingProviderException("Simulated provider outage.");
        }
    }
}
