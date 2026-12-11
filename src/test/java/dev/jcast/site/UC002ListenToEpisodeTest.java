package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import dev.jcast.site.SiteSupport.Item;
import dev.jcast.site.SiteSupport.PersonCard;
import dev.jcast.site.SiteSupport.Platform;
import dev.jcast.site.SiteSupport.Related;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-002: the episode page, checked against the content files and the use case, not against the templates. */
@QuarkusTest
@RoqAndRoll(port = 18202) // its own port, see RoqServerReady
@Tag("UC-002")
@DisplayName("UC-002 Listen To Episode")
class UC002ListenToEpisodeTest {

    private static final String S02E07 = "s02e07-audit-trails-ai-en-avocados-een-babbel-over-gereguleerde-software";
    private static final String S02E03 = "s02e03-wie-is-er-eigenlijk-in-charge-jij-of-je-agent";
    private static final String S02E04 = "s02e04-het-werkt-maar-is-het-goed";
    private static final String S01E02 = "s01e02-clean-architecture-with-jeroen";

    private final List<Item> episodes = released("episodes");

    @Test
    @DisplayName("Step 2: shows the episode label (S02E07, or Special for a special)")
    void showsTheLabel() {
        for (Item episode : episodes) {
            String expected = episode.special()
                    ? (episode.specialLabel() != null ? episode.specialLabel() : "Special")
                    : "S%02dE%02d".formatted(episode.season(), episode.episode());
            String html = get(episode.path());
            assertThat(text(firstMatch(html, "(?s)<p class=\"episode-tag[^\"]*\">(.*?)</p>")))
                    .as("label of %s", episode.folder()).isEqualTo(expected);
            assertThat(html.contains("episode-tag--special")).as("special styling of %s", episode.folder())
                    .isEqualTo(episode.special());
        }
    }

    @Test
    @DisplayName("Step 2: shows the episode title")
    void showsTheTitle() {
        for (Item episode : episodes) {
            assertThat(text(firstMatch(get(episode.path()), "(?s)<h1 class=\"episode-title\">(.*?)</h1>")))
                    .as("title of %s", episode.folder()).isEqualTo(episode.title());
        }
    }

    @Test
    @DisplayName("Step 2: shows up to three topics, the first three of the episode")
    void showsUpToThreeTopics() {
        for (Item episode : episodes) {
            String section = firstMatch(get(episode.path()), "(?s)<section class=\"content-topics\".*?</section>");
            assertThat(section).as("topics of %s", episode.folder()).isNotNull();
            List<String> shown = allMatches(section, "(?s)<a class=\"topic-pill\" href=\"[^\"]+\">(.*?)</a>").stream()
                    .map(SiteSupport::text).toList();
            assertThat(shown).as("topics of %s", episode.folder()).containsExactlyElementsOf(episode.firstThreeTopics())
                    .hasSizeLessThanOrEqualTo(3);
            assertThat(allMatches(section, "<a class=\"topic-pill\" href=\"([^\"]+)\">"))
                    .as("topic links of %s", episode.folder())
                    .containsExactlyElementsOf(episode.firstThreeTopics().stream()
                            .map(t -> "/topics/" + topicKey(t) + "/").toList());
        }
    }

    @Test
    @DisplayName("Step 2: shows the thumbnail as a picture with WebP and JPEG, with width and height (UC-001 BR-007)")
    void showsTheThumbnail() {
        for (Item episode : episodes) {
            String container = firstMatch(get(episode.path()),
                    "(?s)<div class=\"episode-thumbnail-container\">(.*?)</div>");
            assertThat(container).as("thumbnail of %s", episode.folder()).isNotNull()
                    .contains("<picture>", "<source type=\"image/webp\"", episode.path() + "thumbnail-")
                    .containsPattern("width=\"\\d+\" height=\"\\d+\"");
        }
    }

    @Test
    @DisplayName("BR-007: the text is an introduction, then the show notes with their parts in order, without tables")
    void showNotesHaveTheirPartsInOrder() {
        List<String> parts = List.of("h2 Show notes", "h3 Wat komt aan bod?", "h3 Het gesprek", "h3 Tools en bronnen");
        for (Item episode : episodes) {
            String body = firstMatch(get(episode.path()),
                    "(?s)<div class=\"episode-body\">(.*?)<div class=\"episode-meta\">");
            assertThat(body).as("text of %s", episode.folder()).isNotNull().doesNotContain("<table");
            List<String> headings = java.util.regex.Pattern.compile("(?s)<(h[1-6])[^>]*>(.*?)</\\1>").matcher(body)
                    .results().map(m -> m.group(1) + " " + text(m.group(2))).toList();
            assertThat(headings).as("headings of %s", episode.folder())
                    .isIn(parts, Stream.concat(parts.stream(), Stream.of("h3 Quick fire")).toList());
            assertThat(body.strip()).as("%s starts with its introduction", episode.folder()).startsWith("<p>");
        }
    }

    @Test
    @DisplayName("BR-006: dates are written in Dutch as day, full month name and year")
    void datesAreDutch() {
        assertThat(text(firstMatch(get(item("episodes", S02E07).path()), "(?s)<time [^>]*>(.*?)</time>")))
                .isEqualTo("2 november 2026");
        for (Item episode : episodes) {
            String html = get(episode.path());
            assertThat(text(firstMatch(html, "(?s)<time [^>]*class=\"episode-date\">(.*?)</time>")))
                    .as("date of %s", episode.folder()).isEqualTo(dutchDate(episode.date()));
            assertThat(firstMatch(html, "<time datetime=\"([^\"]+)\" class=\"episode-date\">"))
                    .as("machine readable date of %s", episode.folder()).isEqualTo(episode.date().toString());
        }
    }

    @Test
    @DisplayName("Step 3: shows each guest with portrait, name, description and socials")
    void showsEachGuest() {
        List<Item> withGuests = episodes.stream().filter(e -> !e.guestIds().isEmpty()).toList();
        assertThat(withGuests).isNotEmpty();
        for (Item episode : withGuests) {
            List<PersonCard> cards = personCards(get(episode.path()));
            List<String> profiled = episode.guestIds().stream().filter(id -> hasProfile(REAL, id)).toList();
            assertThat(cards).as("guests with a profile of %s", episode.folder()).hasSize(profiled.size());
            for (int i = 0; i < cards.size(); i++) {
                JsonNode guest = person(profiled.get(i));
                PersonCard card = cards.get(i);
                assertThat(card.heading()).isEqualTo("Gast: " + guest.get("name").asText());
                assertThat(card.description()).as("description of %s", guest.get("name").asText())
                        .isEqualTo(normalized(guest.get("description").asText()));
                assertThat(card.picture()).as("portrait of %s", guest.get("name").asText()).isNotNull();
                Map<String, String> socials = new LinkedHashMap<>();
                guest.path("socials").fields().forEachRemaining(e -> socials.put(e.getKey(), e.getValue().asText()));
                assertThat(card.socialLinks()).as("socials of %s", guest.get("name").asText())
                        .containsExactlyInAnyOrderElementsOf(socials.values());
            }
        }
    }

    @Test
    @DisplayName("BR-004: a guest portrait is the guest's image, as a picture with WebP and JPEG (UC-001 BR-007)")
    void guestPortraitComesFromTheImage() {
        for (Item episode : episodes.stream().filter(e -> !e.guestIds().isEmpty()).toList()) {
            List<PersonCard> cards = personCards(get(episode.path()));
            for (int i = 0; i < cards.size(); i++) {
                JsonNode guest = person(episode.guestIds().get(i));
                String stem = stem(guest.get("image").asText());
                assertThat(cards.get(i).picture()).as("portrait of %s", guest.get("name").asText())
                        .contains("<source type=\"image/webp\" srcset=\"" + stem + "-")
                        .contains(stem + "-").containsPattern("width=\"\\d+\" height=\"\\d+\"");
            }
        }
    }

    @Test
    @DisplayName("A1: an episode without guests shows no guest section")
    void episodeWithoutGuestsShowsNoGuestSection() {
        List<Item> withoutGuests = episodes.stream().filter(e -> e.guestIds().isEmpty()).toList();
        assertThat(withoutGuests).as("episodes without guest in the content").isNotEmpty();
        for (Item episode : withoutGuests) {
            assertThat(get(episode.path())).as("guest section of %s", episode.folder())
                    .doesNotContain("guest-info").doesNotContain("Gast:");
        }
        // and the case that must not happen the other way round: an episode with a guest has the section
        assertThat(get(item("episodes", S02E07).path())).contains("Gast: Benjamin Claes");
    }

    @Test
    @DisplayName("Step 4: shows the episode description (the text of the episode)")
    void showsTheEpisodeDescription() {
        for (Item episode : episodes) {
            String shown = text(firstMatch(get(episode.path()), "(?s)<div class=\"episode-body\">(.*?)<div class=\"episode-meta\">"));
            String firstLine = episode.body().strip().lines().findFirst().orElseThrow();
            String plain = firstLine.replaceAll("\\[([^\\]]*)]\\([^)]*\\)", "$1").replaceAll("[*_`]", "").strip();
            assertThat(shown.contains(normalized(plain))).as("body of %s starts with: %s", episode.folder(), plain)
                    .isTrue();
        }
    }

    @Test
    @DisplayName("Step 4: links to the listening platforms (UC-001 BR-006)")
    void linksToTheListeningPlatforms() {
        for (Item episode : episodes) {
            String icons = firstMatch(get(episode.path()), "(?s)<div class=\"platform-icons\">(.*?)</div>");
            assertThat(icons).as("platform links of %s", episode.folder()).isNotNull();
            assertThat(allMatches(icons, "<a href=\"([^\"]+)\"")).containsExactlyElementsOf(
                    platforms().stream().map(Platform::url).toList());
        }
    }

    @Test
    @DisplayName("Step 5: shows the audio player of the Podcast Host Platform")
    void showsTheAudioPlayer() {
        for (Item episode : episodes) {
            String html = get(episode.path());
            assertThat(allMatches(html, "<iframe [^>]*\\bsrc=\"([^\"]+)\"")).as("player of %s", episode.folder())
                    .containsExactly(episode.text("player"));
            assertThat(episode.text("player")).startsWith("https://share.transistor.fm/");
        }
    }

    @Test
    @DisplayName("Step 7, BR-001..003: related episodes and articles are those the rules select, in order")
    void relatedContentFollowsTheRules() {
        Map<String, Item> byPath = byPath();
        for (Item episode : episodes) {
            Related expected = related(episode);
            Related shown = shownRelated(get(episode.path()), byPath);
            assertThat(shown.episodes()).as("related episodes of %s", episode.folder())
                    .containsExactlyElementsOf(expected.episodes());
            assertThat(shown.posts()).as("related articles of %s", episode.folder())
                    .containsExactlyElementsOf(expected.posts());
        }
    }

    @Test
    @DisplayName("BR-001: an episode sharing a guest comes first, even when it shares fewer topics")
    void episodeWithSameGuestComesFirst() {
        // Jeroen Bastijns is the guest of S01E02 and S02E03; S01E02 shares only one of the first three topics
        // (Architectuur) with S02E03 and is older than the topic matches, still it is listed first.
        Item current = item("episodes", S02E03);
        Item sameGuest = item("episodes", S01E02);
        assertThat(sameGuest.guestIds()).containsExactlyElementsOf(current.guestIds());
        assertThat(sameGuest.firstThreeTopics()).filteredOn(current.firstThreeTopics()::contains).hasSize(1);

        Related shown = shownRelated(get(current.path()), byPath());
        assertThat(shown.episodes()).isNotEmpty();
        assertThat(shown.episodes().getFirst()).isEqualTo(sameGuest);
    }

    @Test
    @DisplayName("BR-002: content sharing only one of the first three topics is not related")
    void oneSharedTopicIsNotRelated() {
        // S02E04 (Clean Code, Software Engineering, Developer Life) shares only Software Engineering with S02E07.
        Item current = item("episodes", S02E07);
        Item oneTopic = item("episodes", S02E04);
        assertThat(oneTopic.firstThreeTopics()).filteredOn(current.firstThreeTopics()::contains).hasSize(1);
        assertThat(get(current.path())).doesNotContain("href=\"" + oneTopic.path() + "\"");
        // an episode is not related to itself
        assertThat(get(current.path())).doesNotContain("class=\"related-card-title\"><a href=\"" + current.path() + "\"");
    }

    @Test
    @DisplayName("BR-003: at most three related episodes and three related articles, without duplicates")
    void relatedLimitIsThree() {
        Map<String, Item> byPath = byPath();
        for (Item episode : episodes) {
            Related shown = shownRelated(get(episode.path()), byPath);
            assertThat(shown.episodes()).as("related episodes of %s", episode.folder()).hasSizeLessThanOrEqualTo(3)
                    .doesNotHaveDuplicates();
            assertThat(shown.posts()).as("related articles of %s", episode.folder()).hasSizeLessThanOrEqualTo(3)
                    .doesNotHaveDuplicates();
        }
    }

    @Test
    @DisplayName("A4: when nothing is related, the page shows no related section")
    void nothingRelatedShowsNoSection() {
        List<Item> lonely = episodes.stream().filter(e -> related(e).isEmpty()).toList();
        assertThat(lonely).as("the content has an episode with nothing related").isNotEmpty();
        for (Item episode : lonely) {
            assertThat(get(episode.path())).as("related section of %s", episode.folder())
                    .doesNotContain("related-content").doesNotContain("Verder lezen of luisteren");
        }
        // the other way round: an episode with related content shows the section
        assertThat(get(item("episodes", S02E07).path())).contains("Verder lezen of luisteren");
    }

    @Test
    @DisplayName("A5: a related episode opens as an episode (UC-002), a related article as an article (UC-003)")
    void relatedContentCanBeOpened() {
        Map<String, Item> byPath = byPath();
        List<Item> targets = new ArrayList<>();
        for (Item episode : episodes) {
            Related shown = shownRelated(get(episode.path()), byPath);
            targets.addAll(shown.episodes());
            targets.addAll(shown.posts());
        }
        assertThat(targets).isNotEmpty();
        for (Item target : targets.stream().distinct().toList()) {
            String html = get(target.path());
            assertThat(text(firstMatch(html, "(?s)<h1 class=\"episode-title\">(.*?)</h1>"))).isEqualTo(target.title());
            if (target.section().equals("episodes")) {
                assertThat(html).as("%s opens as an episode", target.path())
                        .contains("class=\"episode-player\"").contains("\"@type\":\"PodcastEpisode\"");
            } else {
                assertThat(html).as("%s opens as an article", target.path())
                        .contains("\"@type\":\"BlogPosting\"").doesNotContain("class=\"episode-player\"")
                        .contains(">Auteur: ");
            }
        }
        assertThat(targets).as("related content of both kinds is opened")
                .anyMatch(t -> t.section().equals("episodes")).anyMatch(t -> t.section().equals("blog"));
    }

    @Test
    @DisplayName("Step 8, BR-005: the discussion is the one of the episode, matched on its title, in Dutch")
    void discussionIsMatchedOnTheEpisodeTitle() {
        List<String> titles = new ArrayList<>();
        for (Item episode : episodes) {
            String html = get(episode.path());
            assertThat(html).contains("src=\"https://giscus.app/client.js\"").contains("data-mapping=\"title\"")
                    .contains("data-lang=\"nl\"");
            assertThat(text(firstMatch(html, "(?s)<title>(.*?)</title>"))).as("page title of %s", episode.folder())
                    .startsWith(episode.title());
            titles.add(episode.title());
        }
        assertThat(titles).as("every episode has its own discussion").doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("Step 8: an episode is not published without the discussion")
    void everyEpisodeOffersTheDiscussion() {
        Stream.of(S02E07, S01E02, S02E03).forEach(folder -> assertThat(get(item("episodes", folder).path()))
                .contains("<div id=\"giscus_thread\">"));
    }
}
