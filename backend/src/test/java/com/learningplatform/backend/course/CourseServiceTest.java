package com.learningplatform.backend.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;

/**
 * Exercises CourseService against the real seeded Postgres data, covering
 * the summary/detail DTO mapping that CourseControllerTest only mocks
 * around.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class CourseServiceTest {

    @Autowired
    private CourseService courseService;

    @Test
    void listPublishedCoursesReturnsSeededCatalog() {
        List<CourseSummaryDto> courses = courseService.listPublishedCourses("en");

        assertEquals(3, courses.size());
        assertTrue(courses.stream().anyMatch(c -> c.slug().equals("arabic-for-beginners")
                && c.title().equals("Arabic for Beginners")));
    }

    @Test
    void getBySlugReturnsDetailWithSyllabusHighlights() {
        CourseDetailDto course = courseService.getBySlug("german-a1", "en");

        assertEquals("German A1 Foundations", course.title());
        assertTrue(course.syllabusHighlights().contains("Core A1 vocabulary"));
    }

    @Test
    void getBySlugWithUnknownSlugThrows() {
        assertThrows(NoSuchElementException.class, () -> courseService.getBySlug("does-not-exist", "en"));
    }

    @Test
    void listPublishedCoursesServesArabicAndGermanTitles() {
        assertTrue(courseService.listPublishedCourses("ar").stream()
                .anyMatch(c -> c.slug().equals("german-a1") && c.title().equals("أساسيات الألمانية A1")));
        assertTrue(courseService.listPublishedCourses("de").stream()
                .anyMatch(c -> c.slug().equals("german-a1") && c.title().equals("Deutsch A1 Grundlagen")));
    }

    @Test
    void unsupportedOrMissingLocaleFallsBackToEnglish() {
        assertEquals("German A1 Foundations", courseService.getBySlug("german-a1", "fr").title());
        assertEquals("German A1 Foundations", courseService.getBySlug("german-a1", null).title());
    }
}
