package dev.jcast.site;

import dev.jcast.site.SiteSupport.Item;
import dev.jcast.site.SiteSupport.Platform;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-001: expectations come from the use case text and from content/ and data/, never from the site's output. */
@QuarkusTest
@RoqAndRoll(port = 18201) // its own port, see RoqServerReady
@Tag("UC-001")
@DisplayName("UC-001 Browse Episodes")
class UC001BrowseEpisodesTest {

    private static final int PAGE_SIZE = 3;
    private static final DateTimeFormatter DUTCH_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy",
            Locale.forLanguageTag("nl-BE"));

    /** One card of the episode overview, with the season heading it is listed under. */
    private record Card(String heading, String html) {
        String title() {
            return SiteSupport.text(first("episode-title-list\">(.*?)</h3>", html));
        }

        String url() {
            return first("episode-title-list\">\\s*<a href=\"([^\"]+)\"", html);
        }

        String label() {
            return SiteSupport.text(first("class=\"episode-number[^\"]*\">(.*?)</div>", html));
        }

        String date() {
            return SiteSupport.text(first("card-date\">(.*?)</span>", html));
        }

        List<String> topicNames() {
            return all("class=\"topic-pill\" href=\"[^\"]+\">(.*?)</a>", html).stream().map(SiteSupport::text).toList();
        }
    }

    private static final List<Item> EPISODES = SiteSupport.released("episodes");

    // ---------------------------------------------------------------- home page

    @Test
    @DisplayName("Step 1, Step 2: home page has the introduction, the player of the latest episode and the three most recent episodes")
    void homePage() {
        String html = get("/");
        Item latest = EPISODES.getFirst();
        assertThat(html).as("introduction").contains("Welkom bij JCast");
        assertThat(html).as("latest episode section").contains("Laatste Aflevering");
        assertThat(html).as("player of the latest episode (%s)", latest.folder())
                .contains("<iframe").contains("src=\"" + latest.player() + "\"");
        assertThat(all("<li class=\"home-episode-card\">(.*?)</li>", html))
                .as("the three most recent episodes").hasSize(PAGE_SIZE);
    }

    @Test
    @DisplayName("A1, BR-002: the home player plays the latest episode through the host platform, not an older one")
    void homePlayerIsLatestEpisode() {
        String html = get("/");
        assertThat(html).contains("src=\"" + EPISODES.getFirst().player() + "\"");
        for (Item older : EPISODES.subList(1, EPISODES.size())) {
            assertThat(html).as("player of older episode %s", older.folder()).doesNotContain(older.player());
        }
    }

    @Test
    @DisplayName("BR-001, BR-002: home page shows the three most recent episodes, newest first, no older ones")
    void homeCardsAreTheThreeNewest() {
        String html = get("/");
        List<Item> expected = EPISODES.subList(0, PAGE_SIZE);
        List<String> urls = all("<li class=\"home-episode-card\">\\s*<a href=\"([^\"]+)\"", html);
        assertThat(urls).containsExactlyElementsOf(expected.stream().map(Item::path).toList());
        List<String> titles = all("home-episode-title\">(.*?)</h3>", html).stream().map(SiteSupport::text).toList();
        assertThat(titles).containsExactlyElementsOf(expected.stream().map(Item::title).toList());
    }

    @Test
    @DisplayName("Step 2, BR-003: a home card carries the label 'S02E05', or 'Special' for a special")
    void homeCardLabels() {
        String html = get("/");
        List<String> labels = all("<p class=\"episode-tag[^\"]*\">(.*?)</p>", html).stream()
                .map(SiteSupport::text).toList();
        assertThat(labels).containsExactlyElementsOf(EPISODES.subList(0, PAGE_SIZE).stream()
                .map(UC001BrowseEpisodesTest::codeLabel).toList());
    }

    @Test
    @DisplayName("Step 3: the home page leads to the full episode overview")
    void homeLinksToOverview() {
        assertThat(get("/")).contains("href=\"/episodes/\"");
    }

    // ---------------------------------------------------------------- overview

    @Test
    @DisplayName("Step 4, BR-001, BR-002: overview lists all released episodes newest first, three per page")
    void overviewIsNewestFirstThreePerPage() {
        int pages = totalPages();
        List<String> urls = new ArrayList<>();
        for (int page = 1; page <= pages; page++) {
            List<Card> cards = cards(get(pagePath(page)));
            assertThat(cards.size()).as("episodes on page %d of %d", page, pages)
                    .isEqualTo(page < pages ? PAGE_SIZE : EPISODES.size() - PAGE_SIZE * (pages - 1));
            cards.forEach(c -> urls.add(c.url()));
        }
        assertThat(urls).containsExactlyElementsOf(EPISODES.stream().map(Item::path).toList());
    }

    @Test
    @DisplayName("Step 4: an episode that is not released yet (future date or draft) is not listed")
    void unreleasedEpisodesAreNotListed() {
        List<Item> unreleased = SiteSupport.unreleased("episodes");
        for (int page = 1; page <= totalPages(); page++) {
            String html = get(pagePath(page));
            for (Item item : unreleased) {
                assertThat(html).as("page %d must not list %s", page, item.folder()).doesNotContain(item.path());
            }
        }
    }

    @Test
    @DisplayName("Step 4, A4, BR-003: each card has label, title, date, thumbnail, summary, listening platforms")
    void cardContents() {
        for (int page = 1; page <= totalPages(); page++) {
            List<Item> expected = pageItems(page);
            List<Card> cards = cards(get(pagePath(page)));
            for (int i = 0; i < expected.size(); i++) {
                Item item = expected.get(i);
                Card card = cards.get(i);
                assertThat(card.url()).isEqualTo(item.path());
                assertThat(card.title()).as("title of %s", item.folder()).isEqualTo(item.title());
                assertThat(card.date()).as("date of %s", item.folder()).isEqualTo(DUTCH_DATE.format(item.date()));
                assertThat(card.label()).as("label of %s", item.folder()).isEqualTo(cardLabel(item));
                assertThat(card.html).as("thumbnail of %s", item.folder()).contains("<picture>");
                assertThat(SiteSupport.text(first("episode-summary\">(.*?)</div>", card.html)))
                        .as("summary of %s", item.folder()).isNotBlank();
                assertThat(card.html).as("platforms of %s", item.folder()).contains("Beluister via:");
            }
        }
    }

    @Test
    @DisplayName("BR-003: a numbered episode is 'Aflevering N' on cards, a special without special label is 'Special'")
    void episodeLabelOnCards() {
        List<Card> all = allCards();
        for (Item item : EPISODES) {
            Card card = byUrl(all, item.path());
            assertThat(card.label()).as("label of %s", item.folder()).isEqualTo(cardLabel(item));
        }
        assertThat(EPISODES).as("content has a numbered episode and a special").anyMatch(Item::special)
                .anyMatch(i -> !i.special());
    }

    @Test
    @DisplayName("BR-003: a numbered episode is labelled S02E05 style on its own page, a special 'Special'")
    void episodeLabelOnOwnPage() {
        for (Item item : EPISODES) {
            String label = codeLabel(item);
            String html = get(item.path());
            assertThat(SiteSupport.text(first("<p class=\"episode-tag[^\"]*\">(.*?)</p>", html)))
                    .as("label on page of %s", item.folder()).isEqualTo(label);
        }
    }

    @Test
    @DisplayName("Step 5, BR-004: episodes are grouped under a heading per season, specials under their own heading, in newest-first order")
    void groupsPerSeasonAndSpecials() {
        for (int page = 1; page <= totalPages(); page++) {
            List<Card> cards = cards(get(pagePath(page)));
            List<Item> expected = pageItems(page);
            List<String> runs = new java.util.ArrayList<>();
            for (int i = 0; i < cards.size(); i++) {
                Item item = expected.get(i);
                String heading = item.special() ? "Specials" : "Seizoen " + (item.season() == null ? 1 : item.season());
                assertThat(cards.get(i).heading()).as("heading above %s on page %d", item.folder(), page)
                        .isEqualTo(heading);
                if (runs.isEmpty() || !runs.getLast().equals(heading)) {
                    runs.add(heading);
                }
            }
            // One heading per run of the same season or of specials: the order stays newest first (BR-001), so a
            // heading appears again after a special in between, never twice in a row.
            List<String> headings = all("season-divider-label\">(.*?)</span>", get(pagePath(page))).stream()
                    .map(SiteSupport::text).toList();
            assertThat(headings).as("headings on page %d", page).containsExactlyElementsOf(runs);
        }
    }

    @Test
    @DisplayName("Step 4, BR-005: a card shows at most the first three topics of the episode, in order")
    void firstThreeTopics() {
        List<Card> all = allCards();
        for (Item item : EPISODES) {
            assertThat(byUrl(all, item.path()).topicNames()).as("topics of %s", item.folder())
                    .hasSizeLessThanOrEqualTo(3).containsExactlyElementsOf(item.firstThreeTopics());
        }
    }

    @Test
    @DisplayName("A4: a topic on a card leads to the topic page")
    void topicOnCardOpensTopic() {
        Item item = EPISODES.getFirst();
        String topic = item.firstThreeTopics().getFirst();
        String href = "/topics/" + topicKey(topic) + "/";
        assertThat(allCards().stream().filter(c -> c.url().equals(item.path())).findFirst().orElseThrow().html)
                .contains("href=\"" + href + "\"");
        assertThat(SiteSupport.text(first("<h1[^>]*>(.*?)</h1>", get(href)))).isEqualTo(topic);
    }

    @Test
    @DisplayName("A2, BR-006: every configured listening platform is linked, opening in a new window")
    void platformsOnCards() {
        String html = get("/episodes/");
        List<Platform> platforms = SiteSupport.platforms();
        assertThat(platforms).extracting(Platform::key)
                .containsExactly("spotify", "apple", "amazon", "itunes", "deezer", "playerfm", "podcastaddict");
        Matcher block = Pattern.compile("<div class=\"platform-icons\">(.*?)</div>", Pattern.DOTALL).matcher(html);
        assertThat(block.find()).isTrue();
        List<String> links = all("<a href=\"([^\"]+)\" target=\"_blank\" rel=\"noopener noreferrer\"", block.group(1));
        assertThat(links).containsExactlyElementsOf(platforms.stream().map(Platform::url).toList());
    }

    @Test
    @DisplayName("BR-006: the platforms are named Spotify, Apple Podcasts, Amazon Music, iTunes, Deezer, Player FM, Podcast Addict")
    void platformNames() {
        String html = get("/episodes/");
        List<String> names = all("aria-label=\"Beluister op ([^\"]+)\"", html).stream().distinct().toList();
        assertThat(names).containsExactly("Spotify", "Apple Podcasts", "Amazon Music", "iTunes", "Deezer",
                "Player FM", "Podcast Addict");
    }

    // ---------------------------------------------------------------- paging

    @Test
    @DisplayName("Step 6, Step 7: next and previous lead to the page with its number and the total number of pages")
    void paging() {
        int pages = totalPages();
        assertThat(pages).as("content has several pages").isGreaterThan(2);
        for (int page = 1; page <= pages; page++) {
            String html = get(pagePath(page));
            assertThat(SiteSupport.text(first("pagination-info\">(.*?)</span>", html)))
                    .as("page number on page %d", page).isEqualTo(page + " / " + pages);
            if (page > 1) {
                assertThat(html).as("previous on page %d", page).contains("href=\"" + pagePath(page - 1) + "\"");
            } else {
                assertThat(html).as("no previous on first page").doesNotContain("aria-label=\"Vorige pagina\"");
            }
            if (page < pages) {
                assertThat(html).as("next on page %d", page).contains("href=\"" + pagePath(page + 1) + "\"");
            } else {
                assertThat(html).as("no next on last page").doesNotContain("aria-label=\"Volgende pagina\"");
            }
            assertThat(html).contains("Vorige").contains("Volgende");
        }
        when().get(pagePath(pages + 1)).then().statusCode(404);
    }

    // ---------------------------------------------------------------- selecting

    @Test
    @DisplayName("Step 8, Step 9: selecting an episode opens its page")
    void selectedEpisodeOpens() {
        for (Card card : cards(get("/episodes/"))) {
            Item item = EPISODES.stream().filter(i -> i.path().equals(card.url())).findFirst().orElseThrow();
            assertThat(SiteSupport.text(first("<h1[^>]*>(.*?)</h1>", get(card.url()))))
                    .isEqualTo(item.title());
        }
    }

    // ---------------------------------------------------------------- pictures

    @Test
    @DisplayName("BR-007: thumbnails on the home page come as picture with WebP and JPEG sets in several widths, with size")
    void homePictures() {
        assertPictures(get("/"), PAGE_SIZE);
    }

    @Test
    @DisplayName("BR-007: thumbnails in the episode overview come as picture with WebP and JPEG sets in several widths, with size")
    void overviewPictures() {
        assertPictures(get("/episodes/"), PAGE_SIZE);
    }

    private static void assertPictures(String html, int expectedCount) {
        List<String> pictures = all("<picture>(.*?)</picture>", html);
        assertThat(pictures).as("thumbnails").hasSize(expectedCount);
        for (String picture : pictures) {
            String webp = first("<source type=\"image/webp\" srcset=\"([^\"]+)\"", picture);
            String jpg = first("<img [^>]*srcset=\"([^\"]+)\"", picture);
            // The widths themselves are those of UC-007 BR-007.
            assertThat(webp.split(",")).as("WebP widths").hasSizeGreaterThan(1).allMatch(e -> e.matches("\\s*\\S+\\.webp \\d+w\\s*"));
            assertThat(jpg.split(",")).as("JPEG widths").hasSizeGreaterThan(1).allMatch(e -> e.matches("\\s*\\S+\\.jpg \\d+w\\s*"));
            assertThat(picture).as("img with width and height").containsPattern("<img [^>]*width=\"\\d+\"")
                    .containsPattern("<img [^>]*height=\"\\d+\"");
            assertThat(picture).as("sizes on the source and on the img (the browser picks the width)")
                    .containsPattern("<source [^>]*sizes=\"[^\"]+\"").containsPattern("<img [^>]*sizes=\"[^\"]+\"");
            for (String candidate : List.of(webp, jpg)) {
                for (String entry : candidate.split(",")) {
                    String url = entry.trim().split("\\s+")[0];
                    when().get(url).then().statusCode(200);
                }
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private static int totalPages() {
        return (EPISODES.size() + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    private static String pagePath(int page) {
        return page == 1 ? "/episodes/" : "/episodes/page/" + page + "/";
    }

    private static List<Item> pageItems(int page) {
        return EPISODES.subList((page - 1) * PAGE_SIZE, Math.min(EPISODES.size(), page * PAGE_SIZE));
    }

    /** "S02E05" for a numbered episode, "Special" (or its own special label) for a special: own page and home page. */
    private static String codeLabel(Item item) {
        if (item.special()) {
            return item.specialLabel() == null ? "Special" : item.specialLabel();
        }
        return "S%02dE%02d".formatted(item.season() == null ? 1 : item.season(), item.episode());
    }

    /** "Aflevering N" for a numbered episode, "Special" (or its own label) for a special. */
    private static String cardLabel(Item item) {
        if (item.special()) {
            return item.specialLabel() == null ? "Special" : item.specialLabel();
        }
        return "Aflevering " + item.episode();
    }

    private static List<Card> allCards() {
        List<Card> cards = new ArrayList<>();
        for (int page = 1; page <= totalPages(); page++) {
            cards.addAll(cards(get(pagePath(page))));
        }
        return cards;
    }

    private static Card byUrl(List<Card> cards, String url) {
        return cards.stream().filter(c -> c.url().equals(url)).findFirst()
                .orElseThrow(() -> new AssertionError("no card for " + url));
    }

    /** The cards of an overview page in document order, each with the heading above it. */
    private static List<Card> cards(String html) {
        Matcher m = Pattern.compile(
                "season-divider-label\">(.*?)</span>|<article class=\"episode-card\">(.*?)</article>", Pattern.DOTALL)
                .matcher(html);
        List<Card> cards = new ArrayList<>();
        String heading = null;
        while (m.find()) {
            if (m.group(1) != null) {
                heading = SiteSupport.text(m.group(1));
            } else {
                cards.add(new Card(heading, m.group(2)));
            }
        }
        return cards;
    }

}
