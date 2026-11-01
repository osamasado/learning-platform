package com.learningplatform.backend.contact;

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
 * TODO(Phase 7/8): forward submissions to staff via email/notification
 * instead of only logging, and rate-limit this endpoint.
 */
@RestController
@RequestMapping("/api/v1/public/contact")
public class ContactController {

    private static final Logger log = LoggerFactory.getLogger(ContactController.class);

    @PostMapping
    public ResponseEntity<Void> submitContact(@Valid @RequestBody ContactRequest request) {
        log.info("Contact message received from {}", request.email());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
