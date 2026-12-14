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

    // ---------------------------------------------------------------------------------------- BR-012 aliases

    /** A redirect page as the aliases plugin of Roq writes it for an earlier address. */
    private void redirect(String path, String target) throws IOException {
        write(build.resolve(path), "<!DOCTYPE html><html lang=\"en-US\"><head><title>Redirecting&hellip;</title>"
                + "<link rel=\"canonical\" href=\"" + target + "\">"
                + "<meta http-equiv=\"refresh\" content=\"0; url=" + target + "\">"
                + "<meta name=\"robots\" content=\"noindex\"></head><body>"
                + "<a href=\"" + target + "\">Click here if you are not redirected.</a></body></html>");
    }

    private ScriptRunner.Result check(Path liveSitemap) throws IOException, InterruptedException {
        return ScriptRunner.jbang(build, "validate/BuiltSite.java", build.toString(), liveSitemap.toString());
    }

    @Test
    @DisplayName("BR-012: the redirect page of an alias that leads to a page of the build passes")
    void redirectToAPageOfTheBuild() throws Exception {
        page("blog/nieuw/index.html", "<p>nieuw</p>");
        redirect("posts/oud/index.html", "https://jcast.dev/blog/nieuw/");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("0 error(s), 0 warning(s)");
    }

    @Test
    @DisplayName("A6, BR-012: the redirect page of an alias that leads to a page not in the build stops the publication")
    void redirectToAMissingPage() throws Exception {
        redirect("posts/oud/index.html", "https://jcast.dev/blog/weg/");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: /posts/oud/index.html: https://jcast.dev/blog/weg/");
    }

    @Test
    @DisplayName("BR-012: a link to the earlier address of a page is a warning that names the new address")
    void linkToAnEarlierAddressIsAWarning() throws Exception {
        page("blog/nieuw/index.html", "<p>nieuw</p>");
        redirect("posts/oud/index.html", "https://jcast.dev/blog/nieuw/");
        page("index.html", "<a href=\"/posts/oud\">oud</a>");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out())
                .contains("warning: /index.html: /posts/oud (moved, link to https://jcast.dev/blog/nieuw/)")
                .contains("0 error(s), 1 warning(s)");
    }

    @Test
    @DisplayName("BR-012: every address of the live site that the build still serves, as a page or a redirect, passes")
    void liveAddressesAreKept() throws Exception {
        page("index.html", "<p>home</p>");
        page("blog/nieuw/index.html", "<p>nieuw</p>");
        redirect("posts/oud/index.html", "https://jcast.dev/blog/nieuw/");
        Path live = build.resolveSibling(build.getFileName() + "-live-sitemap.xml");
        write(live, "<urlset><url><loc>https://jcast.dev/</loc></url><url><loc>https://jcast.dev/posts/oud/</loc>"
                + "</url><url><loc>https://jcast.dev/blog/nieuw/</loc></url></urlset>");
        ScriptRunner.Result result = check(live);
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("0 error(s)");
    }

    @Test
    @DisplayName("A9, BR-012: an address of the live sitemap that the build lost stops the publication and asks for an alias")
    void lostLiveAddress() throws Exception {
        page("index.html", "<p>home</p>");
        page("afleveringen/eerste/index.html", "<p>verhuisd zonder alias</p>");
        Path live = build.resolveSibling(build.getFileName() + "-live-sitemap.xml");
        write(live, "<urlset><url><loc>https://jcast.dev/</loc></url>"
                + "<url><loc>https://jcast.dev/episodes/eerste/</loc></url></urlset>");
        ScriptRunner.Result result = check(live);
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: /episodes/eerste/ is live but not in the build: add it to the"
                + " aliases of the page that replaces it").contains("1 error(s)");
    }

    @Test
    @DisplayName("BR-015: a live address whose page is a draft again was withdrawn: a warning that names the draft")
    void withdrawnDraft(@TempDir Path content) throws Exception {
        page("index.html", "<p>home</p>");
        write(content.resolve("blog/2026-12-11-bundel/index.md"),
                "---\nslug: \"2026-12-11-roq\"\ntitle: \"Roq\"\ndraft: true\n---\n\nTekst.\n");
        write(content.resolve("episodes/S02E01-Gast/index.md"), "---\ntitle: \"Gast\"\ndraft: true\n---\n\nTekst.\n");
        write(content.resolve("blog/2026-12-12-live/index.md"), "---\ntitle: \"Live\"\ndraft: false\n---\n\nTekst.\n");
        Path live = build.resolveSibling(build.getFileName() + "-live-sitemap.xml");
        write(live, "<urlset><url><loc>https://jcast.dev/</loc></url>"
                + "<url><loc>https://jcast.dev/blog/2026-12-11-roq/</loc></url>"
                + "<url><loc>https://jcast.dev/episodes/s02e01-gast/</loc></url>"
                + "<url><loc>https://jcast.dev/blog/2026-12-12-live/</loc></url></urlset>");
        ScriptRunner.Result result = ScriptRunner.jbang(build, "validate/BuiltSite.java", build.toString(),
                live.toString(), content.toString());
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out())
                .contains("warning: /blog/2026-12-11-roq/ is live but withdrawn: "
                        + content.resolve("blog/2026-12-11-bundel/index.md") + " is a draft")
                .contains("warning: /episodes/s02e01-gast/ is live but withdrawn: "
                        + content.resolve("episodes/S02E01-Gast/index.md") + " is a draft")
                .contains("error: /blog/2026-12-12-live/ is live but not in the build")
                .contains("1 error(s), 2 warning(s)");
    }

    @Test
    @DisplayName("A10: when the live sitemap could not be read, the publication goes on and says the check was skipped")
    void liveSitemapNotRead() throws Exception {
        page("index.html", "<p>home</p>");
        Path live = build.resolveSibling(build.getFileName() + "-live-sitemap.xml");
        write(live, "");
        ScriptRunner.Result result = check(live);
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("warning: no live sitemap at " + live);
    }
}
