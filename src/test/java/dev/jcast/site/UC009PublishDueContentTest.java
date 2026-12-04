package dev.jcast.site;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static dev.jcast.site.ScriptRunner.write;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The search for due content (scripts/publish/DuePages.java), run as a process on a fixture of episodes and
 * articles, against a sitemap served by this test.
 */
@Tag("UC-009")
@DisplayName("UC-009 Publish Due Content")
class UC009PublishDueContentTest {

    private static final ZoneId BRUSSELS = ZoneId.of("Europe/Brussels");
    private static final String SITE = "https://jcast.dev";

    @TempDir
    Path repository;

    private HttpServer server;
    private int status = 200;
    private String sitemap = "";

    @BeforeAll
    static void needsJbang() {
        // JUnit assumption: AssertJ cannot skip a test; the script is run with JBang, skipped when JBang is absent.
        Assumptions.assumeTrue(ScriptRunner.available("jbang", "version"), "jbang is not on the PATH");
    }

    @BeforeEach
    void startSitemapServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/sitemap.xml", exchange -> {
            byte[] body = sitemap.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
            if (body.length > 0) {
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        server.start();
        // The live site always lists its home page.
        live("/");
    }

    @AfterEach
    void stopSitemapServer() {
        server.stop(0);
    }

    private void live(String... paths) {
        StringBuilder xml = new StringBuilder("<urlset>");
        for (String path : paths) {
            xml.append("<url><loc>").append(SITE).append(path).append("</loc></url>");
        }
        sitemap = xml.append("</urlset>").toString();
    }

    private static String day(int daysFromToday) {
        return LocalDate.now(BRUSSELS).plusDays(daysFromToday).toString();
    }

    private static String instant(int hoursFromNow) {
        return ZonedDateTime.now(BRUSSELS).plusHours(hoursFromNow).withNano(0)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private void episode(String folder, String date, String extra) throws IOException {
        write(repository.resolve("content/episodes/" + folder + "/index.md"),
                "---\ntitle: \"t\"\ndate: " + date + "\n" + extra + "---\n\nTekst\n");
    }

    private void article(String folder, String date, String extra) throws IOException {
        write(repository.resolve("content/blog/" + folder + "/index.md"),
                "---\ntitle: \"t\"\ndate: " + date + "\n" + extra + "---\n\nTekst\n");
    }

    private ScriptRunner.Result run() throws IOException, InterruptedException {
        return ScriptRunner.jbang(repository, "publish/DuePages.java",
                "http://localhost:" + server.getAddress().getPort() + "/sitemap.xml");
    }

    private static List<String> printed(ScriptRunner.Result result) {
        return result.out().lines().filter(line -> !line.isBlank()).toList();
    }

    @Test
    @DisplayName("Step 4, BR-002: a due episode and a due article that the live site does not list are printed")
    void dueAndMissingArePrinted() throws Exception {
        episode("s01e01-een", day(-3), "");
        article("2026-01-01-artikel", day(-3), "slug: \"2026-01-01-artikel\"\n");
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).as(result.err()).isZero();
        assertThat(printed(result)).containsExactlyInAnyOrder(SITE + "/episodes/s01e01-een/",
                SITE + "/blog/2026-01-01-artikel/");
    }

    @Test
    @DisplayName("A1, BR-002: due content that is already on the live site is not printed")
    void dueAndLiveIsNotPrinted() throws Exception {
        episode("s01e01-een", day(-3), "");
        article("2026-01-01-artikel", day(-3), "slug: \"2026-01-01-artikel\"\n");
        live("/", "/episodes/s01e01-een/", "/blog/2026-01-01-artikel/");
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).as(result.err()).isZero();
        assertThat(printed(result)).isEmpty();
    }

    @Test
    @DisplayName("BR-002: a missed morning is caught up: an old due page that is not live is printed too")
    void oldDuePageIsCaughtUp() throws Exception {
        episode("s01e01-oud", "2020-01-15", "");
        ScriptRunner.Result result = run();
        assertThat(printed(result)).containsExactly(SITE + "/episodes/s01e01-oud/");
    }

    @Test
    @DisplayName("Step 2: content dated in the future is not printed")
    void futureIsNotPrinted() throws Exception {
        episode("s01e02-later", day(30), "");
        article("2099-01-01-later", "2099-01-01", "slug: \"2099-01-01-later\"\n");
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).as(result.err()).isZero();
        assertThat(printed(result)).isEmpty();
    }

    @Test
    @DisplayName("Step 2: a draft is not printed, even when its date has come")
    void draftIsNotPrinted() throws Exception {
        article("2026-01-01-concept", day(-3), "slug: \"2026-01-01-concept\"\ndraft: true\n");
        ScriptRunner.Result result = run();
        assertThat(printed(result)).isEmpty();
    }

    @Test
    @DisplayName("BR-001: a date without a time is due from the start of that day in Brussels")
    void dateOnlyIsDueFromTheStartOfTheDay() throws Exception {
        episode("s01e03-vandaag", day(0), "");
        episode("s01e04-morgen", day(1), "");
        ScriptRunner.Result result = run();
        assertThat(printed(result)).containsExactly(SITE + "/episodes/s01e03-vandaag/");
    }

    @Test
    @DisplayName("BR-001: a date with a time is due from that time")
    void dateWithTimeIsDueFromThatTime() throws Exception {
        episode("s01e05-voorbij", instant(-2), "");
        episode("s01e06-straks", instant(2), "");
        ScriptRunner.Result result = run();
        assertThat(printed(result)).containsExactly(SITE + "/episodes/s01e05-voorbij/");
    }

    @Test
    @DisplayName("BR-003: an article is found on the live site by its slug")
    void articleIsFoundBySlug() throws Exception {
        article("2026-01-01-map", day(-3), "slug: \"eigen-slug\"\n");
        live("/", "/blog/eigen-slug/");
        assertThat(printed(run())).isEmpty();
        live("/", "/blog/2026-01-01-map/");
        assertThat(printed(run())).containsExactly(SITE + "/blog/eigen-slug/");
    }

    @Test
    @DisplayName("BR-003: an episode is found on the live site by its folder name in lowercase")
    void episodeIsFoundByLowercaseFolder() throws Exception {
        episode("S02E01-Hoofdletters", day(-3), "");
        live("/", "/episodes/s02e01-hoofdletters/");
        assertThat(printed(run())).isEmpty();
        live("/", "/episodes/S02E01-Hoofdletters/");
        assertThat(printed(run())).containsExactly(SITE + "/episodes/s02e01-hoofdletters/");
    }

    @Test
    @DisplayName("A2: a sitemap answered with an error publishes nothing and fails the run")
    void sitemapAnswersWithAnError() throws Exception {
        episode("s01e01-een", day(-3), "");
        status = 500;
        sitemap = "<urlset><url><loc>" + SITE + "/</loc></url></urlset>";
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(printed(result)).isEmpty();
    }

    @Test
    @DisplayName("A2: a sitemap without any page publishes nothing and fails the run")
    void sitemapListsNoPage() throws Exception {
        episode("s01e01-een", day(-3), "");
        sitemap = "<urlset></urlset>";
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(printed(result)).isEmpty();
    }

    @Test
    @DisplayName("A2: an empty sitemap answer publishes nothing and fails the run")
    void sitemapIsEmpty() throws Exception {
        episode("s01e01-een", day(-3), "");
        sitemap = "";
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(printed(result)).isEmpty();
    }

    @Test
    @DisplayName("A2: a sitemap that cannot be reached publishes nothing and fails the run")
    void sitemapUnreachable() throws Exception {
        episode("s01e01-een", day(-3), "");
        int port = server.getAddress().getPort();
        server.stop(0);
        ScriptRunner.Result result = ScriptRunner.jbang(repository, "publish/DuePages.java",
                "http://localhost:" + port + "/sitemap.xml");
        assertThat(result.exitCode()).isNotZero();
        assertThat(printed(result)).isEmpty();
    }

    @Test
    @DisplayName("A4: a date that cannot be read is a warning for that page, which is left out; the other pages are printed")
    void unreadableDate() throws Exception {
        episode("s01e01-kapot", "morgen-ergens", "");
        episode("s01e02-goed", day(-3), "");
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).as(result.err()).isZero();
        assertThat(result.err()).contains("warning").contains("s01e01-kapot");
        assertThat(printed(result)).containsExactly(SITE + "/episodes/s01e02-goed/");
    }

    @Test
    @DisplayName("A4: front matter that cannot be read is a warning for that page, which is left out; the other pages are printed")
    void unreadableFrontMatter() throws Exception {
        write(repository.resolve("content/blog/2026-01-01-kapot/index.md"), "---\ntitle: [niet dicht\ndate: x: y\n---\n");
        article("2026-01-02-goed", day(-3), "slug: \"2026-01-02-goed\"\n");
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).as(result.err()).isZero();
        assertThat(result.err()).contains("warning").contains("2026-01-01-kapot");
        assertThat(printed(result)).containsExactly(SITE + "/blog/2026-01-02-goed/");
    }

    @Test
    @DisplayName("A4: a page without any front matter is a warning for that page, which is left out; the other pages are printed")
    void noFrontMatter() throws Exception {
        write(repository.resolve("content/episodes/s01e01-leeg/index.md"), "Alleen tekst.\n");
        episode("s01e02-goed", day(-3), "");
        ScriptRunner.Result result = run();
        assertThat(result.exitCode()).as(result.err()).isZero();
        assertThat(result.err()).contains("warning").contains("s01e01-leeg");
        assertThat(printed(result)).containsExactly(SITE + "/episodes/s01e02-goed/");
    }
}
