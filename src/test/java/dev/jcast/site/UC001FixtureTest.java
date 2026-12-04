package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import dev.jcast.site.SiteSupport.Item;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.jcast.site.SiteSupport.*;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-001 on the fixture site (src/test/fixture-site): the edge cases the released content has no example of. */
@QuarkusTest
@TestProfile(FixtureSiteProfile.class)
@RoqAndRoll(port = 18211) // its own port, see RoqServerReady
@Tag("UC-001")
@DisplayName("UC-001 Browse Episodes (fixture site)")
class UC001FixtureTest {

    private static final List<Item> EPISODES = released(FIXTURE, "episodes");

    private static Item special() {
        return EPISODES.stream().filter(i -> i.specialLabel() != null).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("A3: when all episodes fit on one page, the overview shows no page navigation")
    void singlePageShowsNoNavigation() {
        assertThat(EPISODES).as("released episodes of the fixture").hasSizeBetween(1, 3);
        String html = get("/episodes/");
        assertThat(allMatches(html, "<article class=\"episode-card\">")).hasSameSizeAs(EPISODES);
        assertThat(html).doesNotContain("aria-label=\"Paginering\"").doesNotContain("pagination-info");
    }

    @Test
    @DisplayName("BR-003: a special with its own special label carries it on the home page, its own page and its overview card")
    void specialWithOwnLabel() {
        Item special = special();
        assertThat(special.special()).isTrue();
        assertThat(special.specialLabel()).isEqualTo("Bonus");
        String label = special.specialLabel();

        String home = get("/");
        String homeCard = all("<li class=\"home-episode-card\">(.*?)</li>", home).stream()
                .filter(c -> c.contains("href=\"" + special.path() + "\"")).findFirst().orElseThrow();
        assertThat(text(first("<p class=\"episode-tag[^\"]*\">(.*?)</p>", homeCard))).as("home page").isEqualTo(label);

        assertThat(text(first("<p class=\"episode-tag[^\"]*\">(.*?)</p>", get(special.path()))))
                .as("own page").isEqualTo(label);

        String card = all("<article class=\"episode-card\">(.*?)</article>", get("/episodes/")).stream()
                .filter(c -> c.contains("href=\"" + special.path() + "\"")).findFirst().orElseThrow();
        assertThat(text(first("class=\"episode-number[^\"]*\">(.*?)</div>", card))).as("overview card")
                .isEqualTo(label);
    }

    @Test
    @DisplayName("BR-006: a platform without a configured link is not shown")
    void platformWithoutLinkIsNotShown() {
        List<String> configured = new ArrayList<>();
        int unconfigured = 0;
        for (JsonNode p : dataFile(FIXTURE, "settings.yml").get("platforms")) {
            if (p.path("url").asText("").isBlank()) {
                unconfigured++;
            } else {
                configured.add(p.get("url").asText());
            }
        }
        assertThat(unconfigured).as("platforms without link in the fixture").isGreaterThan(0);
        assertThat(configured).as("platforms with link in the fixture").isNotEmpty();

        String block = first("<div class=\"platform-icons\">(.*?)</div>", get("/episodes/"));
        assertThat(allMatches(block, "<a href=\"([^\"]+)\"")).containsExactlyElementsOf(configured);
        assertThat(allMatches(block, "aria-label=\"Beluister op ([^\"]+)\"")).containsExactly("Spotify", "Apple Podcasts");
    }

    @Test
    @DisplayName("BR-004: an episode without a season is listed under season 1 and labelled as season 1")
    void episodeWithoutSeasonIsSeasonOne() {
        Item seasonless = EPISODES.stream().filter(i -> !i.special() && i.season() == null).findFirst().orElseThrow();
        Item seasonOne = EPISODES.stream().filter(i -> Integer.valueOf(1).equals(i.season())).findFirst().orElseThrow();

        Map<String, String> headingOf = new HashMap<>();
        Matcher m = Pattern.compile("(?s)season-divider-label\">(.*?)</span>|episode-title-list\">\\s*<a href=\"([^\"]+)\"")
                .matcher(get("/episodes/"));
        String heading = null;
        while (m.find()) {
            if (m.group(1) != null) {
                heading = text(m.group(1));
            } else {
                headingOf.put(m.group(2), heading);
            }
        }
        assertThat(headingOf.get(seasonless.path())).as("heading above %s", seasonless.folder()).isEqualTo("Seizoen 1");
        assertThat(headingOf.get(seasonOne.path())).isEqualTo("Seizoen 1");
        assertThat(all("season-divider-label\">(.*?)</span>", get("/episodes/")).stream().map(SiteSupport::text))
                .as("one heading for season 1").containsOnlyOnce("Seizoen 1");

        assertThat(text(first("<p class=\"episode-tag[^\"]*\">(.*?)</p>", get(seasonless.path()))))
                .isEqualTo("S01E%02d".formatted(seasonless.episode()));
    }

    @Test
    @DisplayName("BR-005: a card of an episode with more than three topics shows only the first three, in order")
    void cardShowsOnlyTheFirstThreeTopics() {
        Item many = EPISODES.stream().filter(i -> i.topics().size() > 3).findFirst().orElseThrow();
        String card = all("<article class=\"episode-card\">(.*?)</article>", get("/episodes/")).stream()
                .filter(c -> c.contains("href=\"" + many.path() + "\"")).findFirst().orElseThrow();
        assertThat(all("class=\"topic-pill\" href=\"[^\"]+\">(.*?)</a>", card).stream().map(SiteSupport::text).toList())
                .containsExactlyElementsOf(many.topics().subList(0, 3));
    }
}
