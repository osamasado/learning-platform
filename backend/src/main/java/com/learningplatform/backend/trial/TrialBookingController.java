package com.learningplatform.backend.trial;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * TODO(Phase 7, issue #9): rate-limit this endpoint per CLAUDE.md §7.
 */
@RestController
@RequestMapping("/api/v1/public/trial-bookings")
@RequiredArgsConstructor
public class TrialBookingController {

    private final TrialBookingService trialBookingService;

    @PostMapping
    public ResponseEntity<Void> bookTrial(@Valid @RequestBody TrialBookingRequest request) {
        trialBookingService.bookTrial(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
