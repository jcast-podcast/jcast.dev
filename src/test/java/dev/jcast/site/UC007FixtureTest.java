package dev.jcast.site;

import dev.jcast.site.SiteSupport.Item;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-007 on the fixture site (src/test/fixture-site): the content that is a draft or dated in the future. */
@QuarkusTest
@TestProfile(FixtureSiteProfile.class)
@RoqAndRoll(port = 18217) // its own port, see RoqServerReady
@Tag("UC-007")
@DisplayName("UC-007 Publish Content (fixture site)")
class UC007FixtureTest {

    @Test
    @DisplayName("A1: a draft and content dated in the future are left out of the build: no page, no listing, no sitemap, no feed")
    void draftAndFutureContentIsNotInTheBuild() {
        List<Item> unreleased = new ArrayList<>(unreleased(FIXTURE, "episodes"));
        unreleased.addAll(unreleased(FIXTURE, "blog"));
        assertThat(unreleased).as("fixture content that is not released").anyMatch(Item::draft)
                .anyMatch(i -> i.date().isAfter(LocalDate.now(BRUSSELS)));
        assertThat(unreleased).anyMatch(Item::isEpisode).anyMatch(i -> !i.isEpisode());

        List<String> pages = new ArrayList<>();
        for (String path : List.of("/", "/episodes/", "/blog/", "/topics/alpha/", "/topics/beta/", "/sitemap.xml",
                "/episodes/index.xml", "/blog/index.xml", "/index.xml")) {
            pages.add(get(path));
        }
        for (Item item : unreleased) {
            if (!item.isEpisode()) {
                when().get(item.path()).then().statusCode(404); // episodes: UC-002 Pre-1
            }
            for (String page : pages) {
                assertThat(page).as("%s in a page of the build", item.folder()).doesNotContain(item.path())
                        .doesNotContain(item.title());
            }
        }
        // the released content is in the same sitemap
        String sitemap = get("/sitemap.xml");
        for (Item item : released(FIXTURE, "episodes")) {
            assertThat(sitemap).contains(item.path());
        }
    }
}
