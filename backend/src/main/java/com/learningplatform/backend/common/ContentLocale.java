package com.learningplatform.backend.common;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Locale handling for localized public content. Supported locales are English, Arabic and German;
 * anything else (or nothing) means English, and a missing translation falls back to English.
 */
public final class ContentLocale {

    public static final String DEFAULT = "en";
    private static final List<String> SUPPORTED = List.of("en", "ar", "de");

    private ContentLocale() {
    }

    /** Returns the requested locale if supported (case-insensitive, region suffix ignored), else English. */
    public static String normalize(String requested) {
        if (requested == null) {
            return DEFAULT;
        }
        String language = requested.trim().toLowerCase();
        int separator = language.indexOf('-');
        if (separator > 0) {
            language = language.substring(0, separator);
        }
        return SUPPORTED.contains(language) ? language : DEFAULT;
    }

    /** Picks the translation for the locale, then English, then any translation. */
    public static <T> Optional<T> pick(List<T> translations, Function<T, String> localeOf, String requested) {
        String locale = normalize(requested);
        return translations.stream().filter(t -> localeOf.apply(t).equals(locale)).findFirst()
                .or(() -> translations.stream().filter(t -> localeOf.apply(t).equals(DEFAULT)).findFirst())
                .or(() -> translations.stream().findFirst());
    }
}
