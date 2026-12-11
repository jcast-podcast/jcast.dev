package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import dev.jcast.site.SiteSupport.Item;
import dev.jcast.site.SiteSupport.PersonCard;
import dev.jcast.site.SiteSupport.Related;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-003: the blog overview and the article page, checked against the content files and the use case. */
@QuarkusTest
@RoqAndRoll(port = 18203) // its own port, see RoqServerReady
@Tag("UC-003")
@DisplayName("UC-003 Read Blog Article")
class UC003ReadBlogArticleTest {

    private static final String MERCH = "2026-01-25-jcast-merch";
    private static final String WITHOUT_SUMMARY = "2026-05-08-genereren-van-afbeeldingen";
    private static final int PAGE_SIZE = 3;

    private final List<Item> articles = released("blog");

    /** The cards of one overview page, in the order shown. */
    private record Card(String href, String date, String isoDate, String title, String picture, String summary,
                         String readingTime, List<String> topics) {
    }

    private static List<Card> cardsOn(String path) {
        List<Card> cards = new ArrayList<>();
        for (String card : allMatches(get(path), "(?s)<article class=\"episode-card\">.*?</article>")) {
            cards.add(new Card(
                    firstMatch(card, "<h3 class=\"episode-title-list\">\\s*<a href=\"([^\"]+)\""),
                    text(firstMatch(card, "(?s)<time [^>]*>(.*?)</time>")),
                    firstMatch(card, "<time datetime=\"([^\"]+)\""),
                    text(firstMatch(card, "(?s)<h3 class=\"episode-title-list\">(.*?)</h3>")),
                    firstMatch(card, "(?s)<picture>.*?</picture>"),
                    text(firstMatch(card, "(?s)<div class=\"episode-summary\">(.*?)</div>")),
                    text(firstMatch(card, "(?s)<span class=\"reading-time\"[^>]*>(.*?)</span>")),
                    allMatches(card, "(?s)<a class=\"topic-pill\" [^>]*>(.*?)</a>").stream().map(SiteSupport::text).toList()));
        }
        return cards;
    }

    private List<Card> allCards() {
        List<Card> cards = new ArrayList<>();
        int pages = (articles.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        for (int page = 1; page <= pages; page++) {
            cards.addAll(cardsOn(page == 1 ? "/blog/" : "/blog/page/" + page + "/"));
        }
        return cards;
    }

    private Card cardOf(Item article) {
        return allCards().stream().filter(c -> c.href().equals(article.path())).findFirst().orElseThrow();
    }

    /** The text of the article as shown: from the start of its body up to the related section. */
    private static String articleText(String html) {
        int start = html.indexOf("<div class=\"episode-body\">");
        int end = html.indexOf("<section class=\"related-content\"");
        return text(html.substring(start, end > start ? end : html.indexOf("</article>", start)));
    }

    @Test
    @DisplayName("Step 2, BR-003: the overview lists the articles newest first, three per page")
    void overviewListsNewestFirstThreePerPage() {
        List<String> expected = articles.stream().map(Item::path).toList();
        List<String> shown = new ArrayList<>();
        int pages = (expected.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        assertThat(pages).as("pages needed for %d articles", expected.size()).isGreaterThan(1);
        for (int page = 1; page <= pages; page++) {
            List<String> onPage = cardsOn(page == 1 ? "/blog/" : "/blog/page/" + page + "/").stream()
                    .map(Card::href).toList();
            assertThat(onPage).as("articles on page %d", page)
                    .containsExactlyElementsOf(expected.subList((page - 1) * PAGE_SIZE,
                            Math.min(expected.size(), page * PAGE_SIZE)));
            shown.addAll(onPage);
        }
        assertThat(shown).containsExactlyElementsOf(expected);
        when().get("/blog/page/" + (pages + 1) + "/").then().statusCode(404);
    }

    @Test
    @DisplayName("Step 2: each card shows publication date in Dutch, title and a link to the article")
    void cardShowsDateAndTitle() {
        for (Item article : articles) {
            Card card = cardOf(article);
            assertThat(card.date()).as("date of %s", article.folder()).isEqualTo(dutchDate(article.date()));
            assertThat(card.isoDate()).isEqualTo(article.date().toString());
            assertThat(card.title()).as("title of %s", article.folder()).isEqualTo(article.title());
        }
    }

    @Test
    @DisplayName("Step 2: each card shows the article image as a picture with WebP and JPEG (UC-001 BR-007)")
    void cardShowsTheImage() {
        for (Item article : articles) {
            assertThat(cardOf(article).picture()).as("image of %s", article.folder())
                    .isNotNull().contains("<source type=\"image/webp\"", ".jpg ");
        }
    }

    @Test
    @DisplayName("Step 2: each card shows the article's own summary, cut at 250 characters at a word boundary")
    void cardShowsTheOwnSummary() {
        List<Item> withSummary = articles.stream().filter(a -> a.text("summary") != null).toList();
        assertThat(withSummary).isNotEmpty();
        for (Item article : withSummary) {
            assertThat(cardOf(article).summary()).as("summary of %s", article.folder())
                    .isEqualTo(cutAt250(normalized(article.text("summary"))));
        }
    }

    @Test
    @DisplayName("Step 2: a summary of at most 250 characters stays whole, a longer one is cut at the last word that fits")
    void summaryIsCutAt250CharactersAtAWordBoundary() {
        String fits = "woord ".repeat(41) + "eind"; // 250 characters
        assertThat(cutAt250(fits)).isEqualTo(fits);
        String tooLong = "woord ".repeat(41) + "einde"; // 251 characters
        assertThat(cutAt250(tooLong)).isEqualTo("woord ".repeat(41).strip() + "...");
    }

    /** UC-003 step 2, written from the specification: longer than 250 characters is cut at a word boundary + "...". */
    private static String cutAt250(String summary) {
        if (summary.length() <= 250) {
            return summary;
        }
        String start = summary.substring(0, 251);
        return start.substring(0, start.lastIndexOf(' ')).strip() + "...";
    }

    @Test
    @DisplayName("A1: an article without summary shows the start of its text, cut at 250 characters")
    void articleWithoutSummaryShowsTheStartOfTheText() {
        List<Item> withoutSummary = articles.stream().filter(a -> a.text("summary") == null).toList();
        assertThat(withoutSummary).as("articles without summary in the content").isNotEmpty();
        for (Item article : withoutSummary) {
            String full = articleText(get(article.path()));
            String shown = cardOf(article).summary();
            assertThat(full.length()).as("article %s is longer than 250 characters", article.folder()).isGreaterThan(250);
            assertThat(shown).as("summary of %s ends where it was cut", article.folder()).endsWith("...");
            String start = shown.substring(0, shown.length() - 3);
            assertThat(full).as("summary of %s is the start of the text", article.folder()).startsWith(start);
            assertThat(start.length()).as("summary of %s is cut at 250 characters", article.folder())
                    .isLessThanOrEqualTo(250);
            assertThat(start.split(" ")).as("summary of %s is at most its first 70 words", article.folder())
                    .hasSizeLessThanOrEqualTo(70);
            String nextWord = full.substring(start.length()).strip().split(" ")[0];
            assertThat(start.length() + 1 + nextWord.length())
                    .as("summary of %s is cut where the next word would pass 250 characters", article.folder())
                    .isGreaterThan(250);
        }
    }

    @Test
    @DisplayName("BR-001: reading time is the word count divided by 200, rounded up, in minutes")
    void readingTimeIsWordsDividedBy200RoundedUp() {
        for (Item article : articles) {
            int words = articleText(get(article.path())).split(" ").length;
            int minutes = (int) Math.ceil(words / 200.0);
            assertThat(cardOf(article).readingTime()).as("reading time of %s (%d words)", article.folder(), words)
                    .isEqualTo(minutes + " min lezen");
        }
    }

    @Test
    @DisplayName("Step 2: each card shows up to three topics, the first three of the article")
    void cardShowsUpToThreeTopics() {
        for (Item article : articles) {
            assertThat(cardOf(article).topics()).as("topics of %s", article.folder())
                    .containsExactlyElementsOf(article.firstThreeTopics());
        }
    }

    @Test
    @DisplayName("Step 4: shows title, publication date in Dutch and up to three topics")
    void articleShowsTitleDateAndTopics() {
        for (Item article : articles) {
            String html = get(article.path());
            assertThat(text(firstMatch(html, "(?s)<h1 class=\"episode-title\">(.*?)</h1>"))).isEqualTo(article.title());
            assertThat(text(firstMatch(html, "(?s)<time [^>]*class=\"episode-date\">(.*?)</time>")))
                    .as("date of %s", article.folder()).isEqualTo(dutchDate(article.date()));
            String topics = firstMatch(html, "(?s)<section class=\"content-topics\".*?</section>");
            assertThat(allMatches(topics, "(?s)<a class=\"topic-pill\" [^>]*>(.*?)</a>").stream().map(SiteSupport::text))
                    .as("topics of %s", article.folder()).containsExactlyElementsOf(article.firstThreeTopics());
        }
    }

    @Test
    @DisplayName("Step 4: shows the article image as a picture with WebP and JPEG, with width and height (UC-001 BR-007)")
    void articleShowsTheImage() {
        for (Item article : articles) {
            String container = firstMatch(get(article.path()),
                    "(?s)<div class=\"episode-thumbnail-container\">(.*?)</div>");
            assertThat(container).as("image of %s", article.folder()).isNotNull()
                    .contains("<picture>", "<source type=\"image/webp\"", ".jpg ")
                    .containsPattern("width=\"\\d+\" height=\"\\d+\"");
        }
    }

    @Test
    @DisplayName("Step 5: shows each author with portrait, name, short bio and socials")
    void showsEachAuthor() {
        List<Item> withAuthors = articles.stream().filter(a -> !a.authorIds().isEmpty()).toList();
        assertThat(withAuthors).isNotEmpty();
        for (Item article : withAuthors) {
            List<PersonCard> cards = personCards(get(article.path()));
            assertThat(cards).as("authors of %s", article.folder()).hasSize(article.authorIds().size());
            for (int i = 0; i < cards.size(); i++) {
                JsonNode author = person(article.authorIds().get(i));
                String name = author.get("name").asText();
                PersonCard card = cards.get(i);
                assertThat(card.heading()).isEqualTo("Auteur: " + name);
                assertThat(card.description()).as("bio of %s", name).isEqualTo(normalized(author.get("bio").asText()));
                String stem = stem(author.get("image").asText());
                assertThat(card.picture()).as("portrait of %s", name)
                        .contains("<source type=\"image/webp\" srcset=\"" + stem + "-")
                        .contains(stem + "-");
                List<String> socials = new ArrayList<>();
                author.path("socials").forEach(url -> socials.add(url.asText()));
                assertThat(card.socialLinks()).as("socials of %s", name).containsExactlyInAnyOrderElementsOf(socials);
            }
        }
    }

    @Test
    @DisplayName("Step 5: an article with two authors shows both, in the order of the article")
    void showsAllAuthorsInOrder() {
        Item twoAuthors = articles.stream().filter(a -> a.authorIds().size() > 1).findFirst().orElseThrow();
        assertThat(personCards(get(twoAuthors.path())).stream().map(PersonCard::heading).toList())
                .containsExactlyElementsOf(twoAuthors.authorIds().stream()
                        .map(id -> "Auteur: " + person(id).get("name").asText()).toList());
    }

    @Test
    @DisplayName("Step 6: the images in the text are pictures (UC-001 BR-007); an SVG is shown as it is")
    void imagesInTheTextArePictures() {
        String html = get("/blog/" + MERCH + "/");
        String text = html.substring(html.indexOf("<div class=\"episode-body\">"));
        String base = "/blog/" + MERCH + "/";
        for (String png : List.of("full_color", "merch_draft_1", "merch_draft_2", "overview_figma_file")) {
            assertThat(text).as("picture of %s.png", png)
                    .contains("<source type=\"image/webp\" srcset=\"" + base + png + "-")
                    .contains("srcset=\"" + base + png + "-");
        }
        for (String svg : List.of("first_variant", "second_variant")) {
            assertThat(text).as("%s.svg is shown as it is", svg).contains("src=\"" + base + svg + ".svg\"")
                    .doesNotContain(svg + "-");
        }
    }

    @Test
    @DisplayName("Step 8, UC-002 BR-001..003, BR-002: related episodes and articles are those the rules select, in order")
    void relatedContentFollowsTheRules() {
        Map<String, Item> byPath = byPath();
        for (Item article : articles) {
            Related expected = related(article);
            Related shown = shownRelated(get(article.path()), byPath);
            assertThat(shown.episodes()).as("related episodes of %s", article.folder())
                    .containsExactlyElementsOf(expected.episodes());
            assertThat(shown.posts()).as("related articles of %s", article.folder())
                    .containsExactlyElementsOf(expected.posts());
        }
    }

    @Test
    @DisplayName("BR-002: an episode sharing one topic is related to an article, an article needs two")
    void episodeNeedsOneSharedTopicArticleNeedsTwo() {
        // 2026-01-11 has Tooling, Podcasting, Community: S02E05 shares only Tooling and is related to the article...
        Item article = item("blog", "2026-01-11-ontstaan-van-jcast-dev");
        Item episode = item("episodes", "s02e05-aws-is-lego-azure-is-playmobil");
        assertThat(episode.firstThreeTopics()).filteredOn(article.firstThreeTopics()::contains).hasSize(1);
        String html = get(article.path());
        assertThat(html).contains("<a href=\"" + episode.path() + "\"");
        // ...while the article 2026-05-08 (AI, Design, Tooling) shares only Tooling and is not related as article.
        Item oneTopic = item("blog", WITHOUT_SUMMARY);
        assertThat(oneTopic.firstThreeTopics()).filteredOn(article.firstThreeTopics()::contains).hasSize(1);
        assertThat(html).doesNotContain("<a href=\"" + oneTopic.path() + "\"");
    }

    @Test
    @DisplayName("BR-004: without description, the article's own summary is the description for search engines and social media")
    void ownSummaryIsTheDescriptionWhenThereIsNone() {
        for (Item article : articles.stream().filter(a -> a.text("summary") != null).toList()) {
            assertThat(article.text("description")).as("%s has no description of its own", article.folder()).isNull();
            String html = get(article.path());
            String expected = cutAt250(normalized(article.text("summary")));
            assertThat(unescape(firstMatch(html, "<meta name=\"description\" content=\"([^\"]*)\"")))
                    .as("description of %s", article.folder()).isEqualTo(expected);
            assertThat(unescape(firstMatch(html, "<meta property=\"og:description\" content=\"([^\"]*)\"")))
                    .as("social description of %s", article.folder()).isEqualTo(expected);
        }
    }

    @Test
    @DisplayName("BR-004 with A1: without description and own summary, the summary shown on the overview is the description")
    void shownSummaryIsTheDescriptionWhenThereIsNoOwnSummary() {
        for (Item article : articles.stream().filter(a -> a.text("summary") == null).toList()) {
            assertThat(article.text("description")).as("%s has no description of its own", article.folder()).isNull();
            String html = get(article.path());
            String expected = cardOf(article).summary();
            assertThat(unescape(firstMatch(html, "<meta name=\"description\" content=\"([^\"]*)\"")))
                    .as("description of %s", article.folder()).isEqualTo(expected);
            assertThat(unescape(firstMatch(html, "<meta property=\"og:description\" content=\"([^\"]*)\"")))
                    .as("social description of %s", article.folder()).isEqualTo(expected);
        }
    }

    @Test
    @DisplayName("Step 3: an article link of the overview opens the article")
    void overviewLinkOpensTheArticle() {
        for (Card card : allCards()) {
            String html = get(card.href());
            assertThat(text(firstMatch(html, "(?s)<h1 class=\"episode-title\">(.*?)</h1>"))).isEqualTo(card.title());
        }
    }
}
