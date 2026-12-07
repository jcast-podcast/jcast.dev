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
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.jcast.site.ScriptRunner.write;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The sitemap's date of an episode or article is its last change a reader can see (UC-007 BR-009): the history of a
 * small repository, one commit a day, where each test adds commits that do or do not change what a reader sees.
 */
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the last visible change of a page")
class UC007VisibleChangesTest {

    private static final String BUNDLE = "content/episodes/s01e01-eerste/";
    private static final String PAGE = """
            ---
            title: "Eerste"
            date: 2026-01-05
            season: 1
            episode: 1
            section: episodes
            topics:
              - "Java"
            ---

            Tekst van de aflevering.

            {{< shownotes >}}
            """;

    @TempDir
    Path repository;

    private int day;

    @BeforeAll
    static void needsGit() {
        // JUnit assumption: AssertJ cannot skip a test; the history is read with git.
        Assumptions.assumeTrue(ScriptRunner.available("git", "--version"), "git is not on the PATH");
    }

    @BeforeEach
    void firstVersion() throws Exception {
        git("init", "-q");
        git("config", "user.email", "test@example.org");
        git("config", "user.name", "Test");
        write(repository.resolve(BUNDLE + "index.md"), PAGE);
        write(repository.resolve(BUNDLE + "shownotes.md"), "## Show notes\n\n- Een link\n");
        write(repository.resolve(BUNDLE + "thumbnail.webp"), "beeld 1");
        commit();
    }

    private ScriptRunner.Result git(String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        String date = "2026-02-%02dT10:00:00+01:00".formatted(day + 1);
        return ScriptRunner.run(repository, Map.of("GIT_AUTHOR_DATE", date, "GIT_COMMITTER_DATE", date), command);
    }

    /** Commits everything, a day after the previous commit, and returns that day. */
    private ZonedDateTime commit() throws Exception {
        git("add", "-A");
        git("commit", "-q", "-m", "change " + day);
        ZonedDateTime date = ZonedDateTime.parse("2026-02-%02dT10:00:00+01:00".formatted(day + 1));
        day++;
        return date;
    }

    private void edit(String file, String from, String to) throws IOException {
        Path path = repository.resolve(file);
        String text = Files.readString(path);
        assertThat(text).as("%s contains %s", file, from).contains(from);
        Files.writeString(path, text.replace(from, to));
    }

    private ZonedDateTime lastVisibleChange(String bundle) {
        return VisibleChanges.read(repository).get(bundle);
    }

    @Test
    @DisplayName("BR-009: a page is dated at the commit that made it")
    void datedAtItsFirstCommit() {
        assertThat(lastVisibleChange(BUNDLE)).isEqualTo(ZonedDateTime.parse("2026-02-01T10:00:00+01:00"));
    }

    @Test
    @DisplayName("BR-009: commits that only touch the files of a page, not what a reader sees, leave its date alone")
    void invisibleChangesLeaveTheDate() throws Exception {
        ZonedDateTime made = lastVisibleChange(BUNDLE);
        // keys only the build reads
        edit(BUNDLE + "index.md", "section: episodes\n",
                "section: episodes\nslug: \"s01e01-eerste\"\ntransistor_id: \"123\"\naliases:\n  - \"/oud/\"\n");
        commit();
        // the show notes move from shownotes.md into the page
        String notes = Files.readString(repository.resolve(BUNDLE + "shownotes.md"));
        edit(BUNDLE + "index.md", "{{< shownotes >}}", notes);
        Files.delete(repository.resolve(BUNDLE + "shownotes.md"));
        commit();
        // white space, and the studio's source files and the social image, which the page does not show
        edit(BUNDLE + "index.md", "Tekst van de aflevering.", "Tekst   van de\naflevering.");
        write(repository.resolve(BUNDLE + "background.png"), "bron");
        write(repository.resolve(BUNDLE + "social.png"), "sociaal");
        commit();
        // a person written as '- id: x' instead of '- x', the same person
        edit(BUNDLE + "index.md", "topics:", "hosts:\n  - \"maarten\"\ntopics:");
        ZonedDateTime hosts = commit();
        edit(BUNDLE + "index.md", "  - \"maarten\"", "  - id: \"maarten\"");
        commit();

        assertThat(lastVisibleChange(BUNDLE)).as("only the host added was visible").isEqualTo(hosts).isAfter(made);
    }

    @Test
    @DisplayName("BR-009: a page that moves to another folder keeps its date, under its new folder")
    void renameKeepsTheDate() throws Exception {
        ZonedDateTime made = lastVisibleChange(BUNDLE);
        git("mv", BUNDLE, "content/episodes/s01e01-eerste-aflevering");
        commit();
        Map<String, ZonedDateTime> dates = VisibleChanges.read(repository);
        assertThat(dates).doesNotContainKey(BUNDLE)
                .containsEntry("content/episodes/s01e01-eerste-aflevering/", made);
    }

    @Test
    @DisplayName("BR-009: an image written another way (shortcode, img, picture partial, Markdown) is the same image")
    void imageMarkupIsNotAChange() throws Exception {
        edit(BUNDLE + "index.md", "Tekst van de aflevering.",
                "Tekst van de aflevering.\n\n{{< image src=\"foto.png\" alt=\"De studio\" style=\"width: 100%\" >}}");
        ZonedDateTime added = commit();
        edit(BUNDLE + "index.md", "{{< image src=\"foto.png\" alt=\"De studio\" style=\"width: 100%\" >}}",
                "<img src=\"foto.png\" alt=\"De studio\" loading=\"lazy\">");
        commit();
        edit(BUNDLE + "index.md", "<img src=\"foto.png\" alt=\"De studio\" loading=\"lazy\">",
                "{#include partials/picture img=page.picture('foto.png') alt=\"De studio\" class=\"\" /}");
        commit();
        edit(BUNDLE + "index.md", "{#include partials/picture img=page.picture('foto.png') alt=\"De studio\" class=\"\" /}",
                "![De studio](foto.png)");
        commit();
        assertThat(lastVisibleChange(BUNDLE)).isEqualTo(added);

        edit(BUNDLE + "index.md", "![De studio](foto.png)", "![De opnamestudio](foto.png)");
        assertThat(lastVisibleChange(BUNDLE)).as("not committed yet").isEqualTo(added);
        ZonedDateTime alt = commit();
        assertThat(lastVisibleChange(BUNDLE)).as("another alt text is read aloud").isEqualTo(alt);
    }

    @Test
    @DisplayName("BR-009: a change a reader sees dates the page: the text, a shown key, an image")
    void visibleChangesDateThePage() throws Exception {
        edit(BUNDLE + "index.md", "Tekst van de aflevering.", "Tekst van de aflevering, herschreven.");
        ZonedDateTime text = commit();
        assertThat(lastVisibleChange(BUNDLE)).as("text").isEqualTo(text);

        edit(BUNDLE + "shownotes.md", "- Een link", "- Een andere link");
        ZonedDateTime notes = commit();
        assertThat(lastVisibleChange(BUNDLE)).as("show notes").isEqualTo(notes);

        edit(BUNDLE + "index.md", "  - \"Java\"", "  - \"Java\"\n  - \"AI\"");
        ZonedDateTime topics = commit();
        assertThat(lastVisibleChange(BUNDLE)).as("topics").isEqualTo(topics);

        edit(BUNDLE + "index.md", "date: 2026-01-05", "date: 2026-01-06");
        ZonedDateTime date = commit();
        assertThat(lastVisibleChange(BUNDLE)).as("date").isEqualTo(date);

        write(repository.resolve(BUNDLE + "thumbnail.webp"), "beeld 2");
        ZonedDateTime image = commit();
        assertThat(lastVisibleChange(BUNDLE)).as("a new thumbnail").isEqualTo(image);
    }

    @Test
    @DisplayName("BR-009: only the shown front matter counts")
    void shownKeys() {
        assertThat(VisibleChanges.SHOWN).contains("title", "date", "description", "summary", "topics", "guests",
                "hosts", "authors", "player", "thumbnail_alt", "image_alt", "special_label")
                .doesNotContain("slug", "section", "aliases", "transistor_id", "social_image", "draft", "thumbnail",
                        "image");
        assertThat(VisibleChanges.reduce("---\ntitle: a\nslug: b\n---\nTekst", Set.of()))
                .isEqualTo(VisibleChanges.reduce("---\ntitle: a\nslug: c\naliases: [\"/x/\"]\n---\n Tekst ", Set.of()));
    }

    @Test
    @DisplayName("BR-009: the studio's other source files (instagram, the 3000 px thumbnail) are not shown, so they leave the date")
    void studioSourcesLeaveTheDate() throws Exception {
        ZonedDateTime made = lastVisibleChange(BUNDLE);
        write(repository.resolve(BUNDLE + "instagram-1080.png"), "insta");
        write(repository.resolve(BUNDLE + "thumbnail-3000.png"), "groot");
        commit();
        assertThat(lastVisibleChange(BUNDLE)).isEqualTo(made);
    }

    @Test
    @DisplayName("BR-009: show notes behind the shortcode with an argument are part of the text as well")
    void shownotesWithArgument() throws Exception {
        edit(BUNDLE + "index.md", "{{< shownotes >}}", "{{< shownotes \"s01e01-eerste\" >}}");
        commit();
        ZonedDateTime made = ZonedDateTime.parse("2026-02-01T10:00:00+01:00");
        assertThat(lastVisibleChange(BUNDLE)).as("the same show notes").isEqualTo(made);
        edit(BUNDLE + "shownotes.md", "- Een link", "- Een nieuwe link");
        ZonedDateTime notes = commit();
        assertThat(lastVisibleChange(BUNDLE)).as("other show notes").isEqualTo(notes);
    }

    @Test
    @DisplayName("BR-009: a new page in the folder a renamed page left has its own date, and the renamed page keeps its own")
    void newPageInTheFolderOfARenamedOne() throws Exception {
        ZonedDateTime made = lastVisibleChange(BUNDLE);
        git("mv", BUNDLE, "content/episodes/s01e01-nieuw");
        commit();
        write(repository.resolve(BUNDLE + "index.md"), PAGE.replace("Eerste", "Een andere pagina"));
        ZonedDateTime other = commit();
        Map<String, ZonedDateTime> dates = VisibleChanges.read(repository);
        assertThat(dates).containsEntry("content/episodes/s01e01-nieuw/", made).containsEntry(BUNDLE, other);
    }

    @Test
    @DisplayName("BR-009: a page whose front matter cannot be read counts every change of its files, and no other page suffers")
    void unreadableFrontMatter() throws Exception {
        String other = "content/blog/2026-01-02-artikel/";
        write(repository.resolve(other + "index.md"), "---\ntitle: \"Artikel\"\ndate: 2026-01-02\n---\nTekst.\n");
        ZonedDateTime article = commit();
        edit(BUNDLE + "index.md", "title: \"Eerste\"", "title: [\"Eerste\"");
        ZonedDateTime broken = commit();
        edit(BUNDLE + "index.md", "Tekst van de aflevering.", "Tekst   van de aflevering.");
        ZonedDateTime spaces = commit();
        Map<String, ZonedDateTime> dates = VisibleChanges.read(repository);
        assertThat(dates.get(BUNDLE)).as("unreadable: even white space counts").isEqualTo(spaces).isAfter(broken);
        assertThat(dates.get(other)).as("the other page keeps its date").isEqualTo(article);
    }

    @Test
    @DisplayName("BR-009: without history (no repository) there is no date to read, and the sitemap falls back")
    void noHistory(@TempDir Path elsewhere) {
        assertThat(VisibleChanges.read(elsewhere)).isEmpty();
    }
}
