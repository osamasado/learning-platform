package com.learningplatform.backend.meeting;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Runs meeting sync after the lesson change has committed, in its own new transaction. A provider
 * failure is logged and swallowed: lesson saving never fails because Zoom is down, and the lesson
 * simply keeps working with a manually entered link. TODO: automatic retry (a scheduled job could
 * re-sync published lessons that have no meeting yet) is not implemented.
 */
@Component
public class MeetingSyncListener {

    private static final Logger log = LoggerFactory.getLogger(MeetingSyncListener.class);

    private final MeetingSyncService meetingSyncService;
    private final TransactionOperations newTransaction;

    public MeetingSyncListener(MeetingSyncService meetingSyncService,
            @Qualifier("meetingSyncTransaction") TransactionOperations newTransaction) {
        this.meetingSyncService = meetingSyncService;
        this.newTransaction = newTransaction;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLessonChanged(LessonMeetingEvent event) {
        try {
            newTransaction.executeWithoutResult(status -> meetingSyncService.sync(event));
        } catch (RuntimeException e) {
            log.error("Meeting sync failed for lesson {} ({}); the lesson was saved and keeps its current link.",
                    event.lessonId(), event.action(), e);
        }
    }
}
