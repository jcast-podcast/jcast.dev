package dev.jcast.site;

import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.jcast.site.SiteSupport.Item;

import static dev.jcast.site.ScriptRunner.write;
import static dev.jcast.site.SiteSupport.released;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The image check (scripts/verify-image-output.sh), run as a process on a build folder. The build is the site this
 * test serves, saved page by page and file by file the way the generator writes it to target/roq.
 */
@QuarkusTest
@RoqAndRoll(port = 18208) // its own port, see RoqServerReady
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the image check")
class UC007ImageCheckTest {

    private static final Pattern REFERENCE = Pattern.compile("(?:href|src|poster)=\"([^\"]+)\"");
    private static final Pattern SRCSET = Pattern.compile("srcset=\"([^\"]+)\"");

    @TestHTTPResource("/")
    URL site;

    @TempDir
    Path build;

    private ScriptRunner.Result verify(Path output) throws IOException, InterruptedException {
        return ScriptRunner.run(Path.of(".").toAbsolutePath(), Map.of("OUTPUT_DIR", output.toString()),
                List.of("sh", ScriptRunner.SCRIPTS.resolve("verify-image-output.sh").toString()));
    }

    /**
     * Saves the served site from its home page on: every page and every file that a page names. The files of public/
     * are copied first: the generator copies them as they are, also those that no page names.
     */
    private void saveSite(Path folder) throws Exception {
        try (java.util.stream.Stream<Path> files = Files.walk(Path.of("public"))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Path copy = folder.resolve(Path.of("public").relativize(file).toString());
                Files.createDirectories(copy.getParent());
                Files.copy(file, copy);
            }
        }
        HttpClient client = HttpClient.newHttpClient();
        Queue<String> todo = new ArrayDeque<>(List.of("/", "/sitemap.xml"));
        Set<String> seen = new HashSet<>(todo);
        while (!todo.isEmpty()) {
            String path = todo.remove();
            HttpResponse<byte[]> response = client.send(HttpRequest.newBuilder(site.toURI().resolve(path)).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                continue;
            }
            Path file = folder.resolve((path.endsWith("/") ? path + "index.html" : path).substring(1));
            Files.createDirectories(file.getParent());
            Files.write(file, response.body());
            String type = response.headers().firstValue("content-type").orElse("");
            if (type.startsWith("text/html")) {
                String html = new String(response.body(), java.nio.charset.StandardCharsets.UTF_8);
                Matcher references = REFERENCE.matcher(html);
                while (references.find()) {
                    enqueue(references.group(1), seen, todo);
                }
                Matcher sets = SRCSET.matcher(html);
                while (sets.find()) {
                    for (String candidate : sets.group(1).split(",")) {
                        enqueue(candidate.trim().split("\\s+")[0], seen, todo);
                    }
                }
            }
        }
    }

    private static void enqueue(String reference, Set<String> seen, Queue<String> todo) {
        String path = reference.replaceFirst("^https://jcast\\.dev(?=/)", "").replaceFirst("[?#].*$", "");
        if (path.startsWith("/") && !path.startsWith("//") && seen.add(path)) {
            todo.add(path);
        }
    }

    @Test
    @DisplayName("A2: a build without an expected image stops the publication and names the missing file")
    void missingExpectedFile() throws Exception {
        write(build.resolve("index.html"), "<html></html>");
        ScriptRunner.Result result = verify(build);
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.err()).contains("missing expected file: " + build.resolve("images/avatars/maarten-casteels-avatar.webp"));
    }

    @Test
    @DisplayName("A2: a build that lacks one width of an episode thumbnail stops the publication")
    void missingWidth() throws Exception {
        saveSite(build);
        Files.delete(build.resolve("episodes/s01e01-professional-developer-what/thumbnail-1024w.webp"));
        ScriptRunner.Result result = verify(build);
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.err()).contains("missing expected file: " + build
                .resolve("episodes/s01e01-professional-developer-what/thumbnail-1024w.webp"));
    }

    @Test
    @DisplayName("Step 6, A2: every episode is checked, so a missing width of any episode stops the publication")
    void everyEpisodeIsChecked() throws Exception {
        saveSite(build);
        Item newest = released("episodes").getFirst();
        Path missing = build.resolve(newest.path().substring(1)).resolve("thumbnail-320w.jpg");
        assertThat(newest.path()).doesNotContain("s01e01");
        Files.delete(missing);
        ScriptRunner.Result result = verify(build);
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.err()).contains("missing expected file: " + missing);
    }

    @Test
    @DisplayName("Step 6, BR-012: the redirect page at the alias of a moved episode is no episode and has no images")
    void aliasRedirectIsNoEpisode() throws Exception {
        saveSite(build);
        write(build.resolve("episodes/s01e99-old-name/index.html"), """
                <!DOCTYPE html><html><head>
                <meta http-equiv="refresh" content="0; url=https://jcast.dev/episodes/s01e01-professional-developer-what/">
                </head></html>
                """);
        ScriptRunner.Result result = verify(build);
        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
    }

    @Test
    @DisplayName("Step 6: the site as generated has every expected image and the right social media images")
    void generatedSitePasses() throws Exception {
        saveSite(build);
        ScriptRunner.Result result = verify(build);
        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
        assertThat(result.out()).contains("image output verification passed");
    }
}
