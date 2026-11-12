package com.learningplatform.backend.meeting;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

class MeetingSyncListenerTest {

    private final MeetingSyncService syncService = mock(MeetingSyncService.class);
    private final MeetingSyncListener listener =
            new MeetingSyncListener(syncService, TransactionOperations.withoutTransaction());

    @Test
    void delegatesToTheSyncService() {
        LessonMeetingEvent event = new LessonMeetingEvent(UUID.randomUUID(), LessonMeetingEvent.Action.SYNC);

        listener.onLessonChanged(event);

        verify(syncService).sync(event);
    }

    @Test
    void aProviderFailureIsSwallowedSoTheLessonChangeIsNeverAffected() {
        LessonMeetingEvent event = new LessonMeetingEvent(UUID.randomUUID(), LessonMeetingEvent.Action.CANCEL);
        doThrow(new MeetingProviderException("Zoom is down")).when(syncService).sync(event);

        assertThatCode(() -> listener.onLessonChanged(event)).doesNotThrowAnyException();
    }
}
