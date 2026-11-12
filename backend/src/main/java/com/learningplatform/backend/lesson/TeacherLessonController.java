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
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.media.MediaAccessService;
import com.learningplatform.backend.security.User;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Teacher lesson API (CLAUDE.md §6). Every route first verifies the teacher is assigned to the course. */
@RestController
@RequestMapping("/api/v1/teacher")
@RequiredArgsConstructor
public class TeacherLessonController {

    private final LessonService lessonService;
    private final LessonWorkflowService lessonWorkflowService;
    private final LessonAccess lessonAccess;
    private final MediaAccessService mediaAccessService;

    @GetMapping("/courses/{courseId}/lessons")
    public List<LessonDto> listLessons(@AuthenticationPrincipal User teacher, @PathVariable UUID courseId) {
        lessonAccess.requireTeacherOfCourse(teacher, courseId);
        return lessonService.listLessons(courseId);
    }

    @PostMapping("/courses/{courseId}/lessons")
    public ResponseEntity<LessonDto> createLesson(@AuthenticationPrincipal User teacher, @PathVariable UUID courseId,
            @Valid @RequestBody CreateLessonRequest request) {
        lessonAccess.requireTeacherOfCourse(teacher, courseId);
        return ResponseEntity.status(HttpStatus.CREATED).body(lessonService.createLesson(courseId, request));
    }

    @GetMapping("/lessons/{lessonId}")
    public LessonDto getLesson(@AuthenticationPrincipal User teacher, @PathVariable UUID lessonId) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        return lessonService.getLesson(lessonId);
    }

    @PatchMapping("/lessons/{lessonId}")
    public LessonDto updateLesson(@AuthenticationPrincipal User teacher, @PathVariable UUID lessonId,
            @Valid @RequestBody UpdateLessonRequest request) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        return lessonService.updateLesson(lessonId, request);
    }

    @DeleteMapping("/lessons/{lessonId}")
    public ResponseEntity<Void> deleteLesson(@AuthenticationPrincipal User teacher, @PathVariable UUID lessonId) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        lessonService.deleteLesson(lessonId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/lessons/{lessonId}/cancel")
    public LessonDto cancelLesson(@AuthenticationPrincipal User teacher, @PathVariable UUID lessonId,
            @Valid @RequestBody CancelLessonRequest request) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        return lessonWorkflowService.cancelLesson(teacher, lessonId, request);
    }

    @PostMapping("/lessons/{lessonId}/makeup")
    public ResponseEntity<LessonDto> scheduleMakeup(@AuthenticationPrincipal User teacher,
            @PathVariable UUID lessonId, @Valid @RequestBody MakeupLessonRequest request) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lessonWorkflowService.scheduleMakeup(teacher, lessonId, request));
    }

    @GetMapping("/lessons/{lessonId}/content")
    public List<LessonContentDto> listContents(@AuthenticationPrincipal User teacher, @PathVariable UUID lessonId) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        return lessonService.listContents(lessonId);
    }

    @PostMapping("/lessons/{lessonId}/content")
    public ResponseEntity<LessonContentDto> addContent(@AuthenticationPrincipal User teacher,
            @PathVariable UUID lessonId, @Valid @RequestBody CreateLessonContentRequest request) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        if (request.mediaAssetId() != null) {
            mediaAccessService.requireCanAttach(teacher, request.mediaAssetId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(lessonService.addContent(lessonId, request));
    }

    @PatchMapping("/lessons/{lessonId}/content/{contentId}")
    public LessonContentDto updateContent(@AuthenticationPrincipal User teacher, @PathVariable UUID lessonId,
            @PathVariable UUID contentId, @Valid @RequestBody UpdateLessonContentRequest request) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        return lessonService.updateContent(lessonId, contentId, request);
    }

    @DeleteMapping("/lessons/{lessonId}/content/{contentId}")
    public ResponseEntity<Void> deleteContent(@AuthenticationPrincipal User teacher, @PathVariable UUID lessonId,
            @PathVariable UUID contentId) {
        lessonAccess.requireTeacherOfLesson(teacher, lessonId);
        lessonService.deleteContent(lessonId, contentId);
        return ResponseEntity.noContent().build();
    }
}
