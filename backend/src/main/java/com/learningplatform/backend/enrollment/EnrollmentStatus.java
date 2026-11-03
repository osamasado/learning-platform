package com.learningplatform.backend.enrollment;

public final class EnrollmentStatus {

    /**
     * Created but not yet paid for. Real activation is tied to a verified payment webhook in
     * Phase 6, which doesn't exist yet - until then, {@code PENDING_PAYMENT} is the explicit
     * placeholder rather than modeling a fake payment flow, per CLAUDE.md §9/§10.
     */
    public static final String PENDING_PAYMENT = "pending_payment";
    public static final String ACTIVE = "active";
    public static final String CANCELLED = "cancelled";

    private EnrollmentStatus() {
    }
}
