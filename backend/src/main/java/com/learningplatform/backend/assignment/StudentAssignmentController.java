package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.learningplatform.backend.security.User;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Student assignment API (CLAUDE.md section 6). Ownership, enrollment, and lesson locks are checked in the service. */
@RestController
@RequestMapping("/api/v1/student")
@RequiredArgsConstructor
public class StudentAssignmentController {

    private final StudentAssignmentService studentAssignmentService;

    @GetMapping("/lessons/{lessonId}/assignments")
    public List<StudentAssignmentDto> listAssignments(@AuthenticationPrincipal User student,
            @PathVariable UUID lessonId) {
        return studentAssignmentService.listAssignments(student, lessonId);
    }

    @GetMapping("/assignments/{assignmentId}")
    public StudentAssignmentDto getAssignment(@AuthenticationPrincipal User student,
            @PathVariable UUID assignmentId) {
        return studentAssignmentService.getAssignment(student, assignmentId);
    }

    @GetMapping("/assignments/{assignmentId}/attempts")
    public List<AttemptDto> listAttempts(@AuthenticationPrincipal User student, @PathVariable UUID assignmentId) {
        return studentAssignmentService.listAttempts(student, assignmentId);
    }

    /** 201 for a new attempt, 200 when the student's open attempt is returned. */
    @PostMapping("/assignments/{assignmentId}/attempts")
    public ResponseEntity<AttemptDto> startAttempt(@AuthenticationPrincipal User student,
            @PathVariable UUID assignmentId) {
        StudentAssignmentService.StartResult result = studentAssignmentService.startAttempt(student, assignmentId);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.attempt());
    }

    @GetMapping("/attempts/{attemptId}")
    public AttemptDto getAttempt(@AuthenticationPrincipal User student, @PathVariable UUID attemptId) {
        return studentAssignmentService.getAttempt(student, attemptId);
    }

    @PutMapping("/attempts/{attemptId}/answers")
    public AttemptDto saveAnswers(@AuthenticationPrincipal User student, @PathVariable UUID attemptId,
            @Valid @RequestBody SaveAnswersRequest request) {
        return studentAssignmentService.saveAnswers(student, attemptId, request);
    }

    /** Answers a file or audio question; the file is validated by the private media rules and rate-limited. */
    @PostMapping(value = "/attempts/{attemptId}/questions/{questionId}/file",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AttemptDto uploadFile(@AuthenticationPrincipal User student, @PathVariable UUID attemptId,
            @PathVariable UUID questionId, @RequestParam("file") MultipartFile file) {
        return studentAssignmentService.uploadFile(student, attemptId, questionId, file);
    }

    @DeleteMapping("/attempts/{attemptId}/questions/{questionId}/file")
    public AttemptDto removeFile(@AuthenticationPrincipal User student, @PathVariable UUID attemptId,
            @PathVariable UUID questionId) {
        return studentAssignmentService.removeFile(student, attemptId, questionId);
    }

    @PostMapping("/attempts/{attemptId}/submit")
    public AttemptDto submit(@AuthenticationPrincipal User student, @PathVariable UUID attemptId) {
        return studentAssignmentService.submit(student, attemptId);
    }
}
