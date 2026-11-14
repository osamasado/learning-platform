package com.learningplatform.backend.assignment;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.security.User;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Teacher grading API (CLAUDE.md section 6). Every route verifies assignment to the course first. */
@RestController
@RequestMapping("/api/v1/teacher")
@RequiredArgsConstructor
public class TeacherGradingController {

    private final GradingService gradingService;
    private final AssignmentAccess assignmentAccess;

    /** Submitted and graded attempts; {@code status=submitted} is the pending-grading list. */
    @GetMapping("/assignments/{assignmentId}/submissions")
    public List<SubmissionDto> submissions(@AuthenticationPrincipal User teacher, @PathVariable UUID assignmentId,
            @RequestParam(required = false) String status) {
        assignmentAccess.requireTeacherOfAssignment(teacher, assignmentId);
        return gradingService.listSubmissions(assignmentId, status);
    }

    @GetMapping("/attempts/{attemptId}")
    public TeacherAttemptDto attempt(@AuthenticationPrincipal User teacher, @PathVariable UUID attemptId) {
        assignmentAccess.requireTeacherOfAttempt(teacher, attemptId);
        return gradingService.getAttempt(attemptId);
    }

    @PutMapping("/attempts/{attemptId}/grade")
    public TeacherAttemptDto grade(@AuthenticationPrincipal User teacher, @PathVariable UUID attemptId,
            @Valid @RequestBody GradeAttemptRequest request) {
        assignmentAccess.requireTeacherOfAttempt(teacher, attemptId);
        return gradingService.grade(teacher, attemptId, request);
    }
}
