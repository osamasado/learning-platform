package com.learningplatform.backend.assignment;

public final class AttemptStatus {

    public static final String IN_PROGRESS = "in_progress";
    public static final String SUBMITTED = "submitted";
    /** Set by the grading issues. */
    public static final String GRADED = "graded";

    private AttemptStatus() {
    }
}
