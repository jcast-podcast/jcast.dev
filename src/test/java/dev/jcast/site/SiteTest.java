package dev.jcast.site;

import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.when;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import io.vertx.core.json.JsonObject;

/** Generates the whole site once (any template error fails the build) and checks it as it is served. */
@QuarkusTest
@RoqAndRoll
class SiteTest {

    private static final Path CONTENT = Path.of("content");

    @Test
    void homeShowsLatestEpisodes() {
        when().get("/").then().statusCode(200)
                .body(containsString("<title>JCast - De Nederlandstalige developer podcast"))
                .body(containsString("Laatste Aflevering"))
                .body(containsString("home-episode-card"));
    }

    /** Every episode keeps its address; one dated after today waits on its branch and is not published yet. */
    @Test
    void everyEpisodeKeepsItsAddress() throws IOException {
        for (String folder : bundles("episodes")) {
            when().get("/episodes/" + folder.toLowerCase(Locale.ROOT) + "/").then()
                    .statusCode(released("episodes", folder) ? 200 : 404);
        }
    }

    @Test
    void everyBlogPostKeepsItsAddress() throws IOException {
        for (String folder : bundles("blog")) {
            when().get("/blog/" + folder + "/").then().statusCode(released("blog", folder) ? 200 : 404);
        }
    }

    @Test
    void blogSlugMatchesFolder() throws IOException {
        Pattern slug = Pattern.compile("(?m)^slug:\\s*\"?([^\"\\n]+)\"?\\s*$");
        for (String folder : bundles("blog")) {
            String index = Files.readString(CONTENT.resolve("blog").resolve(folder).resolve("index.md"));
            Matcher m = slug.matcher(index);
            assertEquals(folder, m.find() ? m.group(1).trim() : null,
                    "content/blog/" + folder + "/index.md needs slug: \"" + folder + "\" to keep its address");
        }
    }

    @Test
    void everyTopicInContentHasAPage() throws IOException {
        Pattern topics = Pattern.compile("(?m)^topics:[ \\t]*\\n((?:[ \\t]+-[ \\t].*\\n)+)");
        for (String section : List.of("episodes", "blog")) {
            for (String folder : bundles(section)) {
                String index = Files.readString(CONTENT.resolve(section).resolve(folder).resolve("index.md"));
                Matcher m = topics.matcher(index.split("(?m)^---\\s*$")[1] + "\n");
                if (!m.find()) {
                    continue;
                }
                for (String line : m.group(1).split("\\n")) {
                    String name = line.replaceFirst("^[ \\t]+-[ \\t]*", "").replace("\"", "").trim();
                    when().get("/topics/" + Content.topicKey(name) + "/").then()
                            .statusCode(200).body(containsString(name));
                }
            }
        }
    }

    @Test
    void episodePageShowsBadgeGuestPlayerAndComments() {
        when().get("/episodes/s02e07-audit-trails-ai-en-avocados-een-babbel-over-gereguleerde-software/").then()
                .statusCode(200)
                .body(containsString("S02E07"))
                .body(containsString("2 november 2026"))
                .body(containsString("Gast: Benjamin Claes"))
                .body(containsString("https://share.transistor.fm/e/f27f94fe"))
                .body(containsString("giscus.app/client.js"))
                .body(containsString("Verder lezen of luisteren"));
    }

    @Test
    void specialIsLabelledSpecial() {
        when().get("/episodes/s02e20-quarkus-ai-en-waarom-java-nog-lang-niet-klaar-is/").then().statusCode(200)
                .body(containsString("episode-tag--special"));
    }

    @Test
    void episodeStructuredDataIsValid() {
        String html = when().get("/episodes/s01e01-professional-developer-what/").then().statusCode(200)
                .extract().asString();
        Matcher m = Pattern.compile("<script type=\"application/ld\\+json\">(.*?)</script>", Pattern.DOTALL)
                .matcher(html);
        assertFalse(!m.find(), "JSON-LD missing");
        JsonObject ld = new JsonObject(m.group(1).replace("<\\/", "</"));
        String graph = ld.getJsonArray("@graph").encode();
        assertFalse(!graph.contains("\"PodcastEpisode\""), graph);
        assertFalse(!graph.contains("https://jcast.dev/images/thumbnails/s01e01.webp"), "legacy image address");
    }

    @Test
    void socialImageUsesBundleFile() {
        when().get("/episodes/s01e01-professional-developer-what/").then().statusCode(200).body(containsString(
                "og:image\" content=\"https://jcast.dev/episodes/s01e01-professional-developer-what/social.png\""));
    }

    @Test
    void blogPostShowsAuthorAndReadingTime() {
        when().get("/blog/2026-06-03-jcast-studio/").then().statusCode(200)
                .body(containsString("Auteur: "));
        when().get("/blog/").then().statusCode(200).body(containsString("min lezen"));
    }

    @Test
    void sourceFilesAreNeverPublished() {
        String episode = "/episodes/s02e20-quarkus-ai-en-waarom-java-nog-lang-niet-klaar-is/";
        for (String file : List.of("source.mp3", "transcript.json", "transcript.txt", "thumbnail-3000.png",
                "instagram.png", "background.png")) {
            given().get(episode + file).then().statusCode(404);
        }
    }

    @Test
    void feedsAndSitemapExist() {
        when().get("/index.xml").then().statusCode(200).body(containsString("<rss"));
        when().get("/episodes/index.xml").then().statusCode(200).body(containsString("<item>"));
        when().get("/blog/index.xml").then().statusCode(200).body(containsString("<item>"));
        when().get("/sitemap.xml").then().statusCode(200).body(containsString("/episodes/s01e01-professional-developer-what/"))
                .body(not(containsString("index.xml")));
    }

    @Test
    void aboutPageListsTheCrew() {
        when().get("/about/").then().statusCode(200)
                .body(containsString("De JCrew"))
                .body(containsString("Maarten Casteels"))
                .body(containsString("Oumaima Zerouali"))
                .body(containsString("Viktor Van Steenweghen"));
    }

    @Test
    void notFoundPageExists() {
        when().get("/404.html").then().statusCode(200).body(containsString("Deze route bestaat niet"));
    }

    /** Whether the page's front matter date is today or earlier, in the site's time zone. */
    private static boolean released(String section, String folder) throws IOException {
        String index = Files.readString(CONTENT.resolve(section).resolve(folder).resolve("index.md"));
        Matcher date = Pattern.compile("(?m)^date:\\s*\"?(\\d{4}-\\d{2}-\\d{2})").matcher(index);
        return !date.find() || !LocalDate.parse(date.group(1)).isAfter(LocalDate.now(ZoneId.of("Europe/Brussels")));
    }

    private static List<String> bundles(String section) throws IOException {
        try (Stream<Path> dirs = Files.list(CONTENT.resolve(section))) {
            return dirs.filter(d -> Files.exists(d.resolve("index.md"))).map(d -> d.getFileName().toString())
                    .sorted().toList();
        }
    }
}
