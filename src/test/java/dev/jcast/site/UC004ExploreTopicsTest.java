package dev.jcast.site;

import dev.jcast.site.SiteSupport.Item;
import dev.jcast.site.SiteSupport.Topic;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import io.quarkiverse.playwright.InjectPlaywright;
import io.quarkiverse.playwright.WithPlaywright;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtendWith;

import java.net.URL;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-004: expectations come from the use case text and from content/ and data/, never from the site's output. */
@QuarkusTest
@RoqAndRoll(port = 18204) // its own port, see RoqServerReady
@WithPlaywright
@ExtendWith(BrowserEvidence.KeptOnFailure.class)
@Tag("UC-004")
@DisplayName("UC-004 Explore Topics")
class UC004ExploreTopicsTest {

    private static final int PAGE_SIZE = 3;

    @TestHTTPResource
    URL site;

    @InjectPlaywright
    BrowserContext context;

    /** Screenshots and a trace of every visit, kept when the test fails. */
    private BrowserEvidence evidence;

    @BeforeEach
    void recordTheVisits(TestInfo test) {
        evidence = new BrowserEvidence(test);
    }

    /** Topics that have at least one released item, as the use case lists them. */
    private static List<Topic> topicsWithItems() {
        return SiteSupport.topics().stream().filter(t -> !SiteSupport.itemsAbout(t.name()).isEmpty())
                .sorted((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name())).toList();
    }

    /** A visitor who has answered the consent question (UC-006), so that its dialog does not cover the page; nothing but the test server is reachable. */
    private BrowserEvidence.Visit visitor() {
        BrowserContext fresh = context.browser().newContext();
        fresh.addInitScript("localStorage.setItem('cookieConsent', 'declined')");
        String local = "http://" + site.getHost() + ":" + site.getPort() + "/";
        fresh.route("**/*", route -> {
            if (route.request().url().startsWith(local) || route.request().url().startsWith("data:")) {
                route.resume();
            } else {
                route.abort();
            }
        });
        return evidence.open(fresh);
    }

    // ---------------------------------------------------------------- directory

    @Test
    @DisplayName("Step 1, Step 2: the directory lists every topic with items, alphabetically")
    void directoryListsTopicsAlphabetically() {
        String html = get("/topics/");
        List<String> names = all("<h2>(.*?)</h2>", html).stream().map(SiteSupport::text).toList();
        assertThat(names).containsExactlyElementsOf(topicsWithItems().stream().map(Topic::name).toList());
        assertThat(names).as("alphabetical").isSortedAccordingTo(String.CASE_INSENSITIVE_ORDER);
    }

    @Test
    @DisplayName("Step 2: each topic in the directory has its number of items and its description")
    void directoryShowsCountAndDescription() {
        String html = get("/topics/");
        for (Topic topic : topicsWithItems()) {
            String card = card(html, topic);
            int count = SiteSupport.itemsAbout(topic.name()).size();
            assertThat(SiteSupport.text(first("topic-directory-count\">(.*?)</span>", card)))
                    .as("count of %s", topic.name()).isEqualTo(count + (count == 1 ? " item" : " items"));
            assertThat(card).as("link of %s", topic.name()).contains("href=\"/topics/" + topic.id() + "/\"");
            assertThat(SiteSupport.text(first("topic-directory-description\">(.*?)</p>", card)))
                    .as("description of %s", topic.name()).isEqualTo(topic.description());
        }
    }

    @Test
    @DisplayName("BR-001: a topic is addressed by its lowercase name with hyphens, its description is looked up by that key")
    void topicAddress() {
        for (Topic topic : SiteSupport.topics()) {
            assertThat(topic.id()).as("key of %s", topic.name())
                    .isEqualTo(topic.name().toLowerCase().replace(' ', '-'));
        }
        // "Developer Life" becomes developer-life, as the use case says.
        String page = get("/topics/developer-life/");
        assertThat(SiteSupport.text(first("<h1[^>]*>(.*?)</h1>", page))).isEqualTo("Developer Life");
        assertThat(metaDescription(page)).isEqualTo(
                SiteSupport.topics().stream().filter(t -> t.id().equals("developer-life")).findFirst().orElseThrow()
                        .description());
        when().get("/topics/Developer%20Life/").then().statusCode(404);
    }

    @Test
    @DisplayName("BR-004: every topic in the topic list has a name and a description")
    void everyTopicHasADescription() {
        assertThat(SiteSupport.topics()).isNotEmpty();
        for (Topic topic : SiteSupport.topics()) {
            assertThat(topic.name()).as("name of %s", topic.id()).isNotBlank();
            assertThat(topic.description()).as("description of %s", topic.id()).isNotBlank();
        }
    }

    // ---------------------------------------------------------------- topic page

    @Test
    @DisplayName("BR-001: every topic an episode or article is about has a topic page, addressed by its name")
    void everyTopicInContentHasAPage() {
        for (String section : List.of("episodes", "blog")) {
            for (Item item : all(section)) {
                for (String name : item.topics()) {
                    assertThat(get("/topics/" + topicKey(name) + "/")).as("topic %s of %s", name, item.folder())
                            .contains(name);
                }
            }
        }
    }

    @Test
    @DisplayName("Step 3, Step 4: a topic page shows the topic with its number of items")
    void topicShowsCount() {
        for (Topic topic : topicsWithItems()) {
            int count = SiteSupport.itemsAbout(topic.name()).size();
            String html = get("/topics/" + topic.id() + "/");
            assertThat(SiteSupport.text(first("<h1[^>]*>(.*?)</h1>", html))).isEqualTo(topic.name());
            assertThat(SiteSupport.text(first("class=\"blog-intro\">(.*?)</p>", html)))
                    .as("count on %s", topic.id())
                    .isEqualTo(count + (count == 1 ? " stuk" : " stukken") + " content over "
                            + topic.name().toLowerCase() + ".");
        }
    }

    @Test
    @DisplayName("Step 4, BR-002: a topic page lists its episodes, then its articles, each newest first")
    void topicListsEpisodesThenArticlesNewestFirst() {
        for (Topic topic : topicsWithItems()) {
            String html = get("/topics/" + topic.id() + "/");
            List<Item> items = SiteSupport.itemsAbout(topic.name());
            List<Item> episodes = items.stream().filter(Item::isEpisode).toList();
            List<Item> posts = items.stream().filter(i -> !i.isEpisode()).toList();
            assertThat(titlesIn(html, "episodes-grid")).as("episodes about %s", topic.name())
                    .containsExactlyElementsOf(episodes.stream().map(Item::title).toList());
            assertThat(titlesIn(html, "posts-grid")).as("articles about %s", topic.name())
                    .containsExactlyElementsOf(posts.stream().map(Item::title).toList());
            assertThat(html.contains("id=\"episodes-section\"")).as("episode group of %s", topic.id())
                    .isEqualTo(!episodes.isEmpty());
            assertThat(html.contains("id=\"posts-section\"")).as("article group of %s", topic.id())
                    .isEqualTo(!posts.isEmpty());
            if (!episodes.isEmpty() && !posts.isEmpty()) {
                assertThat(html.indexOf("episodes-section")).as("episodes first on %s", topic.id())
                        .isLessThan(html.indexOf("posts-section"));
            }
        }
    }

    @Test
    @DisplayName("Step 4, BR-002: items from content that is not released yet are not listed")
    void unreleasedItemsAreNotListed() {
        List<Item> unreleased = new java.util.ArrayList<>(SiteSupport.unreleased("episodes"));
        unreleased.addAll(SiteSupport.unreleased("blog"));
        for (Item item : unreleased) {
            for (String topic : item.topics()) {
                String html = get("/topics/" + topicKey(topic) + "/");
                assertThat(html).as("%s on topic %s", item.folder(), topic).doesNotContain(item.path());
            }
        }
    }

    @Test
    @DisplayName("Step 4, A1: the choice of topics offers every topic with its number of items, the current one selected")
    void topicChoice() {
        List<Topic> topics = topicsWithItems();
        for (Topic current : topics) {
            String html = get("/topics/" + current.id() + "/");
            Matcher select = Pattern.compile("<select id=\"topic-select\".*?</select>", Pattern.DOTALL).matcher(html);
            assertThat(select.find()).isTrue();
            List<String> options = all("<option (.*?)</option>", select.group()).stream()
                    .map(o -> o.replaceAll("\\s+selected", "")).toList();
            assertThat(options).as("choice on %s", current.id()).containsExactlyElementsOf(topics.stream()
                    .map(t -> "value=\"/topics/" + t.id() + "/\">" + t.name() + " ("
                            + SiteSupport.itemsAbout(t.name()).size() + ")").toList());
            assertThat(all("<option ([^>]*selected[^>]*)>", select.group())).as("selected option")
                    .singleElement().asString().contains("/topics/" + current.id() + "/");
        }
    }

    @Test
    @DisplayName("A1: choosing another topic in the choice opens that topic")
    void switchTopic() {
        Topic from = topicsWithItems().get(0);
        Topic to = topicsWithItems().get(1);
        try (BrowserEvidence.Visit fresh = visitor()) {
            Page page = fresh.newPage();
            page.navigate(site + "topics/" + from.id() + "/");
            page.selectOption("#topic-select", "/topics/" + to.id() + "/");
            page.waitForURL("**/topics/" + to.id() + "/");
            assertThat(page.url()).endsWith("/topics/" + to.id() + "/");
            assertThat(page.locator("h1").first().innerText().trim()).isEqualTo(to.name());
            assertThat(page.locator("#topic-select").inputValue()).isEqualTo("/topics/" + to.id() + "/");
        }
    }

    // ---------------------------------------------------------------- paging

    @Test
    @DisplayName("Step 5, Step 6, BR-002: more than three items give page navigation with the total pages, three items a page")
    void paginationForManyItems() {
        boolean seen = false;
        for (Topic topic : topicsWithItems()) {
            int count = SiteSupport.itemsAbout(topic.name()).size();
            if (count <= PAGE_SIZE) {
                continue;
            }
            seen = true;
            String html = get("/topics/" + topic.id() + "/");
            assertThat(html).as("navigation on %s", topic.id()).contains("id=\"content-pagination\"")
                    .contains("Vorige").contains("Volgende");
            assertThat(SiteSupport.text(first("pagination-info\">(.*?)</span>\\s*<button", html)))
                    .as("page counter on %s (%d items)", topic.id(), count)
                    .isEqualTo("1 / " + (count + PAGE_SIZE - 1) / PAGE_SIZE);
        }
        assertThat(seen).as("content has a topic with more than three items").isTrue();
    }

    @Test
    @DisplayName("Step 5, Step 6, Step 7, BR-002: the browser shows three items a page, moves between pages, and hides an empty group")
    void pagingInTheBrowser() {
        List<Topic> paged = SiteSupport.pagedTopics();
        assertThat(paged).as("topics with more than three items").isNotEmpty();
        Topic topic = paged.stream().filter(SiteSupport::hidesAGroupOnSomePage).findFirst()
                .orElseThrow(() -> new AssertionError("content has no topic with a page where a group is empty"));
        List<List<Item>> expected = SiteSupport.topicPages(topic.name());
        try (BrowserEvidence.Visit fresh = visitor()) {
            Page page = fresh.newPage();
            page.navigate(site + "topics/" + topic.id() + "/");

            // Step 5 and Step 6 forwards: every page shows its three items, the counter and the buttons follow.
            for (int i = 0; i < expected.size(); i++) {
                assertShows(page, expected, i);
                if (i < expected.size() - 1) {
                    page.locator("[data-action=next]").click();
                }
            }
            // Next on the last page stays on the last page.
            page.locator("[data-action=next]").click();
            assertShows(page, expected, expected.size() - 1);
            // Step 6 backwards.
            for (int i = expected.size() - 2; i >= 0; i--) {
                page.locator("[data-action=prev]").click();
                assertShows(page, expected, i);
            }
            // Previous on the first page stays on the first page.
            page.locator("[data-action=prev]").click();
            assertShows(page, expected, 0);
        }
    }

    private static void assertShows(Page page, List<List<Item>> expected, int index) {
        List<Item> items = expected.get(index);
        String where = "page " + (index + 1) + " of " + expected.size();
        @SuppressWarnings("unchecked")
        List<String> titles = (List<String>) page.evaluate("Array.from(document.querySelectorAll('.related-card-title a'))"
                + ".filter(a => a.offsetParent !== null).map(a => a.textContent.trim())");
        assertThat(titles).as("items on %s", where).containsExactlyElementsOf(items.stream().map(i -> normalized(i.title())).toList());
        assertThat(visible(page, "#episodes-section")).as("episode group on %s", where)
                .isEqualTo(items.stream().anyMatch(Item::isEpisode));
        assertThat(visible(page, "#posts-section")).as("article group on %s", where)
                .isEqualTo(items.stream().anyMatch(i -> !i.isEpisode()));
        assertThat(page.locator("[data-current]").innerText().trim()).as("current page on %s", where)
                .isEqualTo(String.valueOf(index + 1));
        assertThat(page.locator("[data-total]").innerText().trim()).as("total pages on %s", where)
                .isEqualTo(String.valueOf(expected.size()));
        assertThat(disabled(page, "prev")).as("previous disabled on %s", where).isEqualTo(index == 0);
        assertThat(disabled(page, "next")).as("next disabled on %s", where).isEqualTo(index == expected.size() - 1);
    }

    private static boolean visible(Page page, String selector) {
        return page.locator(selector).count() > 0 && page.locator(selector).isVisible();
    }

    private static boolean disabled(Page page, String action) {
        return page.locator("[data-action=" + action + "]").getAttribute("class").contains("pagination-btn--disabled");
    }

    @Test
    @DisplayName("A2: a topic with three items or fewer shows all of them without page navigation")
    void noPaginationForFewItems() {
        boolean seen = false;
        for (Topic topic : topicsWithItems()) {
            int count = SiteSupport.itemsAbout(topic.name()).size();
            if (count > PAGE_SIZE) {
                continue;
            }
            seen = true;
            String html = get("/topics/" + topic.id() + "/");
            assertThat(html).as("no navigation on %s (%d items)", topic.id(), count)
                    .doesNotContain("id=\"content-pagination\"");
            assertThat(all("related-card-title\">", html)).as("all items of %s", topic.id()).hasSize(count);
        }
        assertThat(seen).as("content has a topic with three items or fewer").isTrue();
    }

    // ---------------------------------------------------------------- search engines

    @Test
    @DisplayName("BR-003: the description of a topic is the description for search engines")
    void descriptionForSearchEngines() {
        for (Topic topic : topicsWithItems()) {
            assertThat(metaDescription(get("/topics/" + topic.id() + "/"))).as("meta description of %s", topic.id())
                    .isEqualTo(topic.description());
        }
    }

    // ---------------------------------------------------------------- helpers

    private static String metaDescription(String html) {
        return SiteSupport.unescape(first("<meta name=\"description\" content=\"([^\"]*)\"", html));
    }

    /** The titles of the cards in one group (episodes-grid or posts-grid) of a topic page. */
    private static List<String> titlesIn(String html, String gridId) {
        int start = html.indexOf("id=\"" + gridId + "\"");
        if (start < 0) {
            return List.of();
        }
        int end = html.indexOf("</section>", start);
        int nextGroup = html.indexOf("taxonomy-group", start);
        String grid = html.substring(start, nextGroup > 0 && nextGroup < end ? nextGroup : end);
        return all("related-card-title\"><a href=\"[^\"]+\">(.*?)</a>", grid).stream().map(SiteSupport::text).toList();
    }

    /** The directory card of one topic. */
    private static String card(String html, Topic topic) {
        return all("<article class=\"topic-directory-card\">(.*?)</article>", html).stream()
                .filter(c -> c.contains("href=\"/topics/" + topic.id() + "/\"")).findFirst()
                .orElseThrow(() -> new AssertionError("no directory card for " + topic.id()));
    }
}
