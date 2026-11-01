package com.learningplatform.backend.course;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

/**
 * TODO(Phase 1/3): replace this in-memory catalog with a PostgreSQL-backed
 * repository once the `courses` table and admin CRUD exist. This seed data
 * exists only to support the Phase 7 public-site demo.
 */
@Service
public class CourseService {

    private final Map<String, CourseDetailDto> coursesBySlug = new LinkedHashMap<>();

    public CourseService() {
        seed("arabic-for-beginners", "Arabic for Beginners",
                "Start speaking Modern Standard Arabic from day one with a focus on real conversation.",
                "Beginner", "ar", 8,
                List.of("Arabic alphabet and pronunciation", "Everyday conversation", "Basic grammar patterns"));
        seed("business-english", "Business English",
                "Sharpen the English you need for meetings, emails, and presentations at work.",
                "Intermediate", "en", 10,
                List.of("Professional email writing", "Meeting and negotiation language", "Presentation skills"));
        seed("german-a1", "German A1 Foundations",
                "A structured path to the A1 level, aligned with the Goethe-Institut exam.",
                "Beginner", "de", 12,
                List.of("Core A1 vocabulary", "Sentence structure basics", "Exam-style practice"));
    }

    private void seed(String slug, String title, String description, String level, String language,
            int durationWeeks, List<String> syllabusHighlights) {
        coursesBySlug.put(slug,
                new CourseDetailDto(slug, title, description, level, language, durationWeeks, syllabusHighlights));
    }

    public List<CourseSummaryDto> listPublishedCourses() {
        return coursesBySlug.values().stream()
                .map(c -> new CourseSummaryDto(c.slug(), c.title(), c.description(), c.level(), c.language(),
                        c.durationWeeks()))
                .toList();
    }

    public CourseDetailDto getBySlug(String slug) {
        CourseDetailDto course = coursesBySlug.get(slug);
        if (course == null) {
            throw new NoSuchElementException("No course found with slug '" + slug + "'");
        }
        return course;
    }
}
