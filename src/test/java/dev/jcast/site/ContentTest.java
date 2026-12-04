package dev.jcast.site;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;

class ContentTest {

    @Test
    void datesAreDutch() {
        assertEquals("2 november 2026", Content.dutchDate(ZonedDateTime.of(2026, 11, 2, 0, 0, 0, 0, ZoneId.of("Europe/Brussels"))));
        assertEquals("1 maart 2025", Content.dutchDate(ZonedDateTime.of(2025, 3, 1, 0, 0, 0, 0, ZoneId.of("Europe/Brussels"))));
    }

    @Test
    void topicKeysAreUrlFriendly() {
        assertEquals("developer-life", Content.topicKey("Developer Life"));
        assertEquals("ai", Content.topicKey("AI"));
        assertEquals("clean-code", Content.topicKey(" Clean Code "));
    }

    @Test
    void truncateCutsAtAWordAndMarksIt() {
        assertEquals("kort", Content.truncate("kort", 10));
        assertEquals("een twee...", Content.truncate("een twee drie vier", 12));
    }

    @Test
    void plainStripsTagsWithoutSpacingInlineMarkup() {
        assertEquals("Pieter Vincken, architect. Volgende alinea",
                Content.plain("<p><strong>Pieter Vincken</strong>, architect.</p><p>Volgende alinea</p>"));
    }
}
