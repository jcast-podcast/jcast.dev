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
import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * UC-007 on the fixture site (src/test/fixture-site): the content that is a draft or dated in the future, and the
 * earlier addresses (aliases) of pages that moved.
 */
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

    /** The aliases of the fixture content, released or not, with the page they belong to. */
    private static List<Item> withAliases(boolean released) {
        List<Item> items = new ArrayList<>();
        for (String section : List.of("episodes", "blog")) {
            (released ? released(FIXTURE, section) : unreleased(FIXTURE, section)).stream()
                    .filter(item -> !item.aliases().isEmpty()).forEach(items::add);
        }
        return items;
    }

    private static String slash(String alias) {
        return alias.endsWith("/") ? alias : alias + "/";
    }

    @Test
    @DisplayName("BR-012: every alias of a released page leads to the page: a redirect page that points at its address")
    void aliasRedirectsToThePage() {
        List<Item> moved = withAliases(true);
        assertThat(moved).as("released fixture pages with aliases").anyMatch(Item::isEpisode)
                .anyMatch(i -> !i.isEpisode());
        assertThat(moved.stream().flatMap(i -> i.aliases().stream()))
                .as("an alias written with and one without the closing slash")
                .anyMatch(a -> a.endsWith("/")).anyMatch(a -> !a.endsWith("/"));
        for (Item item : moved) {
            String target = "https://jcast.dev" + item.path();
            get(item.path());
            for (String alias : item.aliases()) {
                io.restassured.response.Response response = given().redirects().follow(false).get(slash(alias));
                assertThat(response.statusCode()).as(alias).isEqualTo(200);
                assertThat(response.contentType()).as(alias).startsWith("text/html");
                assertThat(response.asString()).as("%s of %s", alias, item.folder())
                        .contains("<meta http-equiv=\"refresh\" content=\"0; url=" + target + "\">")
                        .contains("<link rel=\"canonical\" href=\"" + target + "\">")
                        .contains("<meta name=\"robots\" content=\"noindex\">")
                        .contains("<a href=\"" + target + "\">");
                // without the closing slash it reaches the same redirect page
                assertThat(given().get(alias.replaceFirst("/$", "")).then().statusCode(200).extract().asString())
                        .contains("url=" + target);
            }
        }
    }

    @Test
    @DisplayName("A1, BR-012: the alias of a draft or of content dated in the future leads nowhere until the page is published")
    void aliasOfUnreleasedContentIsNotServed() {
        List<Item> unreleased = withAliases(false);
        assertThat(unreleased).as("unreleased fixture pages with aliases").anyMatch(Item::draft)
                .anyMatch(i -> i.date().isAfter(LocalDate.now(BRUSSELS)));
        for (Item item : unreleased) {
            for (String alias : item.aliases()) {
                when().get(slash(alias)).then().statusCode(404);
            }
        }
    }

    @Test
    @DisplayName("BR-012: an alias is not a page of its own: not in the sitemap, not in a feed, not in a listing")
    void aliasIsNotAPage() {
        List<String> pages = new ArrayList<>();
        for (String path : List.of("/", "/episodes/", "/blog/", "/topics/alpha/", "/sitemap.xml",
                "/episodes/index.xml", "/blog/index.xml", "/index.xml")) {
            pages.add(get(path));
        }
        for (Item item : withAliases(true)) {
            for (String alias : item.aliases()) {
                for (String page : pages) {
                    assertThat(page).as("%s in a page of the build", alias)
                            .doesNotContain("\"" + alias + "\"").doesNotContain("jcast.dev" + alias)
                            .doesNotContain(">" + alias);
                }
            }
        }
    }
}
