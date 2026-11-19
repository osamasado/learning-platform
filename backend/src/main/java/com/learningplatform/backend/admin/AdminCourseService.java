package com.learningplatform.backend.admin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseStatus;
import com.learningplatform.backend.course.CourseTranslation;

import lombok.RequiredArgsConstructor;

/**
 * Admin-facing CRUD over {@code Course}/{@code CourseTranslation}, which
 * #8's public catalog slice already modeled but only ever exposed
 * read-only, published-only access to.
 */
@Service
@RequiredArgsConstructor
public class AdminCourseService {

    private final CourseRepository courseRepository;

    public List<AdminCourseDto> listCourses() {
        return courseRepository.findAllWithTranslations().stream().map(this::toDto).toList();
    }

    public AdminCourseDto getCourse(UUID id) {
        return toDto(findOrThrow(id));
    }

    @Transactional
    public AdminCourseDto createCourse(CreateCourseRequest request) {
        if (courseRepository.existsBySlug(request.slug())) {
            throw new InvalidRequestException("A course with this slug already exists.");
        }

        Course course = new Course();
        applyFields(course, request.slug(), request.status(), request.level(), request.language(),
                request.durationWeeks(), request.syllabusHighlights());
        Instant now = Instant.now();
        course.setCreatedAt(now);
        course.setUpdatedAt(now);
        course.setTranslations(toTranslations(course, request.translations()));

        return toDto(courseRepository.save(course));
    }

    @Transactional
    public AdminCourseDto updateCourse(UUID id, UpdateCourseRequest request) {
        Course course = findOrThrow(id);
        if (!course.getSlug().equals(request.slug()) && courseRepository.existsBySlugAndIdNot(request.slug(), id)) {
            throw new InvalidRequestException("A course with this slug already exists.");
        }

        applyFields(course, request.slug(), request.status(), request.level(), request.language(),
                request.durationWeeks(), request.syllabusHighlights());
        course.setUpdatedAt(Instant.now());

        syncTranslations(course, request.translations());

        return toDto(courseRepository.save(course));
    }

    @Transactional
    public void deleteCourse(UUID id) {
        Course course = findOrThrow(id);
        if (!CourseStatus.DRAFT.equals(course.getStatus())) {
            throw new InvalidRequestException("Published courses cannot be deleted; set them back to draft first.");
        }
        courseRepository.delete(course);
    }

    private void applyFields(Course course, String slug, String status, String level, String language,
            int durationWeeks, List<String> syllabusHighlights) {
        course.setSlug(slug);
        course.setStatus(status);
        course.setLevel(level);
        course.setLanguage(language);
        course.setDurationWeeks(durationWeeks);
        course.setSyllabusHighlights(syllabusHighlights == null ? List.of() : syllabusHighlights);
    }

    /**
     * Updates matching locales in place, adds new ones and removes the rest. Clearing and
     * re-adding would make Hibernate insert before it deletes and trip the unique
     * (course_id, locale) constraint when a locale is kept.
     */
    private void syncTranslations(Course course, List<CourseTranslationRequest> requests) {
        List<String> requestedLocales = requests.stream().map(CourseTranslationRequest::locale).toList();
        course.getTranslations().removeIf(t -> !requestedLocales.contains(t.getLocale()));
        for (CourseTranslationRequest r : requests) {
            CourseTranslation existing = course.getTranslations().stream()
                    .filter(t -> t.getLocale().equals(r.locale())).findFirst().orElse(null);
            if (existing == null) {
                course.getTranslations().addAll(toTranslations(course, List.of(r)));
            } else {
                existing.setTitle(r.title());
                existing.setDescription(r.description());
            }
        }
    }

    private List<CourseTranslation> toTranslations(Course course, List<CourseTranslationRequest> requests) {
        // A mutable list: the caller may hand this to Hibernate's PersistentBag.clear()
        // on a later update, which fails against List.of()/toList()'s immutable result.
        return requests.stream().map(r -> {
            CourseTranslation translation = new CourseTranslation();
            translation.setCourse(course);
            translation.setLocale(r.locale());
            translation.setTitle(r.title());
            translation.setDescription(r.description());
            return translation;
        }).collect(Collectors.toCollection(ArrayList::new));
    }

    private Course findOrThrow(UUID id) {
        return courseRepository.findByIdWithTranslations(id)
                .orElseThrow(() -> new NoSuchElementException("No course found with id '" + id + "'"));
    }

    private AdminCourseDto toDto(Course course) {
        List<CourseTranslationDto> translations = course.getTranslations().stream()
                .map(t -> new CourseTranslationDto(t.getLocale(), t.getTitle(), t.getDescription()))
                .toList();
        return new AdminCourseDto(course.getId(), course.getSlug(), course.getStatus(), course.getLevel(),
                course.getLanguage(), course.getDurationWeeks(), course.getSyllabusHighlights(), translations,
                course.getCreatedAt(), course.getUpdatedAt());
    }
}
