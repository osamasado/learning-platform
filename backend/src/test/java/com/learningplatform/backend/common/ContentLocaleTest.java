package com.learningplatform.backend.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class ContentLocaleTest {

    @Test
    void normalizeAcceptsSupportedLocalesCaseInsensitivelyAndIgnoresRegion() {
        assertEquals("ar", ContentLocale.normalize("ar"));
        assertEquals("de", ContentLocale.normalize("DE"));
        assertEquals("de", ContentLocale.normalize("de-AT"));
    }

    @Test
    void normalizeFallsBackToEnglishForMissingOrUnsupportedLocales() {
        assertEquals("en", ContentLocale.normalize(null));
        assertEquals("en", ContentLocale.normalize(""));
        assertEquals("en", ContentLocale.normalize("fr"));
    }

    @Test
    void pickPrefersRequestedThenEnglishThenAnything() {
        List<String> available = List.of("en", "de");
        assertEquals("de", ContentLocale.pick(available, l -> l, "de").orElseThrow());
        assertEquals("en", ContentLocale.pick(available, l -> l, "ar").orElseThrow());
        assertEquals("de", ContentLocale.pick(List.of("de"), l -> l, "ar").orElseThrow());
        assertTrue(ContentLocale.pick(List.<String>of(), l -> l, "en").isEmpty());
    }
}
