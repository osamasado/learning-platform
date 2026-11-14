package com.learningplatform.backend.assignment;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/**
 * A student's result for an assignment, and whether it counts as passed. Shared by the assignment views,
 * lesson unlocking, and the progress dashboards, so there is one definition of "passed".
 *
 * <p>The result is the best fully graded attempt ({@code highest}) or the latest fully graded one
 * ({@code latest}). An attempt that still waits for a teacher does not count. The assignment is passed
 * when the result is at least {@code passPercentage} percent of the maximum score (the sum of the
 * question points).
 */
@Service
@RequiredArgsConstructor
public class AssignmentResultService {

    private final AssignmentAttemptRepository attemptRepository;
    private final QuestionRepository questionRepository;
    private final AssignmentRepository assignmentRepository;

    /** Null when the student has no fully graded attempt yet. */
    @Transactional(readOnly = true)
    public BigDecimal resultScore(Assignment assignment, UUID enrollmentId) {
        List<AssignmentAttempt> graded = attemptRepository
                .findByAssignmentAndEnrollment(assignment.getId(), enrollmentId).stream()
                .filter(a -> AttemptStatus.GRADED.equals(a.getStatus())).toList();
        if (graded.isEmpty()) {
            return null;
        }
        if ("latest".equals(assignment.getAttemptScoring())) {
            return graded.get(graded.size() - 1).getScore(); // ordered by attempt number
        }
        return graded.stream().map(AssignmentAttempt::getScore).max(BigDecimal::compareTo).orElse(null);
    }

    @Transactional(readOnly = true)
    public BigDecimal maxScore(UUID assignmentId) {
        return questionRepository.findByAssignmentId(assignmentId).stream().map(Question::getPoints)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional(readOnly = true)
    public boolean passed(Assignment assignment, UUID enrollmentId) {
        BigDecimal score = resultScore(assignment, enrollmentId);
        if (score == null) {
            return false;
        }
        // score / max >= pass / 100, without dividing
        return score.multiply(BigDecimal.valueOf(100))
                .compareTo(maxScore(assignment.getId()).multiply(BigDecimal.valueOf(assignment.getPassPercentage()))) >= 0;
    }

    /** Ids of the course's lessons that have a published required assignment the enrollment has not passed. */
    @Transactional(readOnly = true)
    public Set<UUID> lessonIdsWithUnpassedRequired(UUID courseId, UUID enrollmentId) {
        Set<UUID> lessonIds = new HashSet<>();
        for (Assignment assignment : assignmentRepository.findPublishedByCourseId(courseId)) {
            if (assignment.isRequiredToUnlock() && !passed(assignment, enrollmentId)) {
                lessonIds.add(assignment.getLesson().getId());
            }
        }
        return lessonIds;
    }
}
