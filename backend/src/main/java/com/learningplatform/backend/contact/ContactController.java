package com.learningplatform.backend.contact;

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
@RequestMapping("/api/v1/public/contact")
@RequiredArgsConstructor
public class ContactController {

    private final ContactService contactService;

    @PostMapping
    public ResponseEntity<Void> submitContact(@Valid @RequestBody ContactRequest request) {
        contactService.submitContact(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
