package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.lesson.LessonAccess;
import com.learningplatform.backend.security.User;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Teacher assignment authoring API (CLAUDE.md section 6). Every route verifies assignment to the course. */
@RestController
@RequestMapping("/api/v1/teacher")
@RequiredArgsConstructor
public class TeacherAssignmentAuthoringController {

    private final AssignmentService assignmentService;
    private final LessonAccess lessonAccess;
    private final AssignmentAccess assignmentAccess;

    @GetMapping("/lessons/{lessonId}/assignments")
    public List<AssignmentDto> listAssignments(@AuthenticationPrincipal User teacher, @PathVariable UUID lessonId) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        return assignmentService.listAssignments(lessonId);
    }

    @PostMapping("/lessons/{lessonId}/assignments")
    public ResponseEntity<AssignmentDto> createAssignment(@AuthenticationPrincipal User teacher,
            @PathVariable UUID lessonId, @Valid @RequestBody CreateAssignmentRequest request) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.createAssignment(lessonId, request));
    }

    @GetMapping("/assignments/{assignmentId}")
    public AssignmentDto getAssignment(@AuthenticationPrincipal User teacher, @PathVariable UUID assignmentId) {
        assignmentAccess.requireTeacherOfAssignment(teacher, assignmentId);
        return assignmentService.getAssignment(assignmentId);
    }

    @PatchMapping("/assignments/{assignmentId}")
    public AssignmentDto updateAssignment(@AuthenticationPrincipal User teacher, @PathVariable UUID assignmentId,
            @Valid @RequestBody UpdateAssignmentRequest request) {
        assignmentAccess.requireTeacherOfAssignment(teacher, assignmentId);
        return assignmentService.updateAssignment(assignmentId, request);
    }

    @DeleteMapping("/assignments/{assignmentId}")
    public ResponseEntity<Void> deleteAssignment(@AuthenticationPrincipal User teacher,
            @PathVariable UUID assignmentId) {
        assignmentAccess.requireTeacherOfAssignment(teacher, assignmentId);
        assignmentService.deleteAssignment(assignmentId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/assignments/{assignmentId}/questions")
    public ResponseEntity<QuestionDto> addQuestion(@AuthenticationPrincipal User teacher,
            @PathVariable UUID assignmentId, @Valid @RequestBody CreateQuestionRequest request) {
        assignmentAccess.requireTeacherOfAssignment(teacher, assignmentId);
        return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.addQuestion(assignmentId, request));
    }

    @PatchMapping("/assignments/{assignmentId}/questions/{questionId}")
    public QuestionDto updateQuestion(@AuthenticationPrincipal User teacher, @PathVariable UUID assignmentId,
            @PathVariable UUID questionId, @Valid @RequestBody UpdateQuestionRequest request) {
        assignmentAccess.requireTeacherOfAssignment(teacher, assignmentId);
        return assignmentService.updateQuestion(assignmentId, questionId, request);
    }

    @DeleteMapping("/assignments/{assignmentId}/questions/{questionId}")
    public ResponseEntity<Void> deleteQuestion(@AuthenticationPrincipal User teacher,
            @PathVariable UUID assignmentId, @PathVariable UUID questionId) {
        assignmentAccess.requireTeacherOfAssignment(teacher, assignmentId);
        assignmentService.deleteQuestion(assignmentId, questionId);
        return ResponseEntity.noContent().build();
    }
}
