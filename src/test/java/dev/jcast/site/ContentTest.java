package dev.jcast.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;

class ContentTest {

    @Test
    void datesAreDutch() {
        ZoneId brussels = ZoneId.of("Europe/Brussels");
        assertThat(Content.dutchDate(ZonedDateTime.of(2026, 11, 2, 0, 0, 0, 0, brussels))).isEqualTo("2 november 2026");
        assertThat(Content.dutchDate(ZonedDateTime.of(2025, 3, 1, 0, 0, 0, 0, brussels))).isEqualTo("1 maart 2025");
    }

    @Test
    void topicKeysAreUrlFriendly() {
        assertThat(Content.topicKey("Developer Life")).isEqualTo("developer-life");
        assertThat(Content.topicKey("AI")).isEqualTo("ai");
        assertThat(Content.topicKey(" Clean Code ")).isEqualTo("clean-code");
        assertThat(Content.topicKey("Café & Code")).as("UC-004 BR-001: accents and punctuation").isEqualTo("cafe-code");
    }

    @Test
    void truncateCutsAtAWordAndMarksIt() {
        assertThat(Content.truncate("kort", 10)).isEqualTo("kort");
        assertThat(Content.truncate("een twee drie vier", 12)).isEqualTo("een twee...");
    }

    @Test
    void plainStripsTagsWithoutSpacingInlineMarkup() {
        assertThat(Content.plain("<p><strong>Pieter Vincken</strong>, architect.</p><p>Volgende alinea</p>"))
                .isEqualTo("Pieter Vincken, architect. Volgende alinea");
    }
}
