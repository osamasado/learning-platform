package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Admin assignment API: same operations as the teacher API but without course-assignment checks. */
@RestController
@RequestMapping("/api/v1/admin/assignments")
@RequiredArgsConstructor
public class AdminAssignmentAuthoringController {

    private final AssignmentService assignmentService;

    @GetMapping
    public List<AssignmentDto> listAssignments(@RequestParam UUID lessonId) {
        return assignmentService.listAssignments(lessonId);
    }

    @PostMapping
    public ResponseEntity<AssignmentDto> createAssignment(@RequestParam UUID lessonId,
            @Valid @RequestBody CreateAssignmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.createAssignment(lessonId, request));
    }

    @GetMapping("/{assignmentId}")
    public AssignmentDto getAssignment(@PathVariable UUID assignmentId) {
        return assignmentService.getAssignment(assignmentId);
    }

    @PatchMapping("/{assignmentId}")
    public AssignmentDto updateAssignment(@PathVariable UUID assignmentId,
            @Valid @RequestBody UpdateAssignmentRequest request) {
        return assignmentService.updateAssignment(assignmentId, request);
    }

    @DeleteMapping("/{assignmentId}")
    public ResponseEntity<Void> deleteAssignment(@PathVariable UUID assignmentId) {
        assignmentService.deleteAssignment(assignmentId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{assignmentId}/questions")
    public ResponseEntity<QuestionDto> addQuestion(@PathVariable UUID assignmentId,
            @Valid @RequestBody CreateQuestionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.addQuestion(assignmentId, request));
    }

    @PatchMapping("/{assignmentId}/questions/{questionId}")
    public QuestionDto updateQuestion(@PathVariable UUID assignmentId, @PathVariable UUID questionId,
            @Valid @RequestBody UpdateQuestionRequest request) {
        return assignmentService.updateQuestion(assignmentId, questionId, request);
    }

    @DeleteMapping("/{assignmentId}/questions/{questionId}")
    public ResponseEntity<Void> deleteQuestion(@PathVariable UUID assignmentId, @PathVariable UUID questionId) {
        assignmentService.deleteQuestion(assignmentId, questionId);
        return ResponseEntity.noContent().build();
    }
}
