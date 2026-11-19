package com.learningplatform.backend.course;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

import com.learningplatform.backend.common.ContentLocale;

import lombok.RequiredArgsConstructor;

/** Public course catalog; titles and descriptions are served in the requested locale, falling back to English. */
@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository courseRepository;

    public List<CourseSummaryDto> listPublishedCourses(String locale) {
        return courseRepository.findByStatusWithTranslations(CourseStatus.PUBLISHED).stream()
                .map(course -> toSummaryDto(course, locale))
                .toList();
    }

    public CourseDetailDto getBySlug(String slug, String locale) {
        Course course = courseRepository.findBySlugAndStatusWithTranslations(slug, CourseStatus.PUBLISHED)
                .orElseThrow(() -> new NoSuchElementException("No course found with slug '" + slug + "'"));
        return toDetailDto(course, locale);
    }

    private CourseTranslation translationOf(Course course, String locale) {
        return ContentLocale.pick(course.getTranslations(), CourseTranslation::getLocale, locale)
                .orElseThrow(() -> new IllegalStateException(
                        "Course '" + course.getSlug() + "' has no translations"));
    }

    private CourseSummaryDto toSummaryDto(Course course, String locale) {
        CourseTranslation translation = translationOf(course, locale);
        return new CourseSummaryDto(course.getSlug(), translation.getTitle(), translation.getDescription(),
                course.getLevel(), course.getLanguage(), course.getDurationWeeks());
    }

    private CourseDetailDto toDetailDto(Course course, String locale) {
        CourseTranslation translation = translationOf(course, locale);
        return new CourseDetailDto(course.getSlug(), translation.getTitle(), translation.getDescription(),
                course.getLevel(), course.getLanguage(), course.getDurationWeeks(), course.getSyllabusHighlights());
    }
}
