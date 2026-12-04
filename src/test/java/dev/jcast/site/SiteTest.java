package dev.jcast.site;

import io.quarkiverse.roq.frontmatter.runtime.model.Page;
import io.quarkiverse.roq.frontmatter.runtime.model.Site;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import io.vertx.core.json.JsonObject;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import com.luciad.imageio.webp.WebPImageReaderSpi;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

/** Generates the whole site once (any template error fails the build) and checks it as it is served. */
@QuarkusTest
@RoqAndRoll
class SiteTest {

    private static final Path CONTENT = Path.of("content");

    @Inject
    Site site;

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
            assertThat(m.find() ? m.group(1).trim() : null)
                    .as("content/blog/%s/index.md needs slug: \"%s\" to keep its address", folder, folder)
                    .isEqualTo(folder);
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
        JsonObject episode = podcastEpisode("/episodes/s01e01-professional-developer-what/");
        assertThat(episode.getString("name")).isNotBlank();
        assertThat(episode.getString("image")).as("legacy image address")
                .isEqualTo("https://jcast.dev/images/thumbnails/s01e01.webp");
        assertThat(roles(episode)).extracting(Role::name).containsOnly(JsonLd.HOST);
    }

    @Test
    void guestIsTaggedAsGuest() {
        JsonObject episode = podcastEpisode(
                "/episodes/s02e01-van-commodore-64-tot-java-champion-code-begrijpelijk-maken/");
        assertThat(roles(episode)).contains(
                new Role(JsonLd.GUEST, "Frank Delporte"),
                new Role(JsonLd.HOST, "Oumaima Zerouali"),
                new Role(JsonLd.HOST, "Viktor Van Steenweghen"),
                new Role(JsonLd.HOST, "Maarten Casteels"));
    }

    /** Roq dates a page without a date at the build; the sitemap must say when the page really changed. */
    @Test
    void sitemapDatesComeFromTheHistoryNotTheBuild() throws IOException, InterruptedException {
        String sitemap = when().get("/sitemap.xml").then().statusCode(200).extract().asString();
        List<String> urls = Pattern.compile("<url>.*?</url>", Pattern.DOTALL).matcher(sitemap).results()
                .map(MatchResult::group).toList();
        assertThat(urls).isNotEmpty().allSatisfy(url -> assertThat(url).contains("<lastmod>"));

        Process git = new ProcessBuilder("git", "log", "-1", "--format=%aI").start();
        String head = new String(git.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        git.waitFor();
        ZonedDateTime newestCommit = head.isEmpty() ? ZonedDateTime.now() : ZonedDateTime.parse(head);
        // A post that came due today is dated after the newest commit; the build time is later than both.
        ZonedDateTime newestPage = Stream.of(Content.EPISODES, Content.BLOG)
                .flatMap(c -> Content.newestFirst(site, c).stream()).map(Page::date)
                .max(ZonedDateTime::compareTo).orElse(newestCommit);
        ZonedDateTime latest = newestCommit.isAfter(newestPage) ? newestCommit : newestPage;
        assertThat(Pattern.compile("<lastmod>([^<]+)</lastmod>").matcher(sitemap).results()
                .map(m -> ZonedDateTime.parse(m.group(1))).toList())
                .as("no page dated after the newest commit or page, as the build time would be")
                .allSatisfy(date -> assertThat(date).isBeforeOrEqualTo(latest));
    }

    /** A person's role on an episode, as the structured data names it. */
    private record Role(String name, String person) {
    }

    private static List<Role> roles(JsonObject episode) {
        return episode.getJsonArray("actor").stream().map(JsonObject.class::cast)
                .map(r -> new Role(r.getString("roleName"), r.getJsonObject("actor").getString("name")))
                .toList();
    }

    /** The PodcastEpisode node of the page's JSON-LD graph. */
    private static JsonObject podcastEpisode(String path) {
        String html = when().get(path).then().statusCode(200).extract().asString();
        Matcher m = Pattern.compile("<script type=\"application/ld\\+json\">(.*?)</script>", Pattern.DOTALL)
                .matcher(html);
        assertThat(m.find()).as("JSON-LD on %s", path).isTrue();
        JsonObject ld = new JsonObject(m.group(1).replace("<\\/", "</"));
        return ld.getJsonArray("@graph").stream().map(JsonObject.class::cast)
                .filter(node -> "PodcastEpisode".equals(node.getString("@type")))
                .findFirst().orElseThrow(() -> new AssertionError("no PodcastEpisode on " + path));
    }

    @Test
    void socialImageUsesBundleFile() {
        when().get("/episodes/s01e01-professional-developer-what/").then().statusCode(200).body(containsString(
                "og:image\" content=\"https://jcast.dev/episodes/s01e01-professional-developer-what/social.png\""));
    }

    /** Like Hugo before: every thumbnail and portrait comes in three widths, as WebP and as JPEG. */
    @Test
    void imagesComeInSeveralWidths() {
        String episode = "/episodes/s01e01-professional-developer-what/";
        when().get(episode).then().statusCode(200)
                .body(containsString("<source type=\"image/webp\" srcset=\"" + episode + "thumbnail-320w.webp 320w, "
                        + episode + "thumbnail-640w.webp 640w, " + episode + "thumbnail-1024w.webp 1024w\""))
                .body(containsString("src=\"" + episode + "thumbnail-640w.jpg\""));
        when().get("/blog/2026-05-08-genereren-van-afbeeldingen/").then().statusCode(200)
                .body(containsString("srcset=\"/images/avatars/maarten-avatar-96w.webp 96w"));

        assertThat(variant(episode + "thumbnail-320w.webp", "image/webp")).isEqualTo(new Pictures.Size(320, 320));
        assertThat(variant(episode + "thumbnail-1024w.jpg", "image/jpeg")).isEqualTo(new Pictures.Size(1024, 1024));
        assertThat(variant("/images/avatars/maarten-avatar-96w.webp", "image/webp")).isEqualTo(new Pictures.Size(96, 96));
        // The text of an article uses page.picture('name').
        when().get("/blog/2026-01-25-jcast-merch/").then()
                .body(containsString("srcset=\"/blog/2026-01-25-jcast-merch/full_color-320w.webp 320w"));
    }

    /** Only the widths the site offers, of images that exist: anything else is not a page of the site. */
    @Test
    void unknownImageVariantsAreNotFound() {
        String episode = "/episodes/s01e01-professional-developer-what/";
        when().get(episode + "thumbnail-500w.webp").then().statusCode(404);
        when().get(episode + "nothing-320w.webp").then().statusCode(404);
        when().get("/episodes/no-such-episode/thumbnail-320w.webp").then().statusCode(404);
    }

    private static Pictures.Size variant(String path, String contentType) {
        byte[] bytes = when().get(path).then().statusCode(200).contentType(contentType).extract().asByteArray();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader = contentType.equals("image/webp") ? new WebPImageReaderSpi().createReaderInstance(null)
                    : ImageIO.getImageReadersByFormatName("jpeg").next();
            reader.setInput(in);
            return new Pictures.Size(reader.getWidth(0), reader.getHeight(0));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
