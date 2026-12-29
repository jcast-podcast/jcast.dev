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
        person("oumaima", "Oumaima");
        person("gast", "Gast");
        episode("s01e01-eerste", episodeText("2026-01-05", "season: 1\nepisode: 1\n", "  - \"AI\"\n"));
        article("2026-01-02-artikel", articleText("2026-01-02", "2026-01-02-artikel", "  - \"Java\"\n"));
    }

    /** A person profile as UC-007 BR-013 wants it: named after the slug of the name, with the avatar named alike. */
    private void person(String slug, String name) throws IOException {
        write(site.resolve("data/people/" + slug + ".yml"),
                "name: \"" + name + "\"\nimage: \"/images/avatars/" + slug + "-avatar.webp\"\n");
        write(site.resolve("public/images/avatars/" + slug + "-avatar.webp"), "x");
    }

    private static String episodeText(String date, String numbering, String topics) {
        return "---\ntitle: \"Een aflevering\"\ndescription: \"Beschrijving\"\ndate: " + date + "\n" + numbering
                + "thumbnail: \"thumbnail.webp\"\nplayer: \"https://share.transistor.fm/e/abc\"\nsection: episodes\n"
                + "guests:\n  - id: \"gast\"\nhosts:\n  - \"oumaima\"\ntopics:\n" + topics + "---\n\n" + SHOW_NOTES;
    }

    /** An episode text as UC-002 BR-007 wants it, with a quick fire round. */
    private static final String SHOW_NOTES = """
            Een inleiding van twee zinnen. Met een gast.

            ## Show notes

            ### Wat komt aan bod?

            - Een eerste onderwerp
            - Een tweede onderwerp
            - Een derde onderwerp

            ### Het gesprek

            Het verhaal van de aflevering.

            ### Tools en bronnen

            - [Java](https://dev.java/): de taal waarover het gaat
            - [Een andere aflevering](/episodes/s01e01-eerste/): waar het eerder over ging

            ### Quick fire

            Vanaf 41:05 in de aflevering.

            - Koffie of thee? **Gast:** Koffie
            - Tabs of spaties? **Oumaima en Gast:** Spaties
            """;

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
    @DisplayName("A5, BR-006: an episode without a season stops the publication instead of being given one")
    void episodeWithoutSeason() throws Exception {
        episode("s01e02-zonder-seizoen", episodeText("2026-02-05", "episode: 2\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/episodes/s01e02-zonder-seizoen/index.md: no season");
    }

    @Test
    @DisplayName("A5, BR-006: a special without a season stops the publication too")
    void specialWithoutSeason() throws Exception {
        episode("special-zonder-seizoen", episodeText("2026-02-05", "special: true\nspecial_number: 1\n",
                "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/episodes/special-zonder-seizoen/index.md: no season");
    }

    @Test
    @DisplayName("A5, BR-004: an episode is never given number zero")
    void episodeNumberZero() throws Exception {
        episode("s01e00-nul", episodeText("2026-02-05", "season: 1\nepisode: 0\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/episodes/s01e00-nul/index.md");
    }

    // ------------------------------------------------------------------------------------------- BR-011

    private static final String TOPICS = "data/topics.yaml";
    private static final String GUEST = "data/people/gast.yml";

    @Test
    @DisplayName("A5, BR-011: a special number on an episode that is not a special stops the publication")
    void specialNumberOnlyForASpecial() throws Exception {
        edit(EP, "episode: 1\n", "episode: 1\nspecial_number: 2\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("special_number is only for a special");
    }

    @Test
    @DisplayName("A5, BR-011: two specials with the same special number stop the publication")
    void specialNumberIsUnique() throws Exception {
        episode("special-een", episodeText("2026-02-05", "season: 1\nspecial: true\nspecial_number: 1\n", "  - \"AI\"\n"));
        episode("special-twee", episodeText("2026-03-05", "season: 1\nspecial: true\nspecial_number: 1\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/episodes/special-twee/index.md").contains("special 1 is also");
    }

    @Test
    @DisplayName("A5, BR-011: a special without its special number stops the publication")
    void specialWithoutSpecialNumber() throws Exception {
        episode("special-een", episodeText("2026-02-05", "season: 1\nspecial: true\n", "  - \"AI\"\n"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: content/episodes/special-een/index.md").contains("no special_number");
    }

    @Test
    @DisplayName("A5, BR-011: an episode bundle without its thumbnail.webp stops the publication")
    void thumbnailIsRequired() throws Exception {
        Files.delete(site.resolve("content/episodes/s01e01-eerste/thumbnail.webp"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("no thumbnail.webp");
    }

    @Test
    @DisplayName("A5, BR-011: a player that is not an https address stops the publication")
    void playerIsHttps() throws Exception {
        edit(EP, "https://share.transistor.fm", "http://share.transistor.fm");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("player is not an https address");
    }

    @Test
    @DisplayName("BR-011: an episode broadcast without a player is a warning and does not stop the publication")
    void broadcastWithoutPlayerIsAWarning() throws Exception {
        edit(EP, "player: \"https://share.transistor.fm/e/abc\"\n", "");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("warning: " + EP).contains("no player").contains("0 error(s)");
    }

    @Test
    @DisplayName("A5, BR-011: a topic without a name stops the publication")
    void topicWithoutName() throws Exception {
        edit(TOPICS, "  name: \"Testen\"\n", "");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + TOPICS).contains("topic 'testen' has no name");
    }

    @Test
    @DisplayName("A5, BR-011: a topic without a description stops the publication")
    void topicWithoutDescription() throws Exception {
        edit(TOPICS, "  description: \"Over testen.\"\n", "");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + TOPICS).contains("topic 'testen' has no description");
    }

    @Test
    @DisplayName("A5, BR-011: a topic id that is not the address of its name stops the publication")
    void topicIdIsItsAddress() throws Exception {
        edit(TOPICS, "id: testen", "id: toetsen");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + TOPICS).contains("topic 'toetsen' is named 'Testen'");
    }

    @Test
    @DisplayName("A5, BR-011: a topic id that is listed twice stops the publication")
    void topicIdIsListedOnce() throws Exception {
        edit(TOPICS, "id: testen", "id: java");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + TOPICS).contains("topic 'java' is listed twice");
    }

    @Test
    @DisplayName("A5, BR-011: a person profile without a name stops the publication")
    void personWithoutName() throws Exception {
        edit(GUEST, "name: \"Gast\"\n", "");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + GUEST).contains("no name");
    }

    @Test
    @DisplayName("A5, BR-011: a person profile without an image stops the publication")
    void personWithoutImage() throws Exception {
        edit(GUEST, "image: \"/images/avatars/gast-avatar.webp\"\n", "");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + GUEST).contains("no image");
    }

    @Test
    @DisplayName("A5, BR-011: a person profile whose image does not exist stops the publication")
    void personImageMustExist() throws Exception {
        edit(GUEST, "/images/avatars/gast-avatar.webp", "/images/avatars/weg.webp");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + GUEST).contains("/images/avatars/weg.webp");
    }

    @Test
    @DisplayName("BR-011: a social profile that is not an https address is a warning and does not stop the publication")
    void socialProfileWithoutHttpsIsAWarning() throws Exception {
        Files.writeString(site.resolve(GUEST), Files.readString(site.resolve(GUEST))
                + "socials:\n  linkedin: \"http://linkedin.com/in/gast\"\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("warning: " + GUEST).contains("socials.linkedin is not an https address")
                .contains("0 error(s)");
    }

    @Test
    @DisplayName("A5, BR-011: an audio address, duration or language in the wrong form stops the publication")
    void recordingValuesInTheWrongForm() throws Exception {
        edit(EP, "topics:\n", "audio: \"http://a.example/x.mp3\"\nduration: \"long\"\nlanguage: \"English\"\ntopics:\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("audio is not an https address", "duration", "language must be a code");
    }

    // ---------------------------------------------------------------------------------------- BR-013 person profile

    @Test
    @DisplayName("BR-013: a profile named after the slug of the name passes, accents dropped, also with a host's own id")
    void profileNamedAfterTheSlugOfTheName() throws Exception {
        person("bjorn-de-craemer", "Björn De Craemer");
        Files.writeString(site.resolve("data/people/bjorn-de-craemer.yml"),
                Files.readString(site.resolve("data/people/bjorn-de-craemer.yml"))
                        + "id: \"https://jcast.dev/#person-bjorn-de-craemer\"\n");
        edit("data/people/oumaima.yml", "name:", "id: \"https://oumaima.example/#me\"\nname:");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("0 error(s)");
    }

    @Test
    @DisplayName("A5, BR-013: a profile whose file name is not the slug of the name stops the publication")
    void profileNotNamedAfterTheSlug() throws Exception {
        write(site.resolve("data/people/gast_twee.yml"),
                "name: \"Gast Twee\"\nimage: \"/images/avatars/gast-avatar.webp\"\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: data/people/gast_twee.yml")
                .contains("must be data/people/gast-twee.yml");
    }

    @Test
    @DisplayName("A5, BR-013: a profile in a .yaml file stops the publication")
    void profileInAYamlFile() throws Exception {
        Files.move(site.resolve(GUEST), site.resolve("data/people/gast.yaml"));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: data/people/gast.yaml").contains("must be data/people/gast.yml");
    }

    @Test
    @DisplayName("A5, BR-013: a portrait not named after the slug stops the publication")
    void portraitNotNamedAfterTheSlug() throws Exception {
        write(site.resolve("public/images/avatars/g.webp"), "x");
        edit(GUEST, "/images/avatars/gast-avatar.webp", "/images/avatars/g.webp");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + GUEST).contains("/images/avatars/gast-avatar");
    }

    @Test
    @DisplayName("A5, BR-013: a key a profile does not know, such as gender, stops the publication")
    void unknownProfileKey() throws Exception {
        Files.writeString(site.resolve(GUEST), Files.readString(site.resolve(GUEST)) + "gender: \"man\"\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + GUEST).contains("unknown key 'gender'");
    }

    @Test
    @DisplayName("A5, BR-013: a jcast.dev identifier that is not #person-<slug> stops the publication")
    void jcastIdentifierNotAfterTheSlug() throws Exception {
        Files.writeString(site.resolve(GUEST), Files.readString(site.resolve(GUEST))
                + "id: \"https://jcast.dev/#person-gast_oud\"\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + GUEST).contains("https://jcast.dev/#person-gast");
    }

    @Test
    @DisplayName("BR-013: a guest keeps the identifier of their own website")
    void guestKeepsOwnWebsiteIdentifier() throws Exception {
        Files.writeString(site.resolve(GUEST), Files.readString(site.resolve(GUEST))
                + "id: \"https://gast.example/#me\"\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("0 error(s)");
    }

    // ---------------------------------------------------------------------------------------- BR-012 aliases

    private ScriptRunner.Result checkWithAliases(String file, String... aliases) throws Exception {
        StringBuilder list = new StringBuilder("aliases:\n");
        for (String alias : aliases) {
            list.append("  - \"").append(alias).append("\"\n");
        }
        edit(file, "topics:\n", list + "topics:\n");
        return check();
    }

    @Test
    @DisplayName("BR-012: an episode and an article may keep their earlier addresses as aliases")
    void aliasesPass() throws Exception {
        edit(AR, "topics:\n", "aliases:\n  - \"/posts/artikel/\"\n  - \"/oud/artikel\"\ntopics:\n");
        ScriptRunner.Result result = checkWithAliases(EP, "/afleveringen/eerste/");
        assertThat(result.exitCode()).as(result.out()).isZero();
        assertThat(result.out()).contains("0 error(s)").doesNotContain("alias");
    }

    @Test
    @DisplayName("A5, BR-012: aliases that are not a list of addresses stop the publication")
    void aliasesAreAList() throws Exception {
        edit(EP, "topics:\n", "aliases: \"/oud/\"\ntopics:\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("aliases must list the earlier addresses");
    }

    @Test
    @DisplayName("A5, BR-012: the redirect keys Roq also knows (redirect_from) are not used: one way to write an alias")
    void onlyTheAliasesKey() throws Exception {
        edit(EP, "topics:\n", "redirect_from:\n  - \"/oud/\"\ntopics:\n");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("unknown key 'redirect_from'");
    }

    @Test
    @DisplayName("A5, BR-012: an alias that is not a path of this site stops the publication")
    void aliasIsAPathOfThisSite() throws Exception {
        ScriptRunner.Result result = checkWithAliases(EP, "oud/eerste/", "https://jcast.dev/oud/", "//oud/", "/");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP)
                .contains("alias 'oud/eerste/' is not a path of this site")
                .contains("alias 'https://jcast.dev/oud/' is not a path of this site")
                .contains("alias '//oud/' is not a path of this site")
                .contains("alias '/' is not a path of this site")
                .contains("4 error(s)");
    }

    @Test
    @DisplayName("A5, BR-012: an alias with a space, a query or an anchor stops the publication")
    void aliasHasOnlyPathCharacters() throws Exception {
        ScriptRunner.Result result = checkWithAliases(EP, "/oud eerste/", "/oud?p=1", "/oud#top");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("alias '/oud eerste/' holds characters other than")
                .contains("alias '/oud?p=1' holds characters other than")
                .contains("alias '/oud#top' holds characters other than").contains("3 error(s)");
    }

    @Test
    @DisplayName("A5, BR-012: an alias with a file extension stops the publication, as the live site would not redirect it")
    void aliasWithoutFileExtension() throws Exception {
        ScriptRunner.Result result = checkWithAliases(EP, "/oud/eerste.html");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains("alias '/oud/eerste.html' has a file extension");
    }

    @Test
    @DisplayName("A5, BR-012: an alias that is the page's own address stops the publication")
    void aliasIsNotTheOwnAddress() throws Exception {
        ScriptRunner.Result result = checkWithAliases(EP, "/episodes/s01e01-eerste");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP)
                .contains("alias '/episodes/s01e01-eerste' is the page's own address");
    }

    @Test
    @DisplayName("A5, BR-012: an alias that is the address of another page stops the publication")
    void aliasIsNotTheAddressOfAnotherPage() throws Exception {
        write(site.resolve("content/about.html"), "---\ntitle: Over\n---\n");
        ScriptRunner.Result result = checkWithAliases(EP, "/blog/2026-01-02-artikel/", "/topics/java/", "/about",
                "/blog/", "/episodes", "/topics/");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out())
                .contains("alias '/blog/2026-01-02-artikel/' is the address of " + AR)
                .contains("alias '/topics/java/' is the address of a page of the site")
                .contains("alias '/about' is the address of a page of the site")
                .contains("alias '/blog/' is the address of a page of the site")
                .contains("alias '/episodes' is the address of a page of the site")
                .contains("alias '/topics/' is the address of a page of the site")
                .contains("6 error(s)");
    }

    @Test
    @DisplayName("A5, BR-012: one alias on two pages stops the publication, with or without the closing slash")
    void aliasIsUsedOnce() throws Exception {
        edit(AR, "topics:\n", "aliases:\n  - \"/oud\"\ntopics:\n");
        ScriptRunner.Result result = checkWithAliases(EP, "/oud/");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("alias /oud/ is also").contains("1 error(s)");
    }

    @Test
    @DisplayName("A5, BR-012: an alias of a draft that a released page also has stops the publication now, not on the day the draft goes live")
    void aliasOfADraftIsCheckedToo() throws Exception {
        article("2026-01-03-concept", articleText("2026-01-03", "2026-01-03-concept", "  - \"Java\"\n")
                .replace("topics:\n", "draft: true\naliases:\n  - \"/oud/\"\ntopics:\n"));
        ScriptRunner.Result result = checkWithAliases(EP, "/oud/");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("alias /oud/ is also").contains("2026-01-03-concept")
                .contains("1 error(s)");
    }
    @Test
    @DisplayName("BR-014: an episode without a quick fire round passes the check")
    void episodeWithoutQuickFire() throws Exception {
        String text = Files.readString(site.resolve(EP));
        Files.writeString(site.resolve(EP), text.substring(0, text.indexOf("### Quick fire")));
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
    }

    @Test
    @DisplayName("A5, BR-014: an episode without show notes stops the publication")
    void episodeWithoutShowNotes() throws Exception {
        String text = Files.readString(site.resolve(EP));
        Files.writeString(site.resolve(EP), text.substring(0, text.indexOf("## Show notes")));
        assertFails("no ## Show notes section");
    }

    @Test
    @DisplayName("A5, BR-014: an episode without introduction stops the publication")
    void episodeWithoutIntroduction() throws Exception {
        edit(EP, "Een inleiding van twee zinnen. Met een gast.\n", "");
        assertFails("no introduction before ## Show notes");
    }

    @Test
    @DisplayName("A5, BR-014: the parts of the show notes in another order stop the publication")
    void partsInAnotherOrder() throws Exception {
        edit(EP, "### Het gesprek\n\nHet verhaal van de aflevering.\n\n", "");
        edit(EP, "### Quick fire", "### Het gesprek\n\nHet verhaal van de aflevering.\n\n### Quick fire");
        assertFails("the show notes have [Wat komt aan bod?, Tools en bronnen, Het gesprek, Quick fire]");
    }

    @Test
    @DisplayName("A5, BR-014: a missing part of the show notes stops the publication")
    void missingPart() throws Exception {
        edit(EP, "### Tools en bronnen\n", "");
        assertFails("the show notes have [Wat komt aan bod?, Het gesprek, Quick fire]");
    }

    @Test
    @DisplayName("A5, BR-014: another heading stops the publication")
    void otherHeading() throws Exception {
        edit(EP, "### Tools en bronnen", "### Zijsporen\n\n- [Iets](https://example.org/): uitleg\n\n### Tools en bronnen");
        assertFails("heading '### Zijsporen' is not one of the show notes");
    }

    @Test
    @DisplayName("A5, BR-014: a timestamp in front of a topic stops the publication")
    void topicWithTimestamp() throws Exception {
        edit(EP, "- Een eerste onderwerp", "- **03:27** Een eerste onderwerp");
        assertFails("a topic has no timestamp");
    }

    @Test
    @DisplayName("A5, BR-014: fewer than three topics stop the publication")
    void tooFewTopics() throws Exception {
        edit(EP, "- Een derde onderwerp\n", "");
        assertFails("Wat komt aan bod? lists 2 topics, at least 3");
    }

    @Test
    @DisplayName("A5, BR-014: a link without a note on why it came up stops the publication")
    void resourceWithoutNote() throws Exception {
        edit(EP, "- [Java](https://dev.java/): de taal waarover het gaat", "- [Java](https://dev.java/)");
        assertFails("a resource is '- [name](https://...): why it came up'");
    }

    @Test
    @DisplayName("A5, BR-014: a quick fire round without its start time stops the publication")
    void quickFireWithoutStart() throws Exception {
        edit(EP, "Vanaf 41:05 in de aflevering.\n", "");
        assertFails("Quick fire starts with 'Vanaf mm:ss in de aflevering.', or 'Vanaf h:mm:ss in de aflevering.'"
                + " from one hour");
    }

    @Test
    @DisplayName("BR-014: a quick fire round that starts after one hour passes the check")
    void quickFireAfterOneHour() throws Exception {
        edit(EP, "Vanaf 41:05 in de aflevering.", "Vanaf 1:05:12 in de aflevering.");
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isZero();
    }

    @Test
    @DisplayName("A5, BR-014: a quick fire start with minutes past 59 stops the publication")
    void quickFireStartWithMinutesPastTheHour() throws Exception {
        edit(EP, "Vanaf 41:05 in de aflevering.", "Vanaf 65:12 in de aflevering.");
        assertFails("Quick fire starts with 'Vanaf mm:ss in de aflevering.', or 'Vanaf h:mm:ss in de aflevering.'"
                + " from one hour");
    }

    @Test
    @DisplayName("A5, BR-014: a quick fire answer without who gave it stops the publication")
    void quickFireAnswerWithoutName() throws Exception {
        edit(EP, "- Koffie of thee? **Gast:** Koffie", "- Koffie of thee? Koffie");
        assertFails("a quick fire question is '- question? **Name:** answer'");
    }

    @Test
    @DisplayName("A5, BR-014: a table stops the publication, as it does not fit on a phone")
    void table() throws Exception {
        edit(EP, "- Koffie of thee? **Gast:** Koffie", "| Vraag | Gast |\n|---|---|\n| Koffie of thee? | Koffie |");
        assertFails("a table in the text");
    }

    private void assertFails(String message) throws Exception {
        ScriptRunner.Result result = check();
        assertThat(result.exitCode()).as(result.out()).isEqualTo(1);
        assertThat(result.out()).contains("error: " + EP).contains(message);
    }
}
