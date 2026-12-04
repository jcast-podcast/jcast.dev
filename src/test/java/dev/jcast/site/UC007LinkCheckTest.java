package dev.jcast.site;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static dev.jcast.site.ScriptRunner.write;
import static org.assertj.core.api.Assertions.assertThat;

/** The link check of the built site (scripts/validate/BuiltSite.java), run as a process on a small fixture build. */
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the link check of the built site")
class UC007LinkCheckTest {

    @TempDir
    Path build;

    @BeforeAll
    static void needsJbang() {
        // JUnit assumption: AssertJ cannot skip a test; the check is a JBang script, skipped when JBang is absent.
        Assumptions.assumeTrue(ScriptRunner.available("jbang", "version"), "jbang is not on the PATH");
    }

    private void page(String path, String body) throws IOException {
        write(build.resolve(path), "<html><body>" + body + "</body></html>");
    }

    private ScriptRunner.Result check() throws IOException, InterruptedException {
        return ScriptRunner.jbang(build, "validate/BuiltSite.java", build.toString());
    }

    @Test
    @DisplayName("Step 7: links, images, scripts and players that point at a file of the build pass")
    void everythingPointsAtTheBuild() throws Exception {
        page("index.html", "<a href=\"/about/\">about</a><img src=\"/img/a.webp\">"
                + "<script src=\"/js/app.js\"></script><iframe src=\"/player/\"></iframe>"
                + "<a href=\"https://elders.example/x\">external</a><a href=\"https://jcast.dev/about/\">abs</a>");
        page("about/index.html", "<p>about</p>");
        page("player/index.html", "<p>player</p>");
        write(build.resolve("img/a.webp"), "x");
        write(build.resolve("js/app.js"), "x");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("0 error(s)");
    }

    @Test
    @DisplayName("A6: a link of a template to a page that is not in the build stops the publication, naming the page")
    void brokenLink() throws Exception {
        page("index.html", "<a href=\"/missing/\">x</a>");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: /index.html: /missing/");
    }

    @Test
    @DisplayName("A6: an image, a script and a player that are not in the build stop the publication")
    void brokenImageScriptAndPlayer() throws Exception {
        page("episodes/a/index.html", "<img src=\"/nope.webp\"><script src=\"/nope.js\"></script>"
                + "<iframe src=\"/nope-player/\"></iframe>");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("/episodes/a/index.html: /nope.webp")
                .contains("/episodes/a/index.html: /nope.js").contains("/episodes/a/index.html: /nope-player/")
                .contains("3 error(s)");
    }

    @Test
    @DisplayName("A6: an image width of a srcset that is not in the build stops the publication")
    void brokenSrcset() throws Exception {
        page("index.html", "<img srcset=\"/a-320w.webp 320w, /a-640w.webp 640w\" src=\"/a-320w.webp\">");
        write(build.resolve("a-320w.webp"), "x");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("/a-640w.webp");
    }

    @Test
    @DisplayName("A6: an address of the sitemap that is not in the build stops the publication")
    void brokenSitemapEntry() throws Exception {
        page("index.html", "<p>home</p>");
        write(build.resolve("sitemap.xml"), "<urlset><url><loc>https://jcast.dev/gone/</loc></url></urlset>");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("/sitemap.xml").contains("https://jcast.dev/gone/");
    }

    @Test
    @DisplayName("Step 7: an address of a feed that is not in the build is reported with the feed it is in")
    void brokenFeedEntry() throws Exception {
        page("episodes/a/index.html", "<p>a</p>");
        write(build.resolve("index.xml"), "<rss><channel><item><link>https://jcast.dev/episodes/a/</link></item>"
                + "<item><link>https://jcast.dev/episodes/gone/</link></item></channel></rss>");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: /index.xml: https://jcast.dev/episodes/gone/")
                .doesNotContain("/episodes/a/").contains("1 error(s)");
    }

    @Test
    @DisplayName("A6, BR-008: a dead link typed in the text of an article is a warning and does not stop the publication")
    void deadLinkInArticleText() throws Exception {
        page("blog/a/index.html",
                "<div class=\"episode-body\"><a href=\"/blog/weg/\">typed by a crew member</a></div>");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("warning: /blog/a/index.html: /blog/weg/")
                .contains("0 error(s), 1 warning(s)");
    }

    @Test
    @DisplayName("Step 7: a build folder that does not exist stops the publication")
    void noBuild() throws Exception {
        ScriptRunner.Result result = ScriptRunner.jbang(build, "validate/BuiltSite.java",
                build.resolve("nothing").toString());
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("is missing");
    }
}
