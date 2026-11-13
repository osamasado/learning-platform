package com.learningplatform.backend.progress;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.enrollment.Enrollment;

import lombok.RequiredArgsConstructor;

/**
 * Per-student lesson progress. Callers (the student lesson service) have already verified the
 * enrollment and that the lesson is visible and unlocked; this service only records state.
 */
@Service
@RequiredArgsConstructor
public class LessonProgressService {

    private final LessonProgressRepository progressRepository;

    /** Marks the lesson as opened; keeps the original opening time and any completion. */
    @Transactional
    public void recordOpened(Enrollment enrollment, UUID lessonId) {
        progressRepository.insertIfAbsent(enrollment.getId(), lessonId, Instant.now());
    }

    /** Marks the lesson completed. Completing again changes nothing (the first completion time is kept). */
    @Transactional
    public LessonProgressDto complete(Enrollment enrollment, UUID lessonId) {
        Instant now = Instant.now();
        progressRepository.insertIfAbsent(enrollment.getId(), lessonId, now);
        LessonProgress progress = progressRepository.findByEnrollmentIdAndLessonId(enrollment.getId(), lessonId)
                .orElseThrow(() -> new IllegalStateException("Lesson progress row missing after insert"));
        if (!LessonProgressStatus.COMPLETED.equals(progress.getStatus())) {
            progress.setStatus(LessonProgressStatus.COMPLETED);
            progress.setCompletedAt(now);
            progress.setUpdatedAt(now);
            progressRepository.save(progress);
        }
        return toDto(progress);
    }

    /** Lesson id to status for every lesson the enrollment has opened; lessons without a row are absent. */
    @Transactional(readOnly = true)
    public Map<UUID, LessonProgressDto> progressByLesson(UUID enrollmentId) {
        Map<UUID, LessonProgressDto> result = new HashMap<>();
        for (LessonProgress progress : progressRepository.findByEnrollmentId(enrollmentId)) {
            result.put(progress.getLesson().getId(), toDto(progress));
        }
        return result;
    }

    private LessonProgressDto toDto(LessonProgress progress) {
        return new LessonProgressDto(progress.getLesson().getId(), progress.getStatus(), progress.getOpenedAt(),
                progress.getCompletedAt());
    }
}
