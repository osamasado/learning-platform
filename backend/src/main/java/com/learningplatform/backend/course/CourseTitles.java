package com.learningplatform.backend.course;

import java.util.List;

/** Picks the course title for a locale: exact match, then English, then any translation, then the slug. */
public final class CourseTitles {

    private static final String FALLBACK_LOCALE = "en";

    private CourseTitles() {
    }

    public static String resolve(Course course, String locale) {
        List<CourseTranslation> translations = course.getTranslations();
        if (translations == null) {
            return course.getSlug();
        }
        return translations.stream().filter(t -> t.getLocale().equals(locale)).findFirst()
                .or(() -> translations.stream().filter(t -> t.getLocale().equals(FALLBACK_LOCALE)).findFirst())
                .or(() -> translations.stream().findFirst())
                .map(CourseTranslation::getTitle)
                .orElse(course.getSlug());
    }
}
