package com.learningplatform.backend.course;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

/**
 * TODO(Phase 7 i18n, issue #8): this service only ever reads the "en"
 * translation. Once locale support lands, accept the requested locale
 * instead of hardcoding {@link #DEFAULT_LOCALE}.
 */
@Service
@RequiredArgsConstructor
public class CourseService {

    private static final String DEFAULT_LOCALE = "en";

    private final CourseRepository courseRepository;

    public List<CourseSummaryDto> listPublishedCourses() {
        return courseRepository.findByStatusWithTranslations(CourseStatus.PUBLISHED).stream()
                .map(this::toSummaryDto)
                .toList();
    }

    public CourseDetailDto getBySlug(String slug) {
        Course course = courseRepository.findBySlugAndStatusWithTranslations(slug, CourseStatus.PUBLISHED)
                .orElseThrow(() -> new NoSuchElementException("No course found with slug '" + slug + "'"));
        return toDetailDto(course);
    }

    private CourseTranslation translationOf(Course course) {
        return course.getTranslations().stream()
                .filter(t -> t.getLocale().equals(DEFAULT_LOCALE))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Course '" + course.getSlug() + "' has no '" + DEFAULT_LOCALE + "' translation"));
    }

    private CourseSummaryDto toSummaryDto(Course course) {
        CourseTranslation translation = translationOf(course);
        return new CourseSummaryDto(course.getSlug(), translation.getTitle(), translation.getDescription(),
                course.getLevel(), course.getLanguage(), course.getDurationWeeks());
    }

    private CourseDetailDto toDetailDto(Course course) {
        CourseTranslation translation = translationOf(course);
        return new CourseDetailDto(course.getSlug(), translation.getTitle(), translation.getDescription(),
                course.getLevel(), course.getLanguage(), course.getDurationWeeks(), course.getSyllabusHighlights());
    }
}
