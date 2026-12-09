package dev.jcast.site;

import dev.jcast.site.SiteSupport.Item;
import dev.jcast.site.SiteSupport.Size;
import io.quarkiverse.roq.frontmatter.runtime.model.Page;
import io.quarkiverse.roq.frontmatter.runtime.model.Site;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/** The rules of UC-007 that show in the generated site: BR-001, BR-002, BR-007 and BR-009. */
@QuarkusTest
@RoqAndRoll(port = 18207) // its own port, see RoqServerReady
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the site")
class UC007PublishContentTest {

    private static final Path CONTENT = Path.of("content");
    private static final String SITE = "https://jcast.dev";
    private static final List<String> SOURCE_FILES = List.of("source.mp3", "transcript.json", "transcript.txt",
            "thumbnail-3000.png", "thumbnail-3000.webp", "instagram.png", "instagram-caption.txt", "background.png",
            ".DS_Store");

    @Inject
    Site site;

    @Test
    @DisplayName("Step 5, A1: every episode and article renders and keeps its address; one dated after today or a draft is left out")
    void everyEpisodeAndArticleKeepsItsAddress() {
        for (String section : List.of("episodes", "blog")) {
            for (Item item : all(section)) {
                when().get(item.path()).then().statusCode(item.released() ? 200 : 404);
            }
        }
    }

    @Test
    @DisplayName("Step 5, BR-012: every alias of a released episode or article leads to the page's address")
    void everyAliasLeadsToItsPage() {
        for (String section : List.of("episodes", "blog")) {
            for (Item item : released(section)) {
                for (String alias : item.aliases()) {
                    assertThat(get(alias.endsWith("/") ? alias : alias + "/"))
                            .as("alias %s of content/%s/%s", alias, section, item.folder())
                            .contains("<meta http-equiv=\"refresh\" content=\"0; url=https://jcast.dev" + item.path()
                                    + "\">");
                }
            }
        }
    }

    @Test
    @DisplayName("Step 5: an article keeps its address because its slug is its folder name")
    void blogSlugMatchesFolder() {
        for (Item article : all("blog")) {
            assertThat(article.text("slug"))
                    .as("content/blog/%s/index.md needs slug: \"%s\" to keep its address", article.folder(),
                            article.folder())
                    .isEqualTo(article.folder());
        }
    }

    @Test
    @DisplayName("BR-001: a source file kept in the bundle of any released episode is not published")
    void sourceFilesOfEveryEpisodeAreNotPublished() {
        int checked = 0;
        for (Item episode : released("episodes")) {
            for (String file : SOURCE_FILES) {
                if (Files.exists(CONTENT.resolve("episodes").resolve(episode.folder()).resolve(file))) {
                    given().get(episode.path() + file).then().statusCode(404);
                    checked++;
                }
            }
        }
        assertThat(checked).as("source files in the episode bundles").isPositive();
    }

    @Test
    @DisplayName("BR-001: the files that are not source files of an episode are still published")
    void otherBundleFilesArePublished() {
        when().get("/episodes/s02-special-quarkus-ai-en-waarom-java-nog-lang-niet-klaar-is/social.png").then()
                .statusCode(200);
    }

    @Test
    @DisplayName("BR-002: the thumbnail of every episode and the image of every article answer at their earlier address")
    void legacyImageAddressesAnswer(@TempDir Path build) throws Exception {
        // The earlier addresses are written to the build by scripts/export-legacy-images.sh; the rule is that the
        // address each page names in its front matter ends up in the build.
        ScriptRunner.Result result = ScriptRunner.run(Path.of(".").toAbsolutePath(),
                Map.of("OUTPUT_DIR", build.toString()),
                List.of("sh", ScriptRunner.SCRIPTS.resolve("export-legacy-images.sh").toString()));
        assertThat(result.exitCode()).as(result.err()).isZero();
        List<String> addresses = new ArrayList<>();
        for (String section : List.of("episodes", "blog")) {
            String key = section.equals("episodes") ? "thumbnail" : "image";
            for (Item item : all(section)) {
                String address = item.text(key);
                if (address != null && address.startsWith("/images/")) {
                    addresses.add(address);
                }
            }
        }
        assertThat(addresses).as("pages with a legacy image address").isNotEmpty();
        for (String address : addresses) {
            assertThat(build.resolve(address.substring(1))).as("legacy image %s", address).isRegularFile();
        }
        assertThat(build.resolve("images/thumbnails/s01e01.webp")).isRegularFile();
    }

    @Test
    @DisplayName("BR-007: a thumbnail is published in 320, 640 and 1024 pixels wide, as WebP and as JPEG")
    void thumbnailWidths() {
        String episode = "/episodes/s01e01-professional-developer-what/";
        String html = get(episode);
        assertThat(html).contains("<source type=\"image/webp\" srcset=\"" + webpSet(episode + "thumbnail", 320, 640, 1024) + "\"",
                "srcset=\"" + jpgSet(episode + "thumbnail", 320, 640, 1024) + "\"",
                "src=\"" + episode + "thumbnail-640w.jpg\"");
        for (int width : List.of(320, 640, 1024)) {
            assertThat(size(episode + "thumbnail-" + width + "w.webp", "image/webp")).isEqualTo(new Size(width, width));
            assertThat(size(episode + "thumbnail-" + width + "w.jpg", "image/jpeg")).isEqualTo(new Size(width, width));
        }
    }

    @Test
    @DisplayName("BR-007: the image of an article is published in 320, 640 and 1024 pixels wide, as WebP and as JPEG")
    void articleImageWidths() {
        String article = "/blog/2026-06-03-jcast-studio/";
        assertThat(get(article)).contains("<source type=\"image/webp\" srcset=\"" + webpSet(article + "thumbnail", 320, 640, 1024) + "\"",
                "srcset=\"" + jpgSet(article + "thumbnail", 320, 640, 1024) + "\"");
        for (int width : List.of(320, 640, 1024)) {
            assertThat(size(article + "thumbnail-" + width + "w.webp", "image/webp").width()).isEqualTo(width);
            assertThat(size(article + "thumbnail-" + width + "w.jpg", "image/jpeg").width()).isEqualTo(width);
        }
    }

    @Test
    @DisplayName("BR-007: a portrait is published in 96, 192 and 320 pixels wide, as WebP and as JPEG")
    void portraitWidths() {
        assertThat(get("/blog/2026-05-08-genereren-van-afbeeldingen/")).contains(
                "<source type=\"image/webp\" srcset=\"" + webpSet("/images/avatars/maarten-casteels-avatar", 96, 192, 320) + "\"",
                "srcset=\"" + jpgSet("/images/avatars/maarten-casteels-avatar", 96, 192, 320) + "\"");
        for (int width : List.of(96, 192, 320)) {
            assertThat(size("/images/avatars/maarten-casteels-avatar-" + width + "w.webp", "image/webp"))
                    .isEqualTo(new Size(width, width));
            assertThat(size("/images/avatars/maarten-casteels-avatar-" + width + "w.jpg", "image/jpeg").width())
                    .isEqualTo(width);
        }
    }

    @Test
    @DisplayName("BR-007: the images in the text of an article are published in 320, 640 and 1024 pixels wide")
    void imagesInTheTextOfAnArticleWidths() {
        String article = "/blog/2026-01-25-jcast-merch/";
        assertThat(get(article)).contains("srcset=\"" + article + "full_color-320w.webp 320w, " + article
                + "full_color-640w.webp 640w, " + article + "full_color-1024w.webp 1024w\"");
        for (int width : List.of(320, 640, 1024)) {
            assertThat(size(article + "full_color-" + width + "w.webp", "image/webp").width()).isEqualTo(width);
            assertThat(size(article + "full_color-" + width + "w.jpg", "image/jpeg").width()).isEqualTo(width);
        }
    }

    @Test
    @DisplayName("BR-007: an SVG that cannot be resized is published as it is")
    void svgIsPublishedAsItIs() throws IOException {
        byte[] original = Files.readAllBytes(CONTENT.resolve("blog/2026-01-25-jcast-merch/first_variant.svg"));
        byte[] served = when().get("/blog/2026-01-25-jcast-merch/first_variant.svg").then().statusCode(200)
                .extract().asByteArray();
        assertThat(served).isEqualTo(original);
    }

    @Test
    @DisplayName("BR-009: of an overview that spans several pages the sitemap lists the first page only, every episode and article itself")
    void sitemapListsTheFirstPageOfAnOverview() {
        String sitemap = get("/sitemap.xml");
        get("/episodes/page/2/"); // the next pages exist, for readers and crawlers that follow the links
        get("/blog/page/2/");
        assertThat(sitemap).contains("<loc>https://jcast.dev/episodes/</loc>").contains("<loc>https://jcast.dev/blog/</loc>")
                .doesNotContain("/page/");
        for (String section : List.of("episodes", "blog")) {
            for (Item item : released(section)) {
                assertThat(sitemap).contains("<loc>https://jcast.dev" + item.path() + "</loc>");
            }
        }
    }

    @Test
    @DisplayName("BR-009: no page of the sitemap is dated at the build: it says when the page really changed")
    void sitemapDatesComeFromTheHistoryNotTheBuild() throws Exception {
        String sitemap = get("/sitemap.xml");
        List<String> urls = Pattern.compile("<url>.*?</url>", Pattern.DOTALL).matcher(sitemap).results()
                .map(MatchResult::group).toList();
        assertThat(urls).isNotEmpty().allSatisfy(url -> assertThat(url).contains("<lastmod>"));

        String head = ScriptRunner.run(Path.of(".").toAbsolutePath(), Map.of(),
                List.of("git", "log", "-1", "--format=%aI")).out().strip();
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

    @Test
    @DisplayName("BR-009: the sitemap dates an episode or article at one of its commits (or its own date), never before its own date or after its last commit")
    void documentsAreDatedAtACommitOfThePage() throws Exception {
        Map<String, Instant> lastmod = sitemap();
        int checked = 0;
        for (String section : List.of("episodes", "blog")) {
            for (Item item : all(section)) {
                String address = SITE + item.path();
                if (!lastmod.containsKey(address)) {
                    continue; // not released yet
                }
                String bundle = "content/" + section + "/" + item.folder() + "/";
                List<Instant> commits = new ArrayList<>(commits(bundle));
                commits.addAll(commits("--follow", bundle + "index.md")); // through renames
                Instant date = item.date().atStartOfDay(BRUSSELS).toInstant();
                Instant last = commits.stream().max(Instant::compareTo).orElse(date);
                assertThat(lastmod.get(address)).as("a commit of the page or its own date: %s", address)
                        .isIn(Stream.concat(commits.stream(), Stream.of(date)).toList());
                assertThat(lastmod.get(address)).as(address).isAfterOrEqualTo(date)
                        .isBeforeOrEqualTo(last.isAfter(date) ? last : date);
                checked++;
            }
        }
        assertThat(checked).isPositive();
    }

    @Test
    @DisplayName("BR-009: an overview is dated at the newest item it shows")
    void overviewsAreDatedAtTheirNewestItem() throws Exception {
        Map<String, Instant> lastmod = sitemap();
        Instant newestEpisode = newest(lastmod, SITE + "/episodes/");
        Instant newestArticle = newest(lastmod, SITE + "/blog/");
        assertThat(lastmod.get(SITE + "/episodes/")).isEqualTo(newestEpisode);
        assertThat(lastmod.get(SITE + "/blog/")).isEqualTo(newestArticle);
        assertThat(lastmod.get(SITE + "/")).isEqualTo(newestEpisode.isAfter(newestArticle) ? newestEpisode
                : newestArticle);
    }

    @Test
    @DisplayName("BR-009: a topic page is dated at the newest episode or article about the topic")
    void topicPageIsDatedAtItsNewestItem() throws Exception {
        Map<String, Instant> lastmod = sitemap();
        Instant newest = null;
        for (Item item : itemsAbout("AI")) {
            Instant modified = lastmod.get(SITE + item.path());
            if (modified != null && (newest == null || modified.isAfter(newest))) {
                newest = modified;
            }
        }
        assertThat(newest).isNotNull();
        assertThat(lastmod.get(SITE + "/topics/ai/")).isEqualTo(newest);
    }

    private static Map<String, Instant> sitemap() {
        String xml = when().get("/sitemap.xml").then().statusCode(200).extract().asString();
        Map<String, Instant> result = new HashMap<>();
        Matcher m = Pattern.compile("<url>\\s*<loc>([^<]+)</loc>.*?<lastmod>([^<]+)</lastmod>", Pattern.DOTALL)
                .matcher(xml);
        while (m.find()) {
            result.put(m.group(1).trim(), ZonedDateTime.parse(m.group(2).trim()).toInstant());
        }
        return result;
    }

    private static Instant newest(Map<String, Instant> lastmod, String prefix) {
        return lastmod.entrySet().stream()
                .filter(e -> e.getKey().startsWith(prefix) && !e.getKey().equals(prefix))
                .map(Map.Entry::getValue).max(Instant::compareTo).orElseThrow();
    }

    /** The author dates of the commits of a path, newest first; with --follow for one file through renames. */
    private static List<Instant> commits(String... path) throws Exception {
        List<String> command = new ArrayList<>(List.of("git", "log", "--format=%aI"));
        if (path.length > 1) {
            command.add(path[0]);
        }
        command.add("--");
        command.add(path[path.length - 1]);
        ScriptRunner.Result log = ScriptRunner.run(Path.of(".").toAbsolutePath(), Map.of(), command);
        return log.out().lines().filter(line -> !line.isBlank()).map(line -> ZonedDateTime.parse(line).toInstant())
                .toList();
    }

}
