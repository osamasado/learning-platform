package com.learningplatform.backend.admin;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/enrollments")
@RequiredArgsConstructor
public class AdminEnrollmentController {

    private final AdminEnrollmentService adminEnrollmentService;

    @GetMapping
    public List<AdminEnrollmentDto> listEnrollments(@RequestParam(required = false) UUID courseId,
            @RequestParam(required = false) UUID studentId) {
        return adminEnrollmentService.listEnrollments(courseId, studentId);
    }

    @GetMapping("/{id}")
    public AdminEnrollmentDto getEnrollment(@PathVariable UUID id) {
        return adminEnrollmentService.getEnrollment(id);
    }

    @PostMapping
    public ResponseEntity<AdminEnrollmentDto> createEnrollment(@Valid @RequestBody CreateEnrollmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminEnrollmentService.createEnrollment(request));
    }

    @PostMapping("/{id}/activate")
    public AdminEnrollmentDto activateEnrollment(@PathVariable UUID id) {
        return adminEnrollmentService.activateEnrollment(id);
    }

    @PostMapping("/{id}/cancel")
    public AdminEnrollmentDto cancelEnrollment(@PathVariable UUID id) {
        return adminEnrollmentService.cancelEnrollment(id);
    }
}
