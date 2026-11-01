package com.learningplatform.backend.trial;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * TODO(Phase 4/7): persist bookings to the `trial_bookings` table, rate-limit
 * this endpoint, and notify staff. For the public-site demo this only
 * validates the request and logs it.
 */
@RestController
@RequestMapping("/api/v1/public/trial-bookings")
public class TrialBookingController {

    private static final Logger log = LoggerFactory.getLogger(TrialBookingController.class);

    @PostMapping
    public ResponseEntity<Void> bookTrial(@Valid @RequestBody TrialBookingRequest request) {
        log.info("Trial booking request received for course '{}' from {}", request.interestedCourseSlug(),
                request.email());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
