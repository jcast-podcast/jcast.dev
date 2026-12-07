package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.nodes.Tag;

import com.luciad.imageio.webp.WebPImageReaderSpi;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the use case tests share: the released content read straight from the files under content/ and data/ (the
 * oracle), the generated pages as text, and small HTML helpers. Nothing here asks the site's own code what it should do.
 */
final class SiteSupport {

    /** Where a site keeps its content and its data: the released site, or the fixture site of the edge cases. */
    record Root(Path content, Path data) {
    }

    static final Root REAL = new Root(Path.of("content"), Path.of("data"));
    /** The small second site of src/test/fixture-site/, see {@link FixtureSiteProfile}. */
    static final Root FIXTURE = new Root(Path.of("src/test/fixture-site/content"),
            Path.of("src/test/fixture-site/data"));
    static final ZoneId BRUSSELS = ZoneId.of("Europe/Brussels");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String[] DUTCH_MONTHS = {"januari", "februari", "maart", "april", "mei", "juni", "juli",
            "augustus", "september", "oktober", "november", "december"};

    private SiteSupport() {
    }

    /** Reads YAML as a tree; a date such as 2026-11-02 stays the text it is written as. */
    private static JsonNode yaml(String text) {
        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()) {
            {
                yamlConstructors.put(Tag.TIMESTAMP, new ConstructYamlStr());
            }
        });
        return JSON.valueToTree(yaml.load(text));
    }

    // ------------------------------------------------------------------ content files

    /** An episode or article as written in content/: front matter and body. */
    record Item(Root root, String section, String folder, JsonNode data, String body) {

        boolean isEpisode() {
            return "episodes".equals(section);
        }

        /** Episode addresses are lower case, article addresses are the folder name. */
        String path() {
            return "/" + section + "/" + (isEpisode() ? folder.toLowerCase(Locale.ROOT) : folder) + "/";
        }

        String title() {
            return data.get("title").asText();
        }

        LocalDate date() {
            return LocalDate.parse(data.get("date").asText().substring(0, 10));
        }

        String text(String key) {
            JsonNode node = data.get(key);
            return node == null || node.isNull() ? null : node.asText();
        }

        /** The earlier addresses of the page, which redirect to it (UC-007 BR-012). */
        List<String> aliases() {
            return listOf(data.get("aliases"), null);
        }

        /** The season of an episode, or null for one without (a special). */
        Integer season() {
            return data.hasNonNull("season") ? data.get("season").asInt() : null;
        }

        Integer episode() {
            return data.hasNonNull("episode") ? data.get("episode").asInt() : null;
        }

        String specialLabel() {
            return text("special_label");
        }

        /** The address of the embedded player of the Podcast Host Platform. */
        String player() {
            return text("player");
        }

        boolean draft() {
            return data.path("draft").asBoolean(false);
        }

        /** Dated today or earlier (Europe/Brussels) and not a draft: the build publishes it. */
        boolean released() {
            return !draft() && !date().isAfter(LocalDate.now(BRUSSELS));
        }

        List<String> topics() {
            return listOf(data.get("topics"), null);
        }

        /** Only the first three topics count for cards and related content. */
        List<String> firstThreeTopics() {
            return topics().subList(0, Math.min(3, topics().size()));
        }

        List<String> guestIds() {
            return listOf(data.get("guests"), "id");
        }

        List<String> authorIds() {
            return listOf(data.get("authors"), "id");
        }

        boolean special() {
            return data.path("special").asBoolean(false);
        }

        private static List<String> listOf(JsonNode array, String field) {
            List<String> values = new ArrayList<>();
            if (array != null) {
                array.forEach(n -> values.add(field == null ? n.asText() : n.get(field).asText()));
            }
            return values;
        }
    }

    /** Every bundle of a section, also those not yet published. */
    static List<Item> all(String section) {
        return all(REAL, section);
    }

    static List<Item> all(Root root, String section) {
        try (Stream<Path> dirs = Files.list(root.content().resolve(section))) {
            return dirs.filter(d -> Files.exists(d.resolve("index.md"))).sorted().map(d -> read(root, section, d))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The bundles that are built: dated today or earlier, not a draft; newest first. */
    static List<Item> released(String section) {
        return released(REAL, section);
    }

    static List<Item> released(Root root, String section) {
        return all(root, section).stream().filter(Item::released)
                .sorted(Comparator.comparing(Item::date).reversed().thenComparing(Item::folder, Comparator.reverseOrder()))
                .toList();
    }

    /** Bundles that are not published yet: dated after today, or draft. */
    static List<Item> unreleased(String section) {
        return unreleased(REAL, section);
    }

    static List<Item> unreleased(Root root, String section) {
        return all(root, section).stream().filter(i -> !i.released()).toList();
    }

    static Item item(String section, String folder) {
        return item(REAL, section, folder);
    }

    static Item item(Root root, String section, String folder) {
        return all(root, section).stream().filter(i -> i.folder().equals(folder)).findFirst().orElseThrow();
    }

    private static Item read(Root root, String section, Path dir) {
        try {
            String[] parts = Files.readString(dir.resolve("index.md")).split("(?m)^---\\s*$", 3);
            return new Item(root, section, dir.getFileName().toString(), yaml(parts[1]), parts[2]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The profile of a person, data/people/{id}.yml or .yaml. */
    static JsonNode person(String id) {
        return person(REAL, id);
    }

    static JsonNode person(Root root, String id) {
        try {
            Path file = profileFile(root, id).orElseThrow(() -> new AssertionError("no profile " + id));
            return yaml(Files.readString(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Whether a person profile exists for the identifier (UC-002 A2: a guest without one is left out). */
    static boolean hasProfile(Root root, String id) {
        return profileFile(root, id).isPresent();
    }

    private static java.util.Optional<Path> profileFile(Root root, String id) {
        return Stream.of(".yml", ".yaml").map(ext -> root.data().resolve("people").resolve(id + ext))
                .filter(Files::exists).findFirst();
    }

    static JsonNode dataFile(String name) {
        return dataFile(REAL, name);
    }

    static JsonNode dataFile(Root root, String name) {
        try {
            return yaml(Files.readString(root.data().resolve(name)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The front matter of a page that is not a bundle, e.g. content/about.html. */
    static JsonNode frontMatter(String file) {
        try {
            return yaml(Files.readString(REAL.content().resolve(file)).split("(?m)^---\\s*$", 3)[1]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A topic of data/topics.yaml. */
    record Topic(String id, String name, String description) {
    }

    /** A listening platform of data/settings.yml, in the order the site shows them. */
    record Platform(String key, String label, String url) {
    }

    static List<Topic> topics() {
        List<Topic> topics = new ArrayList<>();
        dataFile("topics.yaml").forEach(t -> topics.add(new Topic(t.get("id").asText(), t.get("name").asText(),
                t.hasNonNull("description") ? t.get("description").asText() : null)));
        return topics;
    }

    static List<Platform> platforms() {
        List<Platform> platforms = new ArrayList<>();
        dataFile("settings.yml").get("platforms").forEach(p -> platforms.add(
                new Platform(p.get("key").asText(), p.get("label").asText(), p.get("url").asText())));
        return platforms;
    }

    /** Released episodes and articles about a topic, each newest first, episodes before articles (UC-004 BR-002). */
    static List<Item> itemsAbout(String topicName) {
        String key = topicKey(topicName);
        return Stream.concat(released("episodes").stream(), released("blog").stream())
                .filter(i -> i.topics().stream().anyMatch(t -> topicKey(t).equals(key))).toList();
    }

    /** What a topic page shows on each page: three items at a time, episodes counted before articles (UC-004 BR-002). */
    static List<List<Item>> topicPages(String topicName) {
        List<Item> items = itemsAbout(topicName);
        List<List<Item>> pages = new ArrayList<>();
        for (int from = 0; from < items.size(); from += 3) {
            pages.add(items.subList(from, Math.min(from + 3, items.size())));
        }
        return pages;
    }

    /** The topics with more than three items, so that the page navigation shows. */
    static List<Topic> pagedTopics() {
        return topics().stream().filter(t -> itemsAbout(t.name()).size() > 3).toList();
    }

    /** True when one of the pages of the topic has episodes only or articles only, so that a group is hidden there. */
    static boolean hidesAGroupOnSomePage(Topic topic) {
        return topicPages(topic.name()).stream().anyMatch(page ->
                page.stream().allMatch(Item::isEpisode) || page.stream().noneMatch(Item::isEpisode));
    }

    // ------------------------------------------------------------------ related content, computed from the rules

    record Related(List<Item> episodes, List<Item> posts) {
        boolean isEmpty() {
            return episodes.isEmpty() && posts.isEmpty();
        }
    }

    /**
     * UC-002 BR-001..003 and UC-003 BR-002: episodes sharing a guest come first; other content is related when it shares
     * two of the first three topics (for an article, an episode sharing one topic is enough); newest first, at most
     * three of each kind, no duplicates.
     */
    static Related related(Item page) {
        List<Item> everything = new ArrayList<>(released(page.root(), "episodes"));
        everything.addAll(released(page.root(), "blog"));
        everything.sort(Comparator.comparing(Item::date).reversed());
        everything.removeIf(i -> i.path().equals(page.path()));

        Set<Item> episodes = new LinkedHashSet<>();
        Set<Item> posts = new LinkedHashSet<>();
        for (Item other : everything) {
            if (other.isEpisode() && other.guestIds().stream().anyMatch(page.guestIds()::contains)) {
                episodes.add(other);
            }
        }
        for (Item other : everything) {
            long shared = other.firstThreeTopics().stream().filter(page.firstThreeTopics()::contains).count();
            boolean articleToEpisode = !page.isEpisode() && other.isEpisode() && shared >= 1;
            if (shared >= 2 || articleToEpisode) {
                (other.isEpisode() ? episodes : posts).add(other);
            }
        }
        return new Related(episodes.stream().limit(3).toList(), posts.stream().limit(3).toList());
    }

    /** The related cards on a generated page, as the addresses they link to. */
    static Related shownRelated(String html, Map<String, Item> byPath) {
        String section = firstMatch(html, "(?s)<section class=\"related-content\".*?</section>");
        List<Item> episodes = new ArrayList<>();
        List<Item> posts = new ArrayList<>();
        if (section == null) {
            return new Related(episodes, posts);
        }
        for (String group : section.split("<h3 class=\"related-subheading\">")) {
            List<Item> target = group.startsWith("Gerelateerde afleveringen") ? episodes
                    : group.startsWith("Gerelateerde blogposts") ? posts : null;
            if (target != null) {
                for (String href : allMatches(group, "<h4 class=\"related-card-title\"><a href=\"([^\"]+)\"")) {
                    target.add(byPath.get(href));
                }
            }
        }
        return new Related(episodes, posts);
    }

    static Map<String, Item> byPath() {
        return byPath(REAL);
    }

    static Map<String, Item> byPath(Root root) {
        Map<String, Item> map = new LinkedHashMap<>();
        Stream.concat(released(root, "episodes").stream(), released(root, "blog").stream())
                .forEach(i -> map.put(i.path(), i));
        return map;
    }

    // ------------------------------------------------------------------ fetching and reading pages

    static String get(String path) {
        return when().get(path).then().statusCode(200).extract().asString();
    }

    /** "2 november 2026": day, full Dutch month name, year. */
    static String dutchDate(LocalDate date) {
        return date.getDayOfMonth() + " " + DUTCH_MONTHS[date.getMonthValue() - 1] + " " + date.getYear();
    }

    /** "Developer Life" is addressed as /topics/developer-life/. */
    static String topicKey(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    /** Visible text: tags removed, entities decoded, white space collapsed. */
    static String text(String html) {
        return unescape(html.replaceAll("(?s)<(script|style)\\b.*?</\\1>", " ").replaceAll("</?(a|strong|em|b|i|span|code|small|mark|sup|sub)\\b[^>]*>", "")
                .replaceAll("<[^>]+>", " "))
                .replaceAll("\\s+", " ").trim();
    }

    static String unescape(String s) {
        Matcher numeric = Pattern.compile("&#(x?)([0-9a-fA-F]+);").matcher(s);
        String decoded = numeric.replaceAll(m -> Matcher.quoteReplacement(
                new String(Character.toChars(Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16)))));
        return decoded.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&amp;", "&");
    }

    /** Collapses white space of an expected value the same way {@link #text} does. */
    static String normalized(String s) {
        return s.replaceAll("\\s+", " ").trim();
    }

    /** The first group of the first match (white space and line ends included in {@code .}); fails when there is none. */
    static String first(String regex, String html) {
        Matcher m = Pattern.compile(regex, Pattern.DOTALL).matcher(html);
        assertThat(m.find()).as("%s in %s", regex, html.length() > 300 ? html.substring(0, 300) + "..." : html)
                .isTrue();
        return m.group(m.groupCount() == 0 ? 0 : 1);
    }

    /** The first group of every match (white space and line ends included in {@code .}). */
    static List<String> all(String regex, String html) {
        return allMatches(html, "(?s)" + regex);
    }

    static String firstMatch(String html, String regex) {
        Matcher m = Pattern.compile(regex).matcher(html);
        return m.find() ? m.group(m.groupCount() == 0 ? 0 : 1) : null;
    }

    static List<String> allMatches(String html, String regex) {
        Matcher m = Pattern.compile(regex).matcher(html);
        List<String> found = new ArrayList<>();
        while (m.find()) {
            found.add(m.group(m.groupCount() == 0 ? 0 : 1));
        }
        return found;
    }

    /** The picture markup (source and img) of an image address without extension, as the site must offer it (BR-007). */
    static String webpSet(String stem, int... widths) {
        return set(stem, "webp", widths);
    }

    static String jpgSet(String stem, int... widths) {
        return set(stem, "jpg", widths);
    }

    private static String set(String stem, String extension, int... widths) {
        return java.util.Arrays.stream(widths).mapToObj(w -> stem + "-" + w + "w." + extension + " " + w + "w")
                .reduce((a, b) -> a + ", " + b).orElseThrow();
    }

    /** "/images/avatars/x.webp" becomes "/images/avatars/x". */
    static String stem(String imagePath) {
        return imagePath.replaceFirst("\\.[A-Za-z0-9]+$", "");
    }

    /** The size in pixels of an image as the site serves it. */
    record Size(int width, int height) {
    }

    static Size size(String path, String contentType) {
        byte[] bytes = when().get(path).then().statusCode(200).contentType(contentType).extract().asByteArray();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader = contentType.equals("image/webp") ? new WebPImageReaderSpi().createReaderInstance(null)
                    : ImageIO.getImageReadersByFormatName("jpeg").next();
            reader.setInput(in);
            return new Size(reader.getWidth(0), reader.getHeight(0));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A guest or author block as shown on an episode or article page (desktop markup). */
    record PersonCard(String heading, String description, String picture, List<String> socialLinks) {
    }

    static List<PersonCard> personCards(String html) {
        List<PersonCard> cards = new ArrayList<>();
        Matcher blocks = Pattern.compile("(?s)<div class=\"guest-info-desktop\">(.*?)<details class=\"guest-info-mobile\">")
                .matcher(html);
        while (blocks.find()) {
            String block = blocks.group(1);
            String description = firstMatch(block, "(?s)<p class=\"guest-description\">(.*?)</p>");
            cards.add(new PersonCard(text(firstMatch(block, "(?s)<strong>(.*?)</strong>")),
                    description == null ? null : text(description), firstMatch(block, "(?s)<picture>.*?</picture>"),
                    allMatches(block, "<a href=\"([^\"]+)\"\\s+class=\"guest-social-link\"")));
        }
        return cards;
    }

    /** The picture elements inside a piece of HTML. */
    static List<String> pictures(String html) {
        return allMatches(html, "(?s)<picture>.*?</picture>").stream().toList();
    }

    // ------------------------------------------------------------------ workflows

    /**
     * A workflow of .github/workflows/ as a tree. YAML 1.1 reads the key {@code on} as the boolean true; it is given
     * back as "on".
     */
    static JsonNode workflow(String file) {
        try {
            Object loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(
                    Files.readString(Path.of(".github/workflows").resolve(file)));
            Map<Object, Object> renamed = new LinkedHashMap<>();
            ((Map<?, ?>) loaded).forEach((key, value) -> renamed.put(Boolean.TRUE.equals(key) ? "on" : key, value));
            return JSON.valueToTree(renamed);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A job of a workflow, by its id. */
    static JsonNode job(JsonNode workflow, String id) {
        JsonNode job = workflow.path("jobs").path(id);
        if (job.isMissingNode()) {
            throw new AssertionError("no job '" + id + "'");
        }
        return job;
    }

    /** The steps of a job in order; given a workflow, of its one job. */
    static List<JsonNode> steps(JsonNode workflowOrJob) {
        JsonNode job = workflowOrJob.has("jobs") ? workflowOrJob.get("jobs").elements().next() : workflowOrJob;
        List<JsonNode> steps = new ArrayList<>();
        job.path("steps").forEach(steps::add);
        return steps;
    }

    /** The position of a step of a job (or of the one job of a workflow), found by its name, never by its index. */
    static int stepIndex(JsonNode workflow, String name) {
        List<JsonNode> steps = steps(workflow);
        for (int i = 0; i < steps.size(); i++) {
            if (name.equals(steps.get(i).path("name").asText())) {
                return i;
            }
        }
        throw new AssertionError("no step named '" + name + "'");
    }

    static JsonNode step(JsonNode workflow, String name) {
        return steps(workflow).get(stepIndex(workflow, name));
    }
}
