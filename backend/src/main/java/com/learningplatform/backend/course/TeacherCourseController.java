package com.learningplatform.backend.course;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/** {@code GET /teacher/courses}: only courses the teacher is assigned to are ever returned. */
@RestController
@RequestMapping("/api/v1/teacher/courses")
@RequiredArgsConstructor
public class TeacherCourseController {

    private static final String FALLBACK_LOCALE = "en";

    private final CourseTeacherRepository courseTeacherRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public List<TeacherCourseDto> listAssignedCourses(@AuthenticationPrincipal User teacher) {
        return courseTeacherRepository.findCoursesByTeacherId(teacher.getId()).stream()
                .map(course -> new TeacherCourseDto(course.getId(), course.getSlug(),
                        resolveTitle(course, teacher.getLocale()), course.getStatus(), course.getLevel(),
                        course.getLanguage(), course.getDurationWeeks()))
                .toList();
    }

    private String resolveTitle(Course course, String locale) {
        List<CourseTranslation> translations = course.getTranslations();
        return translations.stream().filter(t -> t.getLocale().equals(locale)).findFirst()
                .or(() -> translations.stream().filter(t -> t.getLocale().equals(FALLBACK_LOCALE)).findFirst())
                .or(() -> translations.stream().findFirst())
                .map(CourseTranslation::getTitle)
                .orElse(course.getSlug());
    }
}
