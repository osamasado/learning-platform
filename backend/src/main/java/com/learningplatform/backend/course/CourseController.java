package com.learningplatform.backend.course;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/public/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    @GetMapping
    public List<CourseSummaryDto> listCourses(@RequestParam(required = false) String locale) {
        return courseService.listPublishedCourses(locale);
    }

    @GetMapping("/{slug}")
    public CourseDetailDto getCourse(@PathVariable String slug, @RequestParam(required = false) String locale) {
        return courseService.getBySlug(slug, locale);
    }
}
