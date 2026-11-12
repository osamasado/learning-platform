package com.learningplatform.backend.lesson;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.media.MediaAccessService;
import com.learningplatform.backend.security.User;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Admin lesson API: same operations as the teacher API but without course-assignment checks. */
@RestController
@RequestMapping("/api/v1/admin/lessons")
@RequiredArgsConstructor
public class AdminLessonController {

    private final LessonService lessonService;
    private final LessonWorkflowService lessonWorkflowService;
    private final MediaAccessService mediaAccessService;

    @GetMapping
    public List<LessonDto> listLessons(@RequestParam UUID courseId) {
        return lessonService.listLessons(courseId);
    }

    @PostMapping
    public ResponseEntity<LessonDto> createLesson(@RequestParam UUID courseId,
            @Valid @RequestBody CreateLessonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(lessonService.createLesson(courseId, request));
    }

    @GetMapping("/{lessonId}")
    public LessonDto getLesson(@PathVariable UUID lessonId) {
        return lessonService.getLesson(lessonId);
    }

    @PatchMapping("/{lessonId}")
    public LessonDto updateLesson(@PathVariable UUID lessonId, @Valid @RequestBody UpdateLessonRequest request) {
        return lessonService.updateLesson(lessonId, request);
    }

    @DeleteMapping("/{lessonId}")
    public ResponseEntity<Void> deleteLesson(@PathVariable UUID lessonId) {
        lessonService.deleteLesson(lessonId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{lessonId}/cancel")
    public LessonDto cancelLesson(@AuthenticationPrincipal User admin, @PathVariable UUID lessonId,
            @Valid @RequestBody CancelLessonRequest request) {
        return lessonWorkflowService.cancelLesson(admin, lessonId, request);
    }

    @PostMapping("/{lessonId}/makeup")
    public ResponseEntity<LessonDto> scheduleMakeup(@AuthenticationPrincipal User admin,
            @PathVariable UUID lessonId, @Valid @RequestBody MakeupLessonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lessonWorkflowService.scheduleMakeup(admin, lessonId, request));
    }

    @GetMapping("/{lessonId}/content")
    public List<LessonContentDto> listContents(@PathVariable UUID lessonId) {
        return lessonService.listContents(lessonId);
    }

    @PostMapping("/{lessonId}/content")
    public ResponseEntity<LessonContentDto> addContent(@AuthenticationPrincipal User admin,
            @PathVariable UUID lessonId, @Valid @RequestBody CreateLessonContentRequest request) {
        if (request.mediaAssetId() != null) {
            mediaAccessService.requireCanAttach(admin, request.mediaAssetId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(lessonService.addContent(lessonId, request));
    }

    @PatchMapping("/{lessonId}/content/{contentId}")
    public LessonContentDto updateContent(@PathVariable UUID lessonId, @PathVariable UUID contentId,
            @Valid @RequestBody UpdateLessonContentRequest request) {
        return lessonService.updateContent(lessonId, contentId, request);
    }

    @DeleteMapping("/{lessonId}/content/{contentId}")
    public ResponseEntity<Void> deleteContent(@PathVariable UUID lessonId, @PathVariable UUID contentId) {
        lessonService.deleteContent(lessonId, contentId);
        return ResponseEntity.noContent().build();
    }
}
