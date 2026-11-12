package com.learningplatform.backend.lesson;

/** A student asked for a lesson whose availability rule is not (yet) satisfied. Maps to 403. */
public class LessonLockedException extends RuntimeException {

    private final String reason;

    public LessonLockedException(String reason) {
        super("This lesson is locked: " + reason);
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }
}
