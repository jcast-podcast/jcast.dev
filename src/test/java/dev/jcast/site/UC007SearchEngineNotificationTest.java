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
                  case "$1" in -o) out="$2"; shift;; -d) body="$2"; shift;; esac
                  shift
                done
                printf '%s\\n' "$body" >> "$REQUESTS"
                echo '{}' > "$out"
                printf 200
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
}
