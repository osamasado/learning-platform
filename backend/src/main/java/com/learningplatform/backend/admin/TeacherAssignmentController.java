package com.learningplatform.backend.admin;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/courses/{courseId}/teachers")
@RequiredArgsConstructor
public class TeacherAssignmentController {

    private final TeacherAssignmentService teacherAssignmentService;

    @GetMapping
    public List<AssignedTeacherDto> listTeachers(@PathVariable UUID courseId) {
        return teacherAssignmentService.listTeachers(courseId);
    }

    @PostMapping
    public ResponseEntity<AssignedTeacherDto> assignTeacher(@PathVariable UUID courseId,
            @Valid @RequestBody AssignTeacherRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(teacherAssignmentService.assignTeacher(courseId, request.teacherId()));
    }

    @DeleteMapping("/{teacherId}")
    public ResponseEntity<Void> unassignTeacher(@PathVariable UUID courseId, @PathVariable UUID teacherId) {
        teacherAssignmentService.unassignTeacher(courseId, teacherId);
        return ResponseEntity.noContent().build();
    }
}
