package com.learningplatform.backend.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import com.learningplatform.backend.TestcontainersConfiguration;

/**
 * Exercises the real Flyway migrations and JPA mappings against a throwaway
 * Postgres container, proving the seed data in V3__seed_initial_content.sql
 * is actually reachable the way CourseService expects.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class CourseRepositoryTest {

    @Autowired
    private CourseRepository courseRepository;

    @Test
    void findByStatusWithTranslationsReturnsSeededPublishedCourses() {
        List<Course> courses = courseRepository.findByStatusWithTranslations(CourseStatus.PUBLISHED);

        assertEquals(3, courses.size());
        assertEquals("arabic-for-beginners", courses.get(0).getSlug());
        assertEquals(3, courses.get(0).getTranslations().size());
        assertEquals("Arabic for Beginners", courses.get(0).getTranslations().stream()
                .filter(t -> t.getLocale().equals("en")).findFirst().orElseThrow().getTitle());
    }

    @Test
    void findBySlugAndStatusWithTranslationsReturnsCourse() {
        Optional<Course> course = courseRepository.findBySlugAndStatusWithTranslations(
                "german-a1", CourseStatus.PUBLISHED);

        assertTrue(course.isPresent());
        assertTrue(course.get().getSyllabusHighlights().contains("Core A1 vocabulary"));
    }

    @Test
    void findBySlugAndStatusWithTranslationsReturnsEmptyForUnknownSlug() {
        Optional<Course> course = courseRepository.findBySlugAndStatusWithTranslations(
                "does-not-exist", CourseStatus.PUBLISHED);

        assertFalse(course.isPresent());
    }
}
