package dev.jcast.site;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.jcast.site.ScriptRunner.write;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The notification of the Search Engine (scripts/submit-indexnow.sh), run with bash in a fixture git repository.
 * A stand-in for curl records the request it would send, so nothing goes over the network.
 */
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the notification of the Search Engine")
class UC007SearchEngineNotificationTest {

    private static final String EPISODE = "content/episodes/s01e01-Eerste/index.md";
    private static final String ARTICLE = "content/blog/2026-01-02-artikel/index.md";

    @TempDir
    Path repository;

    private String before;
    private Path requests;
    private Path state;

    @BeforeAll
    static void needsTools() {
        // JUnit assumption: AssertJ cannot skip a test; the script needs git, jq and python3 next to bash.
        Assumptions.assumeTrue(ScriptRunner.available("git", "--version") && ScriptRunner.available("jq", "--version")
                && ScriptRunner.available("python3", "--version"), "git, jq and python3 are needed");
    }

    @BeforeEach
    void repositoryWithOneCommit() throws Exception {
        git("init", "-q");
        git("config", "user.email", "test@example.org");
        git("config", "user.name", "Test");
        write(repository.resolve(EPISODE), "---\ntitle: a\n---\n");
        write(repository.resolve(ARTICLE), "---\ntitle: b\n---\n");
        write(repository.resolve("templates/layout.html"), "layout 1");
        git("add", ".");
        git("commit", "-q", "-m", "first");
        before = git("rev-parse", "HEAD").out().strip();

        requests = repository.resolve("../" + repository.getFileName() + "-requests.txt").normalize();
        state = repository.resolve("../" + repository.getFileName() + "-state.json").normalize();
        Path curl = repository.resolve("../" + repository.getFileName() + "-curl.sh").normalize();
        Files.writeString(curl, """
                #!/bin/bash
                while [ $# -gt 0 ]; do
                  case "$1" in -o) out="$2"; shift;; -d) body="$2"; shift;; http*) url="$1";; esac
                  shift
                done
                # The live sitemap is fetched without -o and -d: answer it from the fixture.
                case "$url" in */sitemap.xml) cat "$LIVE_SITEMAP"; exit 0;; esac
                printf '%s\\n' "$body" >> "$REQUESTS"
                echo '{}' > "$out"
                printf "${ANSWER:-200}"
                """);
        curl.toFile().setExecutable(true);
        // The built site has a page for the episode and the article.
        write(repository.resolve("out/episodes/s01e01-eerste/index.html"), "x");
        write(repository.resolve("out/blog/2026-01-02-artikel/index.html"), "x");
    }

    private ScriptRunner.Result git(String... args) throws Exception {
        List<String> command = new java.util.ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return ScriptRunner.run(repository, Map.of(), command);
    }

    private ScriptRunner.Result notify(Map<String, String> extra) throws Exception {
        Map<String, String> env = new HashMap<>(Map.of("BEFORE_SHA", before, "OUTPUT_DIR", "out",
                "CURL_BIN", requests.resolveSibling(repository.getFileName() + "-curl.sh").toString(),
                "REQUESTS", requests.toString(), "STATE_FILE", state.toString()));
        env.putAll(extra);
        return ScriptRunner.run(repository, env,
                List.of("bash", ScriptRunner.SCRIPTS.resolve("submit-indexnow.sh").toString()));
    }

    private String sent() throws IOException {
        return Files.exists(requests) ? Files.readString(requests) : "";
    }

    private void commit(String file, String content) throws Exception {
        write(repository.resolve(file), content);
        git("add", ".");
        git("commit", "-q", "-m", "change");
    }

    @Test
    @DisplayName("Step 9: a changed episode and a changed article are notified at their page addresses")
    void changedPagesAreNotified() throws Exception {
        commit(EPISODE, "---\ntitle: a2\n---\n");
        commit(ARTICLE, "---\ntitle: b2\n---\n");
        ScriptRunner.Result result = notify(Map.of());
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(sent()).contains("https://jcast.dev/episodes/s01e01-eerste/")
                .contains("https://jcast.dev/blog/2026-01-02-artikel/");
    }

    @Test
    @DisplayName("A3: when only the layout changed no page is notified")
    void onlyLayoutChanged() throws Exception {
        commit("templates/layout.html", "layout 2");
        ScriptRunner.Result result = notify(Map.of());
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(sent()).isEmpty();
    }

    @Test
    @DisplayName("A1, Step 9: a changed page that the build left out (a draft or future date) is not notified")
    void pageWithoutOutputIsNotNotified() throws Exception {
        commit("content/blog/2026-03-03-concept/index.md", "---\ntitle: c\ndraft: true\n---\n");
        ScriptRunner.Result result = notify(Map.of());
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(sent()).isEmpty();
    }

    @Test
    @DisplayName("A4, BR-003: a page notified less than five minutes ago is skipped, the other pages are still notified")
    void recentlyNotifiedPageIsSkipped() throws Exception {
        commit(EPISODE, "---\ntitle: a2\n---\n");
        commit(ARTICLE, "---\ntitle: b2\n---\n");
        long now = System.currentTimeMillis() / 1000;
        Files.writeString(state, "{\"https://jcast.dev/episodes/s01e01-eerste/\": " + (now - 60) + "}");
        ScriptRunner.Result result = notify(Map.of());
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(sent()).contains("https://jcast.dev/blog/2026-01-02-artikel/")
                .doesNotContain("https://jcast.dev/episodes/s01e01-eerste/");
    }

    @Test
    @DisplayName("BR-003: a page notified more than five minutes ago is notified again")
    void pageNotifiedLongAgoIsNotifiedAgain() throws Exception {
        commit(EPISODE, "---\ntitle: a2\n---\n");
        long now = System.currentTimeMillis() / 1000;
        Files.writeString(state, "{\"https://jcast.dev/episodes/s01e01-eerste/\": " + (now - 400) + "}");
        ScriptRunner.Result result = notify(Map.of());
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(sent()).contains("https://jcast.dev/episodes/s01e01-eerste/");
    }

    @Test
    @DisplayName("BR-003: notifying the same page twice in a row sends it once")
    void samePageTwiceInARow() throws Exception {
        commit(EPISODE, "---\ntitle: a2\n---\n");
        notify(Map.of());
        notify(Map.of());
        assertThat(sent().lines().filter(line -> line.contains("episodes/s01e01-eerste/")).count()).isEqualTo(1);
    }

    private static String sitemap(String... paths) {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\"?>\n<urlset>\n");
        for (String path : paths) {
            xml.append("<url><loc>https://jcast.dev").append(path).append("</loc></url>\n");
        }
        return xml.append("</urlset>\n").toString();
    }

    @Test
    @DisplayName("Step 9: a page that is in the new sitemap and not in the live sitemap is notified, without any changed content")
    void pageNewSinceTheLiveSitemap() throws Exception {
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(previous, sitemap("/", "/episodes/s01e01-eerste/"));
        write(repository.resolve("out/sitemap.xml"),
                sitemap("/", "/episodes/s01e01-eerste/", "/blog/2026-01-02-artikel/"));
        ScriptRunner.Result result = notify(Map.of("PREVIOUS_SITEMAP", previous.toString()));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(sent()).contains("https://jcast.dev/blog/2026-01-02-artikel/")
                .doesNotContain("https://jcast.dev/episodes/s01e01-eerste/").doesNotContain("\"https://jcast.dev/\"");
    }

    @Test
    @DisplayName("Step 9, BR-012: a page that moved is notified at its new address and at its old one, now a redirect")
    void movedPageIsNotifiedAtBothAddresses() throws Exception {
        git("mv", "content/episodes/s01e01-eerste", "content/episodes/s01e01-eerste-aflevering");
        commit("content/episodes/s01e01-eerste-aflevering/index.md",
                "---\ntitle: a\naliases:\n  - \"/episodes/s01e01-eerste/\"\n---\n");
        write(repository.resolve("out/episodes/s01e01-eerste-aflevering/index.html"), "x");
        write(repository.resolve("out/episodes/s01e01-eerste/index.html"),
                "<meta http-equiv=\"refresh\" content=\"0; url=https://jcast.dev/episodes/s01e01-eerste-aflevering/\">");
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(previous, sitemap("/", "/episodes/s01e01-eerste/", "/blog/2026-01-02-artikel/"));
        write(repository.resolve("out/sitemap.xml"),
                sitemap("/", "/episodes/s01e01-eerste-aflevering/", "/blog/2026-01-02-artikel/"));
        ScriptRunner.Result result = notify(Map.of("PREVIOUS_SITEMAP", previous.toString()));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("Pages that left the sitemap (moved, now a redirect):")
                .contains("  - https://jcast.dev/episodes/s01e01-eerste/");
        assertThat(sent()).contains("\"https://jcast.dev/episodes/s01e01-eerste-aflevering/\"")
                .contains("\"https://jcast.dev/episodes/s01e01-eerste/\"")
                .doesNotContain("https://jcast.dev/blog/2026-01-02-artikel/");
    }

    /** A sitemap with a lastmod per address: "/path/=2026-01-01". */
    private static String dated(String... entries) {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\"?>\n<urlset>\n");
        for (String entry : entries) {
            String[] parts = entry.split("=");
            xml.append("<url><loc>https://jcast.dev").append(parts[0]).append("</loc><lastmod>").append(parts[1])
                    .append("T00:00:00+01:00</lastmod></url>\n");
        }
        return xml.append("</urlset>\n").toString();
    }

    @Test
    @DisplayName("Step 9, BR-009: with the live sitemap, a page is notified when its last visible change moved, also an overview without a changed file")
    void pageWhoseLastmodMovedIsNotified() throws Exception {
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(previous, dated("/=2026-01-01", "/episodes/=2026-01-01", "/episodes/s01e01-eerste/=2026-01-01",
                "/blog/2026-01-02-artikel/=2026-01-02"));
        write(repository.resolve("out/sitemap.xml"), dated("/=2026-02-01", "/episodes/=2026-02-01",
                "/episodes/s01e01-eerste/=2026-02-01", "/blog/2026-01-02-artikel/=2026-01-02"));
        ScriptRunner.Result result = notify(Map.of("PREVIOUS_SITEMAP", previous.toString()));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("Pages whose last visible change is newer than the live sitemap says:");
        assertThat(sent()).contains("\"https://jcast.dev/\"").contains("\"https://jcast.dev/episodes/\"")
                .contains("\"https://jcast.dev/episodes/s01e01-eerste/\"")
                .doesNotContain("https://jcast.dev/blog/2026-01-02-artikel/");
    }

    @Test
    @DisplayName("A3, BR-009: with the live sitemap, a changed file that leaves the last visible change alone notifies nothing")
    void changedFileWithTheSameLastmodIsNotNotified() throws Exception {
        commit(ARTICLE, "---\ntitle: b\nslug: \"2026-01-02-artikel\"\n---\n"); // a key only the build reads
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        String same = dated("/=2026-01-02", "/blog/2026-01-02-artikel/=2026-01-02");
        Files.writeString(previous, same);
        write(repository.resolve("out/sitemap.xml"), same);
        ScriptRunner.Result result = notify(Map.of("PREVIOUS_SITEMAP", previous.toString()));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("No changed or new page - nothing to submit.");
        assertThat(sent()).isEmpty();
    }

    @Test
    @DisplayName("Step 9, BR-012: an address that left the sitemap but is no redirect, such as a page no longer listed, is not notified as moved")
    void addressThatLeftWithoutRedirectIsNotNotified() throws Exception {
        write(repository.resolve("out/episodes/page/2/index.html"), "<html>tweede pagina</html>");
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(previous, dated("/=2026-01-01", "/episodes/page/2/=2026-01-01"));
        write(repository.resolve("out/sitemap.xml"), dated("/=2026-01-01"));
        ScriptRunner.Result result = notify(Map.of("PREVIOUS_SITEMAP", previous.toString()));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("Pages that left the sitemap but are no redirect (not notified):")
                .contains("  - https://jcast.dev/episodes/page/2/");
        assertThat(sent()).isEmpty();
    }

    private Path summary() {
        return repository.resolveSibling(repository.getFileName() + "-summary.md");
    }

    @Test
    @DisplayName("Step 9: the run's summary page lists every address shared with the Search Engine and why, and what was not shared")
    void summaryListsWhatWasShared() throws Exception {
        write(repository.resolve("out/oud/index.html"),
                "<meta http-equiv=\"refresh\" content=\"0; url=https://jcast.dev/blog/2026-01-02-artikel/\">");
        write(repository.resolve("out/episodes/page/2/index.html"), "x");
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(previous, dated("/=2026-01-01", "/oud/=2026-01-01", "/episodes/page/2/=2026-01-01",
                "/episodes/s01e01-eerste/=2026-01-01"));
        write(repository.resolve("out/sitemap.xml"), dated("/=2026-02-01", "/blog/2026-01-02-artikel/=2026-01-02",
                "/episodes/s01e01-eerste/=2026-02-01"));
        long now = System.currentTimeMillis() / 1000;
        Files.writeString(state, "{\"https://jcast.dev/episodes/s01e01-eerste/\": " + (now - 60) + "}");
        ScriptRunner.Result result = notify(Map.of("PREVIOUS_SITEMAP", previous.toString(),
                "GITHUB_STEP_SUMMARY", summary().toString()));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(Files.readString(summary()))
                .contains("### IndexNow")
                .contains("Compared with the live sitemap, fetched before the sync.")
                .contains("Submitted 3 address(es); IndexNow answered 200.")
                .contains("| https://jcast.dev/ | changed for its readers: lastmod 2026-01-01 -> 2026-02-01 |")
                .contains("| https://jcast.dev/blog/2026-01-02-artikel/ | new: not in the live sitemap |")
                .contains("| https://jcast.dev/oud/ | moved: now a redirect to its new address |")
                .contains("Not submitted:")
                .contains("| https://jcast.dev/episodes/page/2/ | left the sitemap and is no redirect |")
                .containsPattern("\\| https://jcast.dev/episodes/s01e01-eerste/ \\| submitted \\d+s ago, less than 300s");
    }

    @Test
    @DisplayName("Step 9: without the live sitemap the summary names the changed file behind every address")
    void summaryNamesTheChangedFile() throws Exception {
        commit(EPISODE, "---\ntitle: a2\n---\n");
        ScriptRunner.Result result = notify(Map.of("GITHUB_STEP_SUMMARY", summary().toString()));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(Files.readString(summary())).contains("Compared with nothing: the live sitemap could not be read")
                .contains("| https://jcast.dev/episodes/s01e01-eerste/ | changed file: " + EPISODE + " |");
    }

    @Test
    @DisplayName("A3: when nothing changed for readers, the summary says nothing was shared")
    void summaryWhenNothingChanged() throws Exception {
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(previous, dated("/=2026-01-01"));
        write(repository.resolve("out/sitemap.xml"), dated("/=2026-01-01"));
        notify(Map.of("PREVIOUS_SITEMAP", previous.toString(), "GITHUB_STEP_SUMMARY", summary().toString()));
        assertThat(Files.readString(summary())).contains("Nothing submitted: no page changed for its readers.")
                .doesNotContain("| Address |");
    }

    @Test
    @DisplayName("Step 9: when the Search Engine refuses, the run fails and the summary says so, with the addresses it tried")
    void summaryWhenRefused() throws Exception {
        commit(EPISODE, "---\ntitle: a2\n---\n");
        ScriptRunner.Result result = notify(Map.of("GITHUB_STEP_SUMMARY", summary().toString(), "ANSWER", "403"));
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(Files.readString(summary())).contains("Submitting 1 address(es) failed: IndexNow answered 403.")
                .contains("| https://jcast.dev/episodes/s01e01-eerste/ |");
        assertThat(Files.readString(state)).as("nothing recorded, so the next run tries again")
                .doesNotContain("s01e01-eerste");
    }

    @Test
    @DisplayName("Step 9: a dry run reports what would be shared, but sends nothing and records nothing")
    void dryRunSendsNothing() throws Exception {
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(previous, dated("/=2026-01-01"));
        write(repository.resolve("out/sitemap.xml"), dated("/=2026-02-01"));
        ScriptRunner.Result result = notify(Map.of("PREVIOUS_SITEMAP", previous.toString(), "DRY_RUN", "true",
                "GITHUB_STEP_SUMMARY", summary().toString()));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("Dry run - would submit 1 URL(s) to IndexNow:");
        assertThat(sent()).isEmpty();
        assertThat(state).as("no state, not even an empty one").doesNotExist();
        assertThat(Files.readString(summary())).contains("### IndexNow (dry run: nothing sent)")
                .contains("Would submit 1 address(es).")
                .contains("| https://jcast.dev/ | changed for its readers: lastmod 2026-01-01 -> 2026-02-01 |");
    }

    @Test
    @DisplayName("Step 9: a lastmod that moves within one day is a change too, and the summary shows both moments")
    void lastmodWithinOneDay() throws Exception {
        Path previous = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(previous, "<urlset><url><loc>https://jcast.dev/</loc><lastmod>2026-02-01T09:00:00+01:00"
                + "</lastmod></url></urlset>");
        write(repository.resolve("out/sitemap.xml"), "<urlset><url><loc>https://jcast.dev/</loc>"
                + "<lastmod>2026-02-01T15:00:00+01:00</lastmod></url></urlset>");
        notify(Map.of("PREVIOUS_SITEMAP", previous.toString(), "GITHUB_STEP_SUMMARY", summary().toString()));
        assertThat(sent()).contains("\"https://jcast.dev/\"");
        assertThat(Files.readString(summary()))
                .contains("lastmod 2026-02-01T09:00:00+01:00 -> 2026-02-01T15:00:00+01:00");
    }

    @Test
    @DisplayName("A8: notifying every page sends every address of the live sitemap, without change detection or debounce")
    void notifyEveryPage() throws Exception {
        Path live = repository.resolveSibling(repository.getFileName() + "-live-sitemap.xml");
        Files.writeString(live, sitemap("/", "/episodes/s01e01-eerste/", "/blog/2026-01-02-artikel/", "/about/"));
        // A page changed since BEFORE_SHA and one notified a minute ago: neither detection nor debounce applies.
        commit(EPISODE, "---\ntitle: a2\n---\n");
        long now = System.currentTimeMillis() / 1000;
        Files.writeString(state, "{\"https://jcast.dev/about/\": " + (now - 60) + "}");
        ScriptRunner.Result result = notify(Map.of("INDEXNOW_FULL", "true", "LIVE_SITEMAP", live.toString(),
                "BEFORE_SHA", before));
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(sent()).contains("https://jcast.dev/", "https://jcast.dev/episodes/s01e01-eerste/",
                "https://jcast.dev/blog/2026-01-02-artikel/", "https://jcast.dev/about/");
    }
}
