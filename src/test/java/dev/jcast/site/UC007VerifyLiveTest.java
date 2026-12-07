package dev.jcast.site;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * scripts/verify-live.sh against a local server that plays the live site: it answers an address with the file of the
 * folder {@code live/}, as CloudFront answers with what S3 holds, and stale pages can be put there by hand.
 */
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the live site serves the build")
class UC007VerifyLiveTest {

    @TempDir
    Path folder;

    private Path build;
    private Path live;
    private HttpServer server;
    private final AtomicInteger requests = new AtomicInteger();

    @BeforeEach
    void site() throws IOException {
        build = folder.resolve("roq");
        live = folder.resolve("live");
        write(build.resolve("sitemap.xml"), "<urlset><url><loc>https://jcast.dev/</loc></url>"
                + "<url><loc>https://jcast.dev/episodes/s01e01-eerste/</loc></url></urlset>");
        write(build.resolve("index.html"), "home");
        write(build.resolve("episodes/s01e01-eerste/index.html"), "episode");
        write(build.resolve("index.xml"), "<rss/>");
        write(build.resolve("robots.txt"), "User-agent: *");
        write(build.resolve("e84f00293ef64def8fe98ebc539f3ae7.txt"), "e84f00293ef64def8fe98ebc539f3ae7");
        copy(build, live);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            String path = exchange.getRequestURI().getPath();
            Path file = live.resolve(path.substring(1) + (path.endsWith("/") ? "index.html" : ""));
            byte[] body = Files.isRegularFile(file) ? Files.readAllBytes(file) : "not found".getBytes();
            exchange.sendResponseHeaders(Files.isRegularFile(file) ? 200 : 404, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private ScriptRunner.Result verify(String timeout) throws Exception {
        Map<String, String> env = new HashMap<>(Map.of("OUTPUT_DIR", build.toString(),
                "BASE_URL", "http://127.0.0.1:" + server.getAddress().getPort(), "TIMEOUT_SECONDS", timeout,
                "INTERVAL_SECONDS", "1", "GITHUB_STEP_SUMMARY", summary().toString()));
        return ScriptRunner.run(Path.of("").toAbsolutePath(), env, List.of("bash", "scripts/verify-live.sh"));
    }

    private Path summary() {
        return folder.resolve("summary.md");
    }

    @Test
    @DisplayName("Step 8: when the live site serves the build, every page, the sitemap, the feed and the files at the root are compared once and found equal")
    void liveSiteServesTheBuild() throws Exception {
        ScriptRunner.Result result = verify("10");
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("serves this build: 6 addresses match");
        assertThat(requests).hasValue(6);
        assertThat(Files.readString(summary())).contains("### Live site").contains("all 6 addresses match the build");
    }

    @Test
    @DisplayName("Step 8: a page the cache still serves in its previous version is asked again until it is the build's")
    void waitsForTheCache() throws Exception {
        write(live.resolve("episodes/s01e01-eerste/index.html"), "the previous episode page");
        Thread refresh = Thread.ofVirtual().start(() -> {
            try {
                Thread.sleep(1500);
                write(live.resolve("episodes/s01e01-eerste/index.html"), "episode");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        ScriptRunner.Result result = verify("20");
        refresh.join();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("1 of 6 addresses differ").contains("serves this build");
    }

    @Test
    @DisplayName("A11: when the live site still differs at the end, the publication fails and names every address that differs")
    void stillDifferentFails() throws Exception {
        write(live.resolve("index.html"), "the previous home page");
        Files.delete(live.resolve("e84f00293ef64def8fe98ebc539f3ae7.txt"));
        ScriptRunner.Result result = verify("1");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("2 of 6 addresses still differ")
                .contains("- / (still the previous version)")
                .contains("- /e84f00293ef64def8fe98ebc539f3ae7.txt (no answer)");
        assertThat(Files.readString(summary())).contains("so search engines are not told")
                .contains("- / (still the previous version)");
    }

    @Test
    @DisplayName("A11: without a built sitemap there is nothing to compare with, and the publication fails")
    void noBuildFails() throws Exception {
        Files.delete(build.resolve("sitemap.xml"));
        ScriptRunner.Result result = verify("1");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("there is no build to compare with");
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static void copy(Path from, Path to) throws IOException {
        try (var files = Files.walk(from)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Path target = to.resolve(from.relativize(file).toString());
                Files.createDirectories(target.getParent());
                Files.copy(file, target);
            }
        }
    }
}
