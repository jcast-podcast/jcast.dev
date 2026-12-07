package dev.jcast.site;

import io.quarkiverse.roq.frontmatter.runtime.model.DocumentPage;
import io.quarkiverse.roq.frontmatter.runtime.model.Page;
import io.quarkiverse.roq.frontmatter.runtime.model.Site;
import io.quarkiverse.roq.frontmatter.runtime.model.SourceFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * When a page last changed, for the sitemap's {@code lastmod} (UC-007 BR-009).
 * <p>
 * Roq takes the page date, or the time of the build for a page without one, and on a fresh checkout every file is as
 * new as the checkout. A sitemap where every page changed at every deploy tells search engines nothing. Here the date
 * is the last commit that changed the page:
 * <ul>
 * <li>an episode or article: the last commit that changed what a reader sees of it ({@link VisibleChanges}), never
 * before its own date; a commit that only touched its files, such as a key only the build reads, does not count;</li>
 * <li>a topic page, the home page and the lists: the newest episode or article they show;</li>
 * <li>any other page: the last commit of its source file.</li>
 * </ul>
 * Without git history (no repository, or a file not committed yet) a page falls back to its own date, or has no
 * {@code lastmod} at all, which the sitemap protocol allows. A shallow clone dates everything at its one commit, so
 * deploy.yml checks out the full history.
 */
public final class LastModified {

    private static final Map<Path, Map<String, ZonedDateTime>> HISTORY = new ConcurrentHashMap<>();
    private static final Map<Path, Map<String, ZonedDateTime>> VISIBLE = new ConcurrentHashMap<>();

    private LastModified() {
    }

    /** The date for the sitemap, or null when there is none worth stating. */
    public static ZonedDateTime of(Page page) {
        if (Content.isEpisode(page) || Content.isBlogPost(page)) {
            return document(page);
        }
        Site site = page.site();
        if (Content.isTopic(page)) {
            Content.TopicItems items = Content.itemsAbout(site, page.data().getString("id"));
            return newest(Stream.concat(items.episodes().stream(), items.posts().stream()).toList());
        }
        String path = page.url().path();
        if (Content.isHome(page) || path.startsWith("/topics/")) {
            return newest(Stream.concat(Content.newestFirst(site, Content.EPISODES).stream(),
                    Content.newestFirst(site, Content.BLOG).stream()).toList());
        }
        if (path.startsWith("/episodes/")) {
            return newest(Content.newestFirst(site, Content.EPISODES));
        }
        if (path.startsWith("/blog/")) {
            return newest(Content.newestFirst(site, Content.BLOG));
        }
        SourceFile source = page.source().file();
        return lastCommit(Path.of(source.siteDirPath()), source.relativePath());
    }

    private static ZonedDateTime document(Page page) {
        SourceFile source = page.source().file();
        String file = source.relativePath().replace('\\', '/');
        // a bundle is its folder; a page that is one file is that file
        String bundle = file.endsWith("/index.md") ? file.substring(0, file.length() - "index.md".length()) : file;
        Path siteDir = Path.of(source.siteDirPath());
        ZonedDateTime commit = VISIBLE.computeIfAbsent(siteDir, VisibleChanges::read).get(bundle);
        if (commit == null) {
            // no usable history for the page: the last commit of its files, as before
            commit = lastCommit(siteDir, bundle);
        }
        ZonedDateTime date = page.date();
        if (commit == null || (date != null && date.isAfter(commit))) {
            return date;
        }
        return commit;
    }

    private static ZonedDateTime newest(Collection<? extends DocumentPage> pages) {
        return pages.stream().map(LastModified::document).filter(Objects::nonNull)
                .max(ZonedDateTime::compareTo).orElse(null);
    }

    /** The last commit touching a file, or anything under a folder when the path ends with a slash. */
    static ZonedDateTime lastCommit(Path siteDir, String path) {
        Map<String, ZonedDateTime> history = HISTORY.computeIfAbsent(siteDir, LastModified::readHistory);
        if (!path.endsWith("/")) {
            return history.get(path);
        }
        return history.entrySet().stream().filter(e -> e.getKey().startsWith(path)).map(Map.Entry::getValue)
                .max(ZonedDateTime::compareTo).orElse(null);
    }

    /**
     * One pass over the history: for every file, the date of the newest commit that touched it. The author date, not
     * the committer date: trunk only takes rebased commits, and a rebase gives every commit a new committer date.
     */
    private static Map<String, ZonedDateTime> readHistory(Path siteDir) {
        Map<String, ZonedDateTime> history = new HashMap<>();
        List<String> command = List.of("git", "log", "--relative", "--name-only", "--format=@%aI", "--", ".");
        try {
            Process git = new ProcessBuilder(command).directory(siteDir.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            ZonedDateTime commit = null;
            for (String line : new String(git.getInputStream().readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (line.startsWith("@")) {
                    commit = ZonedDateTime.parse(line.substring(1), DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                } else if (!line.isBlank() && commit != null) {
                    // The log runs newest first, so the first date seen for a file is its last change.
                    history.putIfAbsent(line.strip(), commit);
                }
            }
            git.waitFor();
        } catch (IOException | DateTimeParseException noUsableHistory) {
            return Map.of();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Map.of();
        }
        return history;
    }
}
