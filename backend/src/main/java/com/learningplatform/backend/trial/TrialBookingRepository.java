package com.learningplatform.backend.trial;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TrialBookingRepository extends JpaRepository<TrialBooking, UUID> {
}
