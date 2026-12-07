package dev.jcast.site;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * For every episode and article, the last commit that changed what a reader of the page sees (UC-007 BR-009).
 * <p>
 * A commit can touch the files of a page without changing the page: a key only the build reads ({@code slug},
 * {@code section}, {@code aliases}...), show notes moved from {@code shownotes.md} into the page, a folder renamed, a
 * source file of the studio added. Dating the page at such a commit tells search engines it changed when it did not.
 * So every version of a page is reduced to what a reader sees, and only a commit that changes that counts:
 * <ul>
 * <li>the text, with show notes included and white space normalised;</li>
 * <li>the front matter that is shown: {@link #SHOWN};</li>
 * <li>the images the page shows, by their content: the images of the bundle, without the studio's source files and
 * without the social media image.</li>
 * </ul>
 * The history is read once, oldest first, following a page through renames.
 */
final class VisibleChanges {

    /** The front matter a reader sees, on the page, on its card or as the name of a person or topic. */
    static final Set<String> SHOWN = Set.of("title", "date", "description", "summary", "season", "episode", "special",
            "special_number", "special_label", "thumbnail_alt", "image_alt", "player", "guests", "hosts", "authors",
            "topics");

    /** Older spellings of shown keys, read as the key they became. */
    private static final Map<String, String> RENAMED = Map.of("guest", "guests", "author", "authors");

    private static final Pattern IMAGE = Pattern.compile("(?i)\\.(webp|png|jpe?g|gif|svg|avif)$");
    /** Kept in the bundle but never shown on the page: the studio's sources (UC-007 BR-001) and the social image. */
    private static final Pattern NOT_SHOWN = Pattern.compile("^(background\\.png|thumbnail-3000\\..*|instagram.*|social\\.png)$");
    private static final Pattern BUNDLE_FILE = Pattern.compile("^(.*/)?(episodes|blog)/([^/]+)/(.+)$");
    private static final Pattern SINGLE_PAGE = Pattern.compile("^(.*/)?(episodes|blog)/([^/_][^/]*)\\.md$");
    private static final Pattern FRONT_MATTER = Pattern.compile("\\A---\\R(.*?)\\R---\\R?(.*)\\z", Pattern.DOTALL);
    private static final Pattern SHOWNOTES = Pattern.compile("\\{\\{<\\s*shownotes(\\s+\"[^\"]*\")?\\s*>}}");
    /**
     * An image in the text, written in any of the ways the site has known: a Hugo shortcode, an HTML img, the Qute
     * picture partial or Markdown. Only its file and its alt text are what a reader gets.
     */
    private static final Pattern IMAGE_MARKUP = Pattern.compile(
            "\\{\\{<\\s*image\\b(.*?)>}}|<img\\b([^>]*)>|\\{#include\\s+partials/picture\\b(.*?)/?}|!\\[([^]]*)]\\(([^)\\s]+)[^)]*\\)",
            Pattern.DOTALL);
    private static final Pattern SRC = Pattern.compile("(?:\\bsrc=[\"']|picture\\(['\"])\\.?/?([^\"']+)");
    private static final Pattern ALT = Pattern.compile("\\balt=[\"']([^\"']*)[\"']");

    private VisibleChanges() {
    }

    /**
     * The date of the last visible change of every page, by its bundle folder as it is now ({@code
     * content/episodes/s01e01-x/}); empty when the history cannot be read.
     */
    static Map<String, ZonedDateTime> read(Path siteDir) {
        try {
            return new Reader(siteDir).run();
        } catch (IOException | RuntimeException noUsableHistory) {
            return Map.of();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Map.of();
        }
    }

    /** What a reader sees of one version of a page, comparable with {@code equals}; null when the page is absent. */
    static String reduce(String page, Set<String> images) {
        if (page == null) {
            return null;
        }
        Matcher parts = FRONT_MATTER.matcher(page);
        Map<String, Object> shown = new TreeMap<>();
        String body = page;
        if (parts.matches()) {
            body = parts.group(2);
            Object parsed = new Yaml(new SafeConstructor(new LoaderOptions())).load(parts.group(1));
            if (parsed instanceof Map<?, ?> frontMatter) {
                frontMatter.forEach((key, value) -> {
                    String name = RENAMED.getOrDefault(String.valueOf(key), String.valueOf(key));
                    if (SHOWN.contains(name) && value != null) {
                        shown.put(name, normalise(name, value));
                    }
                });
            }
        }
        body = IMAGE_MARKUP.matcher(body).replaceAll(image -> Matcher.quoteReplacement(image(image)));
        StringBuilder seen = new StringBuilder();
        shown.forEach((key, value) -> seen.append(key).append('=').append(value).append('\n'));
        seen.append(String.join(" ", body.strip().split("\\s+"))).append('\n');
        new TreeSet<>(images).forEach(id -> seen.append("image ").append(id).append('\n'));
        return seen.toString();
    }

    private static String image(MatchResult markup) {
        if (markup.group(5) != null) {
            return "[image " + markup.group(5).replaceFirst("^\\./", "") + " " + markup.group(4).strip() + "]";
        }
        String attributes = markup.group(1) != null ? markup.group(1)
                : markup.group(2) != null ? markup.group(2) : markup.group(3);
        Matcher src = SRC.matcher(attributes);
        Matcher alt = ALT.matcher(attributes);
        return "[image " + (src.find() ? src.group(1) : "") + " " + (alt.find() ? alt.group(1).strip() : "") + "]";
    }

    private static Object normalise(String key, Object value) {
        if (value instanceof Date date) {
            return date.toInstant().toString().substring(0, 10);
        }
        if (key.equals("date")) {
            return value.toString().substring(0, Math.min(10, value.toString().length()));
        }
        if (key.equals("guests") || key.equals("hosts") || key.equals("authors")) {
            // '- id: x' or '- x' or 'x': the same person
            List<String> ids = new ArrayList<>();
            for (Object person : value instanceof List<?> list ? list : List.of(value)) {
                ids.add(String.valueOf(person instanceof Map<?, ?> map ? map.get("id") : person).strip());
            }
            return ids;
        }
        return value instanceof String text ? text.strip() : value;
    }

    /** One pass over {@code git log --raw}, oldest first, with the blobs read through one {@code git cat-file}. */
    private static final class Reader {

        private final Path siteDir;
        /** Every file of the pages as it is after the current commit, by path, with its blob id. */
        private final Map<String, String> files = new HashMap<>();
        /**
         * Every page has its own number, which follows it through renames: the number of the page in a folder, and
         * the folder a page is in now. A folder that a page left is free for a new page with a new number.
         */
        private final Map<String, Integer> idOf = new HashMap<>();
        private final Map<Integer, String> folderOf = new HashMap<>();
        private final Map<Integer, String> lastSeen = new HashMap<>();
        private final Map<Integer, ZonedDateTime> changed = new HashMap<>();
        private Process cat;
        private InputStream blobs;
        private OutputStream requests;

        Reader(Path siteDir) {
            this.siteDir = siteDir;
        }

        Map<String, ZonedDateTime> run() throws IOException, InterruptedException {
            Process log = new ProcessBuilder("git", "log", "--reverse", "--raw", "-M", "--no-abbrev", "--relative",
                    "--format=@%aI", "--", ".").directory(siteDir.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            String history = new String(log.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (log.waitFor() != 0) {
                return Map.of();
            }
            cat = new ProcessBuilder("git", "cat-file", "--batch").directory(siteDir.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            blobs = new BufferedInputStream(cat.getInputStream());
            requests = cat.getOutputStream();
            try {
                ZonedDateTime commit = null;
                Set<Integer> touched = new TreeSet<>();
                for (String line : (history + "\n@").split("\n")) {
                    if (line.startsWith("@")) {
                        if (commit != null) {
                            compare(touched, commit);
                        }
                        touched.clear();
                        commit = line.length() > 1
                                ? ZonedDateTime.parse(line.substring(1), DateTimeFormatter.ISO_OFFSET_DATE_TIME) : null;
                    } else if (line.startsWith(":")) {
                        apply(line, touched);
                    }
                }
            } finally {
                requests.close();
                cat.destroy();
            }
            Map<String, ZonedDateTime> byFolderNow = new HashMap<>();
            folderOf.forEach((id, folder) -> {
                if (changed.containsKey(id) && hasPage(folder)) {
                    byFolderNow.put(folder, changed.get(id));
                }
            });
            return byFolderNow;
        }

        /** ':100644 100644 old new M\tpath' or ':... R100\told\tnew'. */
        private void apply(String line, Set<Integer> touched) {
            String[] fields = line.split("\t");
            String[] meta = fields[0].split(" ");
            String blob = meta[3];
            char status = meta[4].charAt(0);
            String path = fields[fields.length - 1];
            if (status == 'R') {
                String old = fields[1];
                files.remove(old);
                String from = page(old);
                String to = page(path);
                // the first file of a moved page moves the page; its other files find it there already
                if (from != null && to != null && !from.equals(to) && idOf.containsKey(from) && !idOf.containsKey(to)) {
                    int id = idOf.remove(from);
                    idOf.put(to, id);
                    folderOf.put(id, to);
                }
                if (from != null && idOf.containsKey(from)) {
                    touched.add(idOf.get(from));
                }
            }
            if (status == 'D') {
                files.remove(path);
            } else {
                files.put(path, blob);
            }
            String page = page(path);
            if (page != null) {
                touched.add(idOf.computeIfAbsent(page, folder -> {
                    int id = folderOf.size();
                    folderOf.put(id, folder);
                    return id;
                }));
            }
        }

        private void compare(Set<Integer> touched, ZonedDateTime commit) {
            for (int id : touched) {
                String seen = reduced(folderOf.get(id));
                if (!Objects.equals(seen, lastSeen.get(id))) {
                    changed.put(id, commit);
                }
                lastSeen.put(id, seen);
            }
        }

        private String reduced(String folder) {
            String main = mainFile(folder);
            if (main == null) {
                return null;
            }
            String text = new String(read(files.get(main)), StandardCharsets.UTF_8);
            String notes = files.get(folder + "shownotes.md");
            if (notes != null && SHOWNOTES.matcher(text).find()) {
                String shownotes = new String(read(notes), StandardCharsets.UTF_8);
                text = SHOWNOTES.matcher(text).replaceAll(Matcher.quoteReplacement(shownotes));
            }
            Set<String> images = new TreeSet<>();
            if (folder.endsWith("/")) {
                files.forEach((path, blob) -> {
                    String name = path.substring(path.lastIndexOf('/') + 1);
                    if (path.startsWith(folder) && IMAGE.matcher(name).find() && !NOT_SHOWN.matcher(name).matches()) {
                        images.add(blob); // the blob id stands for the content
                    }
                });
            }
            try {
                return reduce(text, images);
            } catch (RuntimeException unreadable) {
                // front matter that cannot be read: any change of the files counts, for this page only
                return "unreadable\n" + text + images;
            }
        }

        private boolean hasPage(String folder) {
            return mainFile(folder) != null;
        }

        private String mainFile(String folder) {
            String main = folder.endsWith("/") ? folder + "index.md" : folder;
            return files.containsKey(main) ? main : null;
        }

        /** The folder of a bundle file ('.../episodes/x/'), the file of a single-file page, or null. */
        private static String page(String path) {
            Matcher bundle = BUNDLE_FILE.matcher(path);
            if (bundle.matches()) {
                return (bundle.group(1) == null ? "" : bundle.group(1)) + bundle.group(2) + "/" + bundle.group(3) + "/";
            }
            Matcher single = SINGLE_PAGE.matcher(path);
            return single.matches() ? path : null;
        }

        private byte[] read(String blob) {
            try {
                requests.write((blob + "\n").getBytes(StandardCharsets.US_ASCII));
                requests.flush();
                String header = line();
                long size = Long.parseLong(header.split(" ")[2]);
                byte[] content = blobs.readNBytes((int) size);
                blobs.read(); // the newline after the content
                return content;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        private String line() throws IOException {
            StringBuilder line = new StringBuilder();
            for (int c = blobs.read(); c != '\n' && c != -1; c = blobs.read()) {
                line.append((char) c);
            }
            return line.toString();
        }
    }
}
