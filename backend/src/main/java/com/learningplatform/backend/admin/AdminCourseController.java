package com.learningplatform.backend.admin;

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
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/courses")
@RequiredArgsConstructor
public class AdminCourseController {

    private final AdminCourseService adminCourseService;

    @GetMapping
    public List<AdminCourseDto> listCourses() {
        return adminCourseService.listCourses();
    }

    @GetMapping("/{id}")
    public AdminCourseDto getCourse(@PathVariable UUID id) {
        return adminCourseService.getCourse(id);
    }

    @PostMapping
    public ResponseEntity<AdminCourseDto> createCourse(@Valid @RequestBody CreateCourseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminCourseService.createCourse(request));
    }

    @PatchMapping("/{id}")
    public AdminCourseDto updateCourse(@PathVariable UUID id, @Valid @RequestBody UpdateCourseRequest request) {
        return adminCourseService.updateCourse(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCourse(@PathVariable UUID id) {
        adminCourseService.deleteCourse(id);
        return ResponseEntity.noContent().build();
    }
}
