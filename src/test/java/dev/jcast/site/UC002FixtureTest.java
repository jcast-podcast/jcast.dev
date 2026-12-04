package dev.jcast.site;

import dev.jcast.site.SiteSupport.Item;
import dev.jcast.site.SiteSupport.PersonCard;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-002 on the fixture site (src/test/fixture-site): the edge cases the released content has no example of. */
@QuarkusTest
@TestProfile(FixtureSiteProfile.class)
@RoqAndRoll(port = 18212) // its own port, see RoqServerReady
@Tag("UC-002")
@DisplayName("UC-002 Listen To Episode (fixture site)")
class UC002FixtureTest {

    private static final Item FIRST = item(FIXTURE, "episodes", "s01e01-first");
    private static final Item SECOND = item(FIXTURE, "episodes", "s01e02-second");

    @Test
    @DisplayName("Pre-1: a draft and an episode dated in the future have no page")
    void unpublishedEpisodesHaveNoPage() {
        List<Item> unpublished = unreleased(FIXTURE, "episodes");
        assertThat(unpublished).as("a draft and a future episode in the fixture")
                .anyMatch(Item::draft).anyMatch(i -> i.date().isAfter(java.time.LocalDate.now(BRUSSELS)));
        for (Item episode : unpublished) {
            when().get(episode.path()).then().statusCode(404);
        }
        assertThat(get(FIRST.path())).as("a published episode of the fixture has its page").contains(FIRST.title());
    }

    @Test
    @DisplayName("A2: a guest without a person profile is left out, the other guests are shown")
    void guestWithoutProfileIsLeftOut() {
        assertThat(FIRST.guestIds()).containsExactly("guest_image", "ghost_guest");
        assertThat(hasProfile(FIXTURE, "ghost_guest")).isFalse();
        String html = get(FIRST.path());
        assertThat(personCards(html)).extracting(PersonCard::heading).containsExactly("Gast: Guest Image");
        assertThat(html).doesNotContain("ghost_guest").doesNotContain("Ghost");
    }

    @Test
    @DisplayName("A3: an episode without show notes shows only its text")
    void episodeWithoutShowNotes() {
        assertThat(FIRST.body()).doesNotContain("## Show notes");
        String html = get(FIRST.path());
        String shown = text(first("<div class=\"episode-body\">(.*?)<div class=\"episode-meta\">", html));
        assertThat(shown).isEqualTo(normalized(FIRST.body()));
        // the contrast: an episode with the section shows it
        assertThat(SECOND.body()).contains("## Show notes");
        assertThat(text(first("<div class=\"episode-body\">(.*?)<div class=\"episode-meta\">", get(SECOND.path()))))
                .contains("Show notes").contains("SHOW-NOTE-ITEM");
    }

    @Test
    @DisplayName("BR-003: with more related articles than three, the three newest are shown")
    void relatedLimitBites() {
        List<Item> candidates = released(FIXTURE, "blog").stream()
                .filter(a -> a.firstThreeTopics().stream().filter(FIRST.firstThreeTopics()::contains).count() >= 2)
                .sorted(Comparator.comparing(Item::date).reversed()).toList();
        assertThat(candidates).as("related article candidates of %s", FIRST.folder()).hasSizeGreaterThan(3);
        assertThat(shownRelated(get(FIRST.path()), byPath(FIXTURE)).posts())
                .containsExactlyElementsOf(candidates.subList(0, 3));
    }

    @Test
    @DisplayName("BR-004: a guest without image gets the portrait of the thumbnail, a guest without either gets none")
    void guestPortraitFallsBackToThumbnail() {
        assertThat(SECOND.guestIds()).containsExactly("guest_thumb", "guest_none");
        assertThat(person(FIXTURE, "guest_thumb").has("image")).isFalse();
        assertThat(person(FIXTURE, "guest_none").has("image")).isFalse();
        assertThat(person(FIXTURE, "guest_none").has("thumbnail")).isFalse();
        List<PersonCard> cards = personCards(get(SECOND.path()));
        assertThat(cards).hasSize(2);
        String stem = stem(person(FIXTURE, "guest_thumb").get("thumbnail").asText());
        assertThat(cards.get(0).picture()).as("portrait of the guest with a thumbnail")
                .contains("<source type=\"image/webp\" srcset=\"" + stem + "-");
        assertThat(cards.get(1).picture()).as("portrait of the guest without picture").isNull();
    }

    @Test
    @DisplayName("BR-007: the description of the front matter is not shown on the page, but is the description for search engines and social media")
    void descriptionIsOnlyForSearchEngines() {
        String description = FIRST.text("description");
        assertThat(description).isNotBlank();
        String html = get(FIRST.path());
        assertThat(text(html.substring(html.indexOf("<body")))).as("visible text").doesNotContain(description);
        assertThat(unescape(first("<meta name=\"description\" content=\"([^\"]*)\"", html))).isEqualTo(description);
        assertThat(unescape(first("<meta property=\"og:description\" content=\"([^\"]*)\"", html)))
                .isEqualTo(description);
    }
}
