///usr/bin/env jbang "$0" "$@" ; exit $?
//DEPS org.yaml:snakeyaml:2.5
//JAVA 25+

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks the front matter of every episode and blog article, and the data files they point at, before Roq builds the
 * site. The site renders a page with a typo in a key, a guest id without a profile or a topic without a description
 * without complaint, so these mistakes only show on the live site; this script turns them into a failed check.
 *
 * <p>This is step 4 of UC-007 Publish Content: its rules are UC-007 BR-004, BR-005, BR-006, BR-011, BR-012 and BR-014
 * (the show notes of UC-002 BR-007), with UC-004 BR-004 for the topic list, and an error stops the publication
 * (UC-007 A5). The episode rules also follow what JCast Studio writes (the studio's own UC-004, another project). The
 * reference lists are read from the repository, never kept here: the topics from {@code data/topics.yaml}, the people
 * from {@code data/people/}, the season hosts from {@code data/podcast.yml}.
 *
 * <p>Errors break a page or a link and fail the run. Warnings are legacy differences that are fixed when the page is
 * touched; they never fail the run, so an old page cannot block a new episode.
 *
 * <p>Usage, from the root of the repository: {@code jbang scripts/validate/Frontmatter.java}
 */
public class Frontmatter {

    static final ZoneId BRUSSELS = ZoneId.of("Europe/Brussels");
    static final Pattern CLEAN_SLUG = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");
    static final Pattern EPISODE_FOLDER = Pattern.compile("s(\\d{2})e(\\d{2})-.+");
    static final Pattern BLOG_FOLDER = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})-.+");
    static final Pattern FRONT_MATTER = Pattern.compile("\\A---\\R(.*?)\\R---\\R", Pattern.DOTALL);
    static final int MAX_TOPICS = 3;

    /** Every key an episode page may carry: the keys the layouts read and the ones the studio writes. */
    static final Set<String> EPISODE_KEYS = Set.of("title", "date", "description", "season", "episode", "special",
            "special_number", "special_label", "thumbnail", "thumbnail_alt", "social_image", "player", "transistor_id",
            "section", "guests", "hosts", "topics", "aliases", "audio", "duration", "language");

    /** Every key a blog article may carry. */
    static final Set<String> BLOG_KEYS = Set.of("slug", "title", "date", "description", "summary", "authors", "image",
            "image_alt", "social_image", "topics", "draft", "aliases", "cover_kicker", "cover_subtitle");

    /** Every key a person profile may carry (UC-007 BR-013). */
    static final Set<String> PERSON_KEYS = Set.of("name", "id", "url", "image", "thumbnail", "bio", "about_blurb", "description",
            "socials", "sameAs");

    private final Path root;
    private final Report report = new Report();
    private Map<String, Object> topics = Map.of();
    private Set<String> people = Set.of();
    private final Map<String, Integer> topicUse = new TreeMap<>();
    /** The address of every page, and the file it comes from: an alias may not take one. */
    private final Map<String, String> addresses = new TreeMap<>();
    /** Every alias, with the file it is in: checked once every page address is known. */
    private final List<String[]> aliases = new ArrayList<>();

    Frontmatter(Path root) {
        this.root = root;
    }

    public static void main(String[] args) throws IOException {
        Frontmatter check = new Frontmatter(Path.of(args.length > 0 ? args[0] : "."));
        check.run();
        System.exit(check.report.print());
    }

    void run() throws IOException {
        topics = checkTopicList();
        people = checkPeople();
        checkSeasonHosts();
        checkEpisodes();
        checkBlog();
        checkAliases();
        // UC-007 BR-011: a topic no page uses is a warning.
        topics.keySet().stream()
                .filter(topic -> !topicUse.containsKey(topic))
                .forEach(topic -> report.warning("data/topics.yaml", "topic '" + topic + "' is used by no page"));
    }

    // ------------------------------------------------------------------------------------------- data files

    /** UC-007 BR-011 and UC-004 BR-004: every topic has an id that is its address, a name and a description. */
    private Map<String, Object> checkTopicList() throws IOException {
        Path file = root.resolve("data/topics.yaml");
        if (!Files.exists(file)) {
            report.error("data/topics.yaml", "the topic list is missing");
            return Map.of();
        }
        // A list of '- id, name, description': the id is the page address, the name what the front matter lists.
        Map<String, Object> list = new LinkedHashMap<>();
        for (Map<String, Object> topic : yamlList(file)) {
            Object id = topic.get("id");
            Object name = topic.get("name");
            if (blank(id)) {
                report.error("data/topics.yaml", "topic " + topic + " has no id");
                continue;
            }
            String key = id.toString();
            if (!CLEAN_SLUG.matcher(key).matches()) {
                report.error("data/topics.yaml", "topic '" + key + "' is not a slug (lower case, digits, hyphens)");
            }
            if (list.put(key, topic.get("description")) != null) {
                report.error("data/topics.yaml", "topic '" + key + "' is listed twice");
            }
            if (blank(name)) {
                report.error("data/topics.yaml", "topic '" + key + "' has no name");
            } else if (!slug(name.toString()).equals(key)) {
                report.error("data/topics.yaml", "topic '" + key + "' is named '" + name + "', whose address is '"
                        + slug(name.toString()) + "'");
            }
            if (blank(topic.get("description"))) {
                report.error("data/topics.yaml", "topic '" + key + "' has no description for its page");
            }
        }
        return list;
    }

    /** UC-007 BR-011 and BR-013: one file per person, named after the slug of the name, with an image that exists. */
    private Set<String> checkPeople() throws IOException {
        Set<String> ids = new HashSet<>();
        Path folder = root.resolve("data/people");
        for (Path file : list(folder, path -> path.toString().matches(".*\\.ya?ml"))) {
            String id = file.getFileName().toString().replaceFirst("\\.ya?ml$", "");
            String where = relative(file);
            if (!ids.add(id)) {
                report.error(where, "person '" + id + "' has both a .yml and a .yaml file");
            }
            Map<String, Object> person = yamlMap(file);
            closedKeys(where, person, PERSON_KEYS);
            if (blank(person.get("name"))) {
                report.error(where, "no name");
            } else {
                checkPersonNaming(where, file, slug(person.get("name").toString()), person);
            }
            Object image = person.get("image");
            if (blank(image)) {
                report.error(where, "no image");
            } else if (!siteFileExists(image.toString())) {
                report.error(where, "image " + image + " is not in public/");
            }
            if (person.get("socials") instanceof Map<?, ?> socials) {
                socials.forEach((network, url) -> {
                    if (url != null && !url.toString().startsWith("https://")) {
                        report.warning(where, "socials." + network + " is not an https address: " + url);
                    }
                });
            }
        }
        return ids;
    }

    /**
     * UC-007 BR-013: the file, the portrait and a jcast.dev identifier carry the slug of the name, the guest slug the
     * studio uses, so a profile the studio delivers replaces this one instead of adding a second.
     */
    private void checkPersonNaming(String where, Path file, String slug, Map<String, Object> person) {
        if (!file.getFileName().toString().equals(slug + ".yml")) {
            report.error(where, "a person profile is named after the slug of the name: must be data/people/" + slug
                    + ".yml");
        }
        Object image = person.get("image");
        if (!blank(image) && !image.toString().matches(Pattern.quote("/images/avatars/" + slug + "-avatar") + "\\.[a-z]+")) {
            report.error(where, "image " + image + " must be /images/avatars/" + slug + "-avatar with its extension");
        }
        Object id = person.get("id");
        String jcastId = "https://jcast.dev/#person-" + slug;
        if (!blank(id) && id.toString().startsWith("https://jcast.dev/") && !id.toString().equals(jcastId)) {
            report.error(where, "id " + id + " must be " + jcastId + " (or their id on their own website)");
        }
    }

    private void checkSeasonHosts() throws IOException {
        Path file = root.resolve("data/podcast.yml");
        if (!Files.exists(file)) {
            return;
        }
        if (yamlMap(file).get("seasons") instanceof List<?> seasons) {
            for (Object season : seasons) {
                if (season instanceof Map<?, ?> map && map.get("hosts") instanceof List<?> hosts) {
                    hosts.forEach(host -> requirePerson("data/podcast.yml",
                            "season " + map.get("number") + " host", host));
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------- episodes

    private void checkEpisodes() throws IOException {
        Map<String, String> numbered = new HashMap<>();
        Map<String, String> specials = new HashMap<>();
        for (Path page : bundles(root.resolve("content/episodes"))) {
            String folder = page.getParent().getFileName().toString();
            String where = relative(page);
            Map<String, Object> fm = frontMatter(page, where);
            if (fm == null) {
                continue;
            }
            closedKeys(where, fm, EPISODE_KEYS);
            page(where, "/episodes/" + folder + "/", fm);
            requireText(where, fm, "title");
            requireText(where, fm, "description");
            LocalDate date = requireDate(where, fm);
            if (!"episodes".equals(String.valueOf(fm.get("section")))) {
                report.error(where, "section must be 'episodes', is " + fm.get("section"));
            }
            Integer season = positive(where, fm, "season", true);
            checkNumbering(where, folder, fm, season, numbered, specials);
            checkFolderName(where, folder);
            checkTopics(where, fm);
            checkGuests(where, fm);
            if (fm.get("hosts") instanceof List<?> hosts) {
                hosts.forEach(host -> requirePerson(where, "host", host));
            } else if (fm.containsKey("hosts")) {
                report.error(where, "hosts must be a list of people ids");
            }
            checkEpisodeImages(where, page.getParent(), fm);
            checkPodcastHost(where, fm, date);
            checkEpisodeText(where, Files.readString(page));
        }
    }

    /** UC-007 BR-004 (a special has no episode number), BR-006 (folder and unique numbers), BR-011 (special number). */
    // ------------------------------------------------------------------------------------------- episode text

    /** The parts of the show notes, in their order (UC-002 BR-007); only Quick fire may be left out. */
    static final List<String> SHOW_NOTES_PARTS = List.of("Wat komt aan bod?", "Het gesprek", "Tools en bronnen",
            "Quick fire");
    static final String QUICK_FIRE = "Quick fire";
    static final int MIN_TOPICS = 3;
    static final Pattern HEADING = Pattern.compile("(#+)\\s+(.*?)\\s*");
    static final Pattern TIMESTAMP = Pattern.compile("\\b\\d{1,2}:\\d{2}\\b");
    static final Pattern RESOURCE = Pattern.compile("- \\[[^\\]]+\\]\\((?:https://|/)[^)\\s]*\\): \\S.*");
    /** {@code Vanaf mm:ss in de aflevering.}, or {@code h:mm:ss} from one hour (UC-002 BR-007). */
    static final Pattern QUICK_FIRE_START =
            Pattern.compile("Vanaf (?:[1-9]\\d*:[0-5]\\d|[0-5]?\\d):[0-5]\\d in de aflevering\\.");
    static final Pattern QUICK_FIRE_ITEM = Pattern.compile("- \\S.*\\? \\*\\*[^*]+:\\*\\* \\S.*");

    /**
     * The episode text as UC-002 BR-007 describes it (UC-007 BR-014): an introduction, then {@code ## Show notes} with
     * the parts of {@link #SHOW_NOTES_PARTS} as {@code ###} headings in that order, and nothing else. Every part has
     * its own form; a table is refused anywhere, as it does not fit on a phone.
     */
    private void checkEpisodeText(String where, String file) {
        Matcher frontMatter = FRONT_MATTER.matcher(file);
        String body = frontMatter.find() ? file.substring(frontMatter.end()) : file;
        List<String> intro = new ArrayList<>();
        Map<String, List<String>> parts = new LinkedHashMap<>();
        List<String> current = intro;
        boolean showNotes = false;
        for (String line : body.lines().toList()) {
            Matcher heading = HEADING.matcher(line);
            if (line.startsWith("|")) {
                report.error(where, "a table in the text; use a list, a table does not fit on a phone: " + line);
            }
            if (!heading.matches()) {
                if (!line.isBlank()) {
                    current.add(line.strip());
                }
                continue;
            }
            String title = heading.group(2);
            int level = heading.group(1).length();
            if (level == 2 && title.equals("Show notes") && !showNotes) {
                showNotes = true;
                current = new ArrayList<>();
                parts.put("", current);
            } else if (level == 3 && showNotes && SHOW_NOTES_PARTS.contains(title) && !parts.containsKey(title)) {
                current = new ArrayList<>();
                parts.put(title, current);
            } else {
                report.error(where, "heading '" + line.strip() + "' is not one of the show notes: after an introduction"
                        + " comes ## Show notes with ### " + String.join(", ### ", SHOW_NOTES_PARTS));
            }
        }
        if (!showNotes) {
            report.error(where, "no ## Show notes section");
            return;
        }
        if (intro.isEmpty()) {
            report.error(where, "no introduction before ## Show notes");
        }
        if (!parts.get("").isEmpty()) {
            report.error(where, "text between ## Show notes and ### " + SHOW_NOTES_PARTS.getFirst());
        }
        parts.remove("");
        List<String> order = List.copyOf(parts.keySet());
        List<String> required = SHOW_NOTES_PARTS.subList(0, SHOW_NOTES_PARTS.size() - 1);
        if (!order.equals(required) && !order.equals(SHOW_NOTES_PARTS)) {
            report.error(where, "the show notes have " + order + ", they must have " + required + ", then "
                    + QUICK_FIRE + " when the episode has one");
        }
        List<String> topics = parts.getOrDefault("Wat komt aan bod?", List.of());
        if (topics.size() < MIN_TOPICS) {
            report.error(where, "Wat komt aan bod? lists " + topics.size() + " topics, at least " + MIN_TOPICS);
        }
        for (String topic : topics) {
            if (!topic.startsWith("- ")) {
                report.error(where, "Wat komt aan bod? holds only a list of topics: " + topic);
            } else if (TIMESTAMP.matcher(topic).find()) {
                report.error(where, "a topic has no timestamp: " + topic);
            }
        }
        if (parts.containsKey("Het gesprek") && parts.get("Het gesprek").isEmpty()) {
            report.error(where, "Het gesprek has no text");
        }
        List<String> resources = parts.getOrDefault("Tools en bronnen", List.of());
        if (parts.containsKey("Tools en bronnen") && resources.isEmpty()) {
            report.error(where, "Tools en bronnen lists no links");
        }
        resources.stream().filter(line -> !RESOURCE.matcher(line).matches()).forEach(line -> report.error(where,
                "a resource is '- [name](https://...): why it came up': " + line));
        List<String> quickFire = parts.get(QUICK_FIRE);
        if (quickFire != null) {
            if (quickFire.isEmpty() || !QUICK_FIRE_START.matcher(quickFire.getFirst()).matches()) {
                report.error(where, "Quick fire starts with 'Vanaf mm:ss in de aflevering.',"
                        + " or 'Vanaf h:mm:ss in de aflevering.' from one hour");
            }
            if (quickFire.size() < 2) {
                report.error(where, "Quick fire lists no questions");
            }
            quickFire.stream().skip(1).filter(line -> !QUICK_FIRE_ITEM.matcher(line).matches()).forEach(line ->
                    report.error(where, "a quick fire question is '- question? **Name:** answer': " + line));
        }
    }

    private void checkNumbering(String where, String folder, Map<String, Object> fm, Integer season,
            Map<String, String> numbered, Map<String, String> specials) {
        boolean special = Boolean.TRUE.equals(fm.get("special"));
        if (fm.containsKey("special") && !(fm.get("special") instanceof Boolean)) {
            report.error(where, "special must be true or false, is " + fm.get("special"));
        }
        if (special) {
            if (fm.containsKey("episode")) {
                report.error(where, "a special has no episode number");
            }
            Integer number = positive(where, fm, "special_number", true);
            if (number != null) {
                unique(specials, "special " + number, where);
            }
            return;
        }
        Integer episode = positive(where, fm, "episode", true);
        if (fm.containsKey("special_number")) {
            report.error(where, "special_number is only for a special");
        }
        if (season == null || episode == null) {
            return;
        }
        unique(numbered, "season " + season + " episode " + episode, where);
        String prefix = "s%02de%02d-".formatted(season, episode);
        if (!folder.startsWith(prefix)) {
            report.error(where, "folder must start with " + prefix + " for season " + season + " episode " + episode);
        }
    }

    /** UC-007 BR-011: the bundle holds its thumbnail.webp. */
    private void checkEpisodeImages(String where, Path bundle, Map<String, Object> fm) {
        requireText(where, fm, "thumbnail");
        if (!Files.exists(bundle.resolve("thumbnail.webp"))) {
            report.error(where, "the bundle has no thumbnail.webp");
        }
        bundleFile(where, bundle, fm, "social_image");
    }

    /** UC-007 BR-011: the player is an https address; a broadcast episode without one is a warning. */
    private void checkPodcastHost(String where, Map<String, Object> fm, LocalDate date) {
        Object player = fm.get("player");
        if (!blank(player) && !player.toString().startsWith("https://")) {
            report.error(where, "player is not an https address: " + player);
        }
        if (blank(player) && date != null && !date.isAfter(LocalDate.now(BRUSSELS))) {
            report.warning(where, "broadcast on " + date + " but no player");
        }
        Object audio = fm.get("audio");
        if (!blank(audio) && !audio.toString().startsWith("https://")) {
            report.error(where, "audio is not an https address: " + audio);
        }
        positive(where, fm, "duration", false);
        Object language = fm.get("language");
        if (language != null && !language.toString().matches("[a-z]{2}(-[A-Z]{2})?")) {
            report.error(where, "language must be a code such as en or nl-BE, is " + language);
        }
        Object reference = fm.get("transistor_id");
        if (!blank(reference) && !reference.toString().matches("\\d+")) {
            report.warning(where, "transistor_id is not a podcast host episode id: " + reference);
        }
    }

    private void checkGuests(String where, Map<String, Object> fm) {
        Object guests = fm.get("guests");
        if (guests == null) {
            return;
        }
        if (!(guests instanceof List<?> list)) {
            report.error(where, "guests must be a list of '- id: <person>'");
            return;
        }
        for (Object guest : list) {
            if (guest instanceof Map<?, ?> map && map.get("id") != null) {
                requirePerson(where, "guest", map.get("id"));
            } else {
                report.error(where, "guest " + guest + " is not '- id: <person>'");
            }
        }
    }

    // ------------------------------------------------------------------------------------------- blog

    private void checkBlog() throws IOException {
        for (Path page : bundles(root.resolve("content/blog"))) {
            String folder = page.getParent().getFileName().toString();
            String where = relative(page);
            Map<String, Object> fm = frontMatter(page, where);
            if (fm == null) {
                continue;
            }
            closedKeys(where, fm, BLOG_KEYS);
            page(where, "/blog/" + folder + "/", fm);
            requireText(where, fm, "title");
            LocalDate date = requireDate(where, fm);
            Matcher dated = BLOG_FOLDER.matcher(folder);
            if (!dated.matches()) {
                report.error(where, "folder must start with the date, yyyy-mm-dd-");
            } else if (date != null && !dated.group(1).equals(date.toString())) {
                report.error(where, "folder date " + dated.group(1) + " is not the date " + date);
            }
            checkFolderName(where, folder);
            // The article's address is /blog/<slug>/: a slug other than the folder name moves the page.
            Object slug = fm.get("slug");
            if (blank(slug)) {
                report.error(where, "no slug; it must be the folder name, " + folder);
            } else if (!folder.equals(slug.toString())) {
                report.error(where, "slug " + slug + " is not the folder name " + folder);
            }
            checkTopics(where, fm);
            if (fm.get("authors") instanceof List<?> authors && !authors.isEmpty()) {
                for (Object author : authors) {
                    Object id = author instanceof Map<?, ?> map ? map.get("id") : author;
                    requirePerson(where, "author", id);
                }
            } else {
                report.error(where, "authors must list at least one '- id: <person>'");
            }
            requireText(where, fm, "image");
            bundleFile(where, page.getParent(), fm, "image");
            bundleFile(where, page.getParent(), fm, "social_image");
            if (fm.containsKey("draft") && !(fm.get("draft") instanceof Boolean)) {
                report.error(where, "draft must be true or false, is " + fm.get("draft"));
            }
        }
    }

    // ------------------------------------------------------------------------------------------- aliases

    /** Keeps the page's address, and its aliases for {@link #checkAliases()}. */
    private void page(String where, String address, Map<String, Object> fm) {
        addresses.put(address, where);
        if (!fm.containsKey("aliases")) {
            return;
        }
        if (!(fm.get("aliases") instanceof List<?> list) || list.isEmpty()) {
            report.error(where, "aliases must list the earlier addresses of the page, such as - \"/old/address/\"");
            return;
        }
        list.forEach(alias -> aliases.add(new String[] {where, String.valueOf(alias)}));
    }

    /**
     * UC-007 BR-012: an alias is an earlier address of this site that now leads to the page. It is a path the live site
     * can serve (CloudFront serves {@code /x} and {@code /x/} from {@code x/index.html}, but a path with a file
     * extension as it is), no page has it as its own address, and no other alias takes it.
     */
    private void checkAliases() throws IOException {
        Set<String> taken = new HashSet<>(addresses.keySet());
        taken.addAll(List.of("/", "/episodes/", "/blog/", "/topics/"));
        topics.keySet().forEach(topic -> taken.add("/topics/" + topic + "/"));
        for (Path file : list(root.resolve("content"), Files::isRegularFile)) {
            String name = file.getFileName().toString().replaceFirst("\\.(html|md)$", "");
            if (!name.equals(file.getFileName().toString())) {
                taken.add(name.equals("index") ? "/" : "/" + name + "/");
            }
        }
        Map<String, String> seen = new HashMap<>();
        for (String[] entry : aliases) {
            String where = entry[0];
            String alias = entry[1].trim();
            if (!alias.startsWith("/") || alias.startsWith("//") || alias.equals("/")) {
                report.error(where, "alias '" + alias + "' is not a path of this site, such as /old/address/");
                continue;
            }
            if (!alias.matches("[A-Za-z0-9/._~-]+")) {
                report.error(where, "alias '" + alias + "' holds characters other than letters, digits, / . _ ~ -");
                continue;
            }
            String last = alias.replaceFirst("/$", "");
            if (last.substring(last.lastIndexOf('/') + 1).contains(".")) {
                report.error(where, "alias '" + alias + "' has a file extension: the live site only redirects"
                        + " addresses without one");
                continue;
            }
            String address = last + "/";
            String owner = addresses.get(address);
            if (where.equals(owner)) {
                report.error(where, "alias '" + alias + "' is the page's own address");
            } else if (owner != null) {
                report.error(where, "alias '" + alias + "' is the address of " + owner);
            } else if (taken.contains(address)) {
                report.error(where, "alias '" + alias + "' is the address of a page of the site");
            } else {
                unique(seen, "alias " + address, where);
            }
        }
    }

    // ------------------------------------------------------------------------------------------- shared rules

    /** UC-007 BR-006: one to three topics, each once, each in data/topics.yaml. */
    private void checkTopics(String where, Map<String, Object> fm) {
        if (!(fm.get("topics") instanceof List<?> list) || list.isEmpty()) {
            report.error(where, "topics must list one to " + MAX_TOPICS + " topics of data/topics.yaml");
            return;
        }
        if (list.size() > MAX_TOPICS) {
            report.error(where, list.size() + " topics, at most " + MAX_TOPICS);
        }
        Set<String> seen = new HashSet<>();
        for (Object topic : list) {
            String slug = slug(String.valueOf(topic));
            if (!seen.add(slug)) {
                report.error(where, "topic '" + topic + "' is listed twice");
            }
            if (!topics.containsKey(slug)) {
                report.error(where, "topic '" + topic + "' is not in data/topics.yaml (as '" + slug + "')");
            }
            topicUse.merge(slug, 1, Integer::sum);
        }
    }

    private void checkFolderName(String where, String folder) {
        if (!CLEAN_SLUG.matcher(folder).matches()) {
            report.warning(where, "folder name '" + folder + "' is not lower case letters, digits and hyphens");
        }
    }

    private void closedKeys(String where, Map<String, Object> fm, Set<String> allowed) {
        fm.keySet().stream()
                .filter(key -> !allowed.contains(key))
                .sorted()
                .forEach(key -> report.error(where, "unknown key '" + key + "' (a typo, or a key no layout reads)"));
    }

    /** UC-007 BR-005: a guest, author or host has a person profile. */
    private void requirePerson(String where, String role, Object id) {
        if (blank(id)) {
            report.error(where, role + " without an id");
        } else if (!people.contains(id.toString())) {
            report.error(where, role + " '" + id + "' has no data/people/" + id + ".yml");
        }
    }

    private void requireText(String where, Map<String, Object> fm, String key) {
        if (blank(fm.get(key))) {
            report.error(where, "no " + key);
        }
    }

    private LocalDate requireDate(String where, Map<String, Object> fm) {
        Object value = fm.get("date");
        if (value instanceof Date date) {
            return date.toInstant().atZone(java.time.ZoneOffset.UTC).toLocalDate();
        }
        if (blank(value)) {
            report.error(where, "no date");
            return null;
        }
        try {
            return LocalDate.parse(value.toString());
        } catch (DateTimeParseException e) {
            report.error(where, "date is not yyyy-mm-dd: " + value);
            return null;
        }
    }

    private Integer positive(String where, Map<String, Object> fm, String key, boolean required) {
        Object value = fm.get(key);
        if (value == null) {
            if (required) {
                report.error(where, "no " + key);
            }
            return null;
        }
        try {
            int number = Integer.parseInt(value.toString());
            if (number > 0) {
                return number;
            }
        } catch (NumberFormatException e) {
            // reported below
        }
        report.error(where, key + " must be a whole number above zero, is " + value);
        return null;
    }

    private void bundleFile(String where, Path bundle, Map<String, Object> fm, String key) {
        Object name = fm.get(key);
        if (!blank(name) && !name.toString().startsWith("/") && !Files.exists(bundle.resolve(name.toString()))) {
            report.error(where, key + " " + name + " is not in the bundle");
        }
    }

    private void unique(Map<String, String> seen, String what, String where) {
        String earlier = seen.putIfAbsent(what, where);
        if (earlier != null) {
            report.error(where, what + " is also " + earlier);
        }
    }

    private boolean siteFileExists(String path) {
        String relative = path.replaceFirst("^/", "");
        return Files.exists(root.resolve("public").resolve(relative));
    }

    /** The topic slug as the site makes it for the URL: lower case, accents dropped, other characters as hyphens. */
    static String slug(String text) {
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return plain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    // ------------------------------------------------------------------------------------------- files

    private Map<String, Object> frontMatter(Path page, String where) throws IOException {
        Matcher matcher = FRONT_MATTER.matcher(Files.readString(page));
        if (!matcher.find()) {
            report.error(where, "no front matter between --- lines");
            return null;
        }
        try {
            Object parsed = yaml().load(matcher.group(1));
            if (parsed instanceof Map<?, ?> map) {
                Map<String, Object> fm = new LinkedHashMap<>();
                map.forEach((key, value) -> fm.put(String.valueOf(key), value));
                return fm;
            }
            report.error(where, "front matter is not a set of keys");
        } catch (RuntimeException e) {
            report.error(where, "front matter is not valid YAML: " + e.getMessage().lines().findFirst().orElse(""));
        }
        return null;
    }

    private Map<String, Object> yamlMap(Path file) throws IOException {
        try {
            Object parsed = yaml().load(Files.readString(file));
            Map<String, Object> map = new LinkedHashMap<>();
            if (parsed instanceof Map<?, ?> raw) {
                raw.forEach((key, value) -> map.put(String.valueOf(key), value));
            } else {
                report.error(relative(file), "is not a set of keys");
            }
            return map;
        } catch (RuntimeException e) {
            report.error(relative(file), "is not valid YAML: " + e.getMessage().lines().findFirst().orElse(""));
            return Map.of();
        }
    }

    private List<Map<String, Object>> yamlList(Path file) throws IOException {
        List<Map<String, Object>> entries = new ArrayList<>();
        try {
            if (!(yaml().load(Files.readString(file)) instanceof List<?> parsed)) {
                report.error(relative(file), "is not a list");
                return entries;
            }
            for (Object item : parsed) {
                if (item instanceof Map<?, ?> raw) {
                    Map<String, Object> map = new LinkedHashMap<>();
                    raw.forEach((key, value) -> map.put(String.valueOf(key), value));
                    entries.add(map);
                } else {
                    report.error(relative(file), "entry " + item + " is not a set of keys");
                }
            }
        } catch (RuntimeException e) {
            report.error(relative(file), "is not valid YAML: " + e.getMessage().lines().findFirst().orElse(""));
        }
        return entries;
    }

    private static Yaml yaml() {
        return new Yaml(new SafeConstructor(new LoaderOptions()));
    }

    private static List<Path> bundles(Path section) throws IOException {
        if (!Files.isDirectory(section)) {
            return List.of();
        }
        try (Stream<Path> folders = Files.list(section)) {
            return folders.filter(Files::isDirectory).map(folder -> folder.resolve("index.md"))
                    .filter(Files::exists).sorted().toList();
        }
    }

    private static List<Path> list(Path folder, java.util.function.Predicate<Path> filter) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(filter).sorted().toList();
        }
    }

    private String relative(Path path) {
        return root.relativize(path).toString();
    }

    private static boolean blank(Object value) {
        return value == null || value.toString().isBlank();
    }

    // ------------------------------------------------------------------------------------------- report

    /** The problems found, printed per file; in GitHub Actions also as annotations on the file. */
    static final class Report {

        private final List<String[]> errors = new ArrayList<>();
        private final List<String[]> warnings = new ArrayList<>();

        void error(String file, String message) {
            errors.add(new String[] {file, message});
        }

        void warning(String file, String message) {
            warnings.add(new String[] {file, message});
        }

        int print() {
            boolean actions = System.getenv("GITHUB_ACTIONS") != null;
            warnings.forEach(w -> System.out.println(actions
                    ? "::warning file=" + w[0] + "::" + w[1] : "warning: " + w[0] + ": " + w[1]));
            errors.forEach(e -> System.out.println(actions
                    ? "::error file=" + e[0] + "::" + e[1] : "error: " + e[0] + ": " + e[1]));
            System.out.println(errors.size() + " error(s), " + warnings.size() + " warning(s)");
            return errors.isEmpty() ? 0 : 1;
        }
    }
}
