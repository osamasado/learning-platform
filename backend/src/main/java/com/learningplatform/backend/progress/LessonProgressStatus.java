package com.learningplatform.backend.progress;

public final class LessonProgressStatus {

    /** Reported for lessons the student has not opened; there is no database row for it. */
    public static final String NOT_STARTED = "not_started";
    public static final String IN_PROGRESS = "in_progress";
    public static final String COMPLETED = "completed";

    private LessonProgressStatus() {
    }
}
