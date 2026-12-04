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

import static dev.jcast.site.ScriptRunner.write;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The front matter check (scripts/validate/Frontmatter.java), run as a process on a small fixture site: one valid
 * episode, one valid article, four topics and two people. Each test breaks one thing.
 */
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the front matter check")
class UC007FrontMatterCheckTest {

    private static final String EP = "content/episodes/s01e01-eerste/index.md";
    private static final String AR = "content/blog/2026-01-02-artikel/index.md";

    @TempDir
    Path site;

    @BeforeAll
    static void needsJbang() {
        // JUnit assumption: AssertJ cannot skip a test; the check is a JBang script, skipped when JBang is absent.
        Assumptions.assumeTrue(ScriptRunner.available("jbang", "version"), "jbang is not on the PATH");
    }

    @BeforeEach
    void validSite() throws IOException {
        write(site.resolve("data/topics.yaml"), """
                - id: ai
                  name: "AI"
                  description: "Over AI."
                - id: java
                  name: "Java"
                  description: "Over Java."
                - id: community
                  name: "Community"
                  description: "Over community."
                - id: testen
                  name: "Testen"
                  description: "Over testen."
                """);
        write(site.resolve("data/people/oumaima.yml"), "name: \"Oumaima\"\nimage: \"/images/avatars/o.webp\"\n");
        write(site.resolve("data/people/gast.yml"), "name: \"Gast\"\nimage: \"/images/avatars/o.webp\"\n");
        write(site.resolve("public/images/avatars/o.webp"), "x");
        episode("s01e01-eerste", episodeText("2026-01-05", "season: 1\nepisode: 1\n", "  - \"AI\"\n"));
        article("2026-01-02-artikel", articleText("2026-01-02", "2026-01-02-artikel", "  - \"Java\"\n"));
    }

    private static String episodeText(String date, String numbering, String topics) {
        return "---\ntitle: \"Een aflevering\"\ndescription: \"Beschrijving\"\ndate: " + date + "\n" + numbering
                + "thumbnail: \"thumbnail.webp\"\nplayer: \"https://share.transistor.fm/e/abc\"\nsection: episodes\n"
                + "guests:\n  - id: \"gast\"\nhosts:\n  - \"oumaima\"\ntopics:\n" + topics + "---\n\nTekst.\n";
    }

    private static String articleText(String date, String slug, String topics) {
        return "---\nslug: \"" + slug + "\"\ntitle: \"Een artikel\"\ndate: " + date + "\nimage: \"thumbnail.webp\"\n"
                + "authors:\n  - id: \"oumaima\"\ntopics:\n" + topics + "---\n\nTekst.\n";
    }

    private void episode(String folder, String text) throws IOException {
        write(site.resolve("content/episodes/" + folder + "/index.md"), text);
        write(site.resolve("content/episodes/" + folder + "/thumbnail.webp"), "x");
    }

    private void article(String folder, String text) throws IOException {
        write(site.resolve("content/blog/" + folder + "/index.md"), text);
        write(site.resolve("content/blog/" + folder + "/thumbnail.webp"), "x");
    }

    private ScriptRunner.Result check() throws IOException, InterruptedException {
        return ScriptRunner.jbang(site, "validate/Frontmatter.java");
    }

    private void edit(String file, String from, String to) throws IOException {
        Path path = site.resolve(file);
        String text = Files.readString(path);
        assertThat(text).as("fixture contains %s", from).contains(from);
        Files.writeString(path, text.replace(from, to));
    }

    @Test
    @DisplayName("Step 4: valid episodes and articles pass the check")
    void validContentPasses() throws Exception {
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("0 error(s)");
    }

    @Test
    @DisplayName("A5, BR-006: an unknown topic stops the publication and names the file")
    void unknownTopic() throws Exception {
        edit(EP, "\"AI\"", "\"Kwantum\"");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("Kwantum");
    }

    @Test
    @DisplayName("A5, BR-006: a key that is not known stops the publication")
    void unknownKey() throws Exception {
        edit(EP, "section: episodes", "section: episodes\ntitel: \"typo\"");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains(EP).contains("unknown key 'titel'");
    }

    @Test
    @DisplayName("A5, BR-006: a required key that is missing stops the publication")
    void requiredKeyMissing() throws Exception {
        edit(AR, "title: \"Een artikel\"\n", "");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + AR).contains("no title");
    }

    @Test
    @DisplayName("BR-006: three topics are allowed")
    void threeTopicsAreAllowed() throws Exception {
        edit(EP, "  - \"AI\"\n", "  - \"AI\"\n  - \"Java\"\n  - \"Community\"\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
    }

    @Test
    @DisplayName("A5, BR-006: four topics stop the publication")
    void fourTopics() throws Exception {
        edit(EP, "  - \"AI\"\n", "  - \"AI\"\n  - \"Java\"\n  - \"Community\"\n  - \"Testen\"\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP);
    }

    @Test
    @DisplayName("A5, BR-006: no topic stops the publication")
    void noTopics() throws Exception {
        edit(AR, "topics:\n  - \"Java\"\n", "");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + AR).contains("topics");
    }

    @Test
    @DisplayName("A5, BR-006: an episode folder that does not start with its season and episode code stops the publication")
    void episodeFolderWithWrongCode() throws Exception {
        episode("s01e07-verkeerd", episodeText("2026-02-05", "season: 1\nepisode: 2\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/episodes/s01e07-verkeerd/index.md").contains("s01e02-");
    }

    @Test
    @DisplayName("A5, BR-006: two episodes with the same number stop the publication")
    void duplicateEpisodeNumber() throws Exception {
        episode("s01e01-dubbel", episodeText("2026-02-05", "season: 1\nepisode: 1\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("season 1 episode 1");
    }

    @Test
    @DisplayName("A5, BR-006: an article whose slug differs from its folder stops the publication")
    void slugDiffersFromFolder() throws Exception {
        edit(AR, "slug: \"2026-01-02-artikel\"", "slug: \"iets-anders\"");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + AR).contains("slug");
    }

    @Test
    @DisplayName("A5, BR-006: an article folder that does not start with its date stops the publication")
    void articleFolderWithWrongDate() throws Exception {
        article("2026-03-03-ander", articleText("2026-03-04", "2026-03-03-ander", "  - \"Java\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/blog/2026-03-03-ander/index.md");
    }

    @Test
    @DisplayName("BR-006: a legacy difference (upper case in a folder name) is a warning and does not stop the publication")
    void legacyDifferenceIsAWarning() throws Exception {
        episode("s01e02-Hoofdletter", episodeText("2026-02-05", "season: 1\nepisode: 2\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("warning: content/episodes/s01e02-Hoofdletter/index.md")
                .contains("0 error(s)");
    }

    @Test
    @DisplayName("A5: every error is reported with the file it is in")
    void everyErrorIsReportedWithItsFile() throws Exception {
        edit(EP, "\"AI\"", "\"Kwantum\"");
        edit(AR, "\"Java\"", "\"Fysica\"");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("error: " + AR).contains("2 error(s)");
    }

    @Test
    @DisplayName("BR-005: a guest without a person profile stops the publication")
    void guestWithoutProfile() throws Exception {
        edit(EP, "id: \"gast\"", "id: \"onbekende\"");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("onbekende");
    }

    @Test
    @DisplayName("BR-005: a host without a person profile stops the publication")
    void hostWithoutProfile() throws Exception {
        edit(EP, "  - \"oumaima\"", "  - \"niemand\"");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("niemand");
    }

    @Test
    @DisplayName("BR-005: an author without a person profile stops the publication")
    void authorWithoutProfile() throws Exception {
        edit(AR, "id: \"oumaima\"", "id: \"niemand\"");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + AR).contains("niemand");
    }

    @Test
    @DisplayName("BR-004: a special has no episode number and passes without one")
    void specialWithoutEpisodeNumber() throws Exception {
        episode("special-een", episodeText("2026-02-05", "season: 1\nspecial: true\nspecial_number: 1\n",
                "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
    }

    @Test
    @DisplayName("A5, BR-004: a special with an episode number stops the publication")
    void specialWithEpisodeNumber() throws Exception {
        episode("special-een", episodeText("2026-02-05",
                "season: 1\nepisode: 3\nspecial: true\nspecial_number: 1\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/episodes/special-een/index.md");
    }

    @Test
    @DisplayName("A5, BR-004: an episode is never given number zero")
    void episodeNumberZero() throws Exception {
        episode("s01e00-nul", episodeText("2026-02-05", "season: 1\nepisode: 0\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/episodes/s01e00-nul/index.md");
    }
}
