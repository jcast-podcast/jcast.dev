package dev.jcast.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import java.util.Collections;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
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
    @Tag("UC-003")
    @DisplayName("UC-003 A1: a text longer than the limit is cut at a word boundary and marked with \"...\"")
    void truncateCutsAtAWordAndMarksIt() {
        assertThat(Content.truncate("kort", 10)).isEqualTo("kort");
        assertThat(Content.truncate("een twee drie vier", 12)).isEqualTo("een twee...");
        assertThat(Content.truncate("een twee drie", 8)).as("cut right after a word").isEqualTo("een twee...");
        assertThat(Content.truncate("kort enzovoortsenzovoorts", 12)).as("the word boundary is early in the text")
                .isEqualTo("kort...");
        assertThat(Content.truncate("eenheelerglangwoord", 8)).as("only one word").isEqualTo("eenheele...");
    }

    @Test
    @Tag("UC-003")
    @DisplayName("UC-003 A1: the automatic summary is the first 70 words, marked with \"...\" when there are more")
    void firstWordsMarksTheCut() {
        String seventy = String.join(" ", Collections.nCopies(70, "w"));
        assertThat(Content.firstWords(seventy, 70)).isEqualTo(seventy);
        assertThat(Content.firstWords(seventy + " x", 70)).as("71 short words fit in 250 characters")
                .isEqualTo(seventy + "...").hasSizeLessThan(250);
        assertThat(Content.firstWords("", 70)).isEmpty();
        assertThat(Content.truncate(Content.firstWords(seventy + " x", 70), 250)).as("one mark, not two")
                .isEqualTo(seventy + "...");
    }

    @Test
    void plainStripsTagsWithoutSpacingInlineMarkup() {
        assertThat(Content.plain("<p><strong>Pieter Vincken</strong>, architect.</p><p>Volgende alinea</p>"))
                .isEqualTo("Pieter Vincken, architect. Volgende alinea");
    }
}
