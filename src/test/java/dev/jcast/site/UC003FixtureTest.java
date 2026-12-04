package dev.jcast.site;

import dev.jcast.site.SiteSupport.Item;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.jcast.site.SiteSupport.*;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-003 on the fixture site (src/test/fixture-site): the edge cases the released content has no example of. */
@QuarkusTest
@TestProfile(FixtureSiteProfile.class)
@RoqAndRoll(port = 18213) // its own port, see RoqServerReady
@Tag("UC-003")
@DisplayName("UC-003 Read Blog Article (fixture site)")
class UC003FixtureTest {

    private static final Item BY_NAME = item(FIXTURE, "blog", "2026-04-01-by-name");
    private static final Item SHORT = item(FIXTURE, "blog", "2026-04-05-short");

    @Test
    @DisplayName("A1: an article without summary whose text is not cut shows all of it, without '...'")
    void uncutTextHasNoEllipsis() {
        assertThat(SHORT.text("summary")).isNull();
        String body = normalized(SHORT.body());
        assertThat(body.split(" ")).hasSizeLessThan(70);
        assertThat(body.length()).isLessThan(250);
        String card = all("<article class=\"episode-card\">(.*?)</article>", get("/blog/")).stream()
                .filter(c -> c.contains("href=\"" + SHORT.path() + "\"")).findFirst().orElseThrow();
        assertThat(text(first("<div class=\"episode-summary\">(.*?)</div>", card))).isEqualTo(body);
    }

    @Test
    @DisplayName("A2: an author given by name only is shown by name, without portrait, bio or socials")
    void authorByNameOnly() {
        assertThat(BY_NAME.data().get("authors").get(0).has("id")).isFalse();
        String html = get(BY_NAME.path());
        String authors = first("(<div class=\"guest-info\">.*?)<div class=\"episode-body\">", html);
        assertThat(text(authors)).isEqualTo("Auteur: Name Only");
        assertThat(authors).doesNotContain("<picture").doesNotContain("<a ").doesNotContain("guest-description");
    }

    @Test
    @DisplayName("A3: an article with nothing related shows no related section")
    void nothingRelatedShowsNoSection() {
        List<Item> lonely = released(FIXTURE, "blog").stream().filter(a -> related(a).isEmpty()).toList();
        assertThat(lonely).as("articles of the fixture with nothing related").isNotEmpty();
        for (Item article : lonely) {
            assertThat(get(article.path())).as("related section of %s", article.folder())
                    .doesNotContain("related-content").doesNotContain("Verder lezen of luisteren");
        }
        // the other way round: an article with related content shows the section
        Item related = released(FIXTURE, "blog").stream().filter(a -> !related(a).isEmpty()).findFirst().orElseThrow();
        assertThat(get(related.path())).contains("Verder lezen of luisteren");
    }
}
