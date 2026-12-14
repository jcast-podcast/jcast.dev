package dev.jcast.site;

import io.quarkiverse.roq.frontmatter.runtime.model.DocumentPage;
import io.quarkiverse.roq.frontmatter.runtime.model.Page;
import io.quarkiverse.roq.frontmatter.runtime.model.RoqCollection;
import io.quarkiverse.roq.frontmatter.runtime.model.Site;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.text.Collator;
import java.text.Normalizer;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Domain view on the Roq pages: what an episode, an article and a topic are, independent of any template. The
 * template extensions in {@link JCastExtensions} delegate here, so the rules live (and are tested) in one place.
 */
public final class Content {

    public static final String EPISODES = "episodes";
    public static final String BLOG = "blog";
    public static final String TOPICS = "topics";

    /** The site's time zone, as config/application.properties sets it. */
    public static final ZoneId ZONE = ZoneId.of("Europe/Brussels");

    /** Cards and related content only look at the first topics of an item (UC-001 BR-005). */
    public static final int CARD_TOPICS = 3;
    static final int WORDS_PER_MINUTE = 200;
    static final int SUMMARY_WORDS = 70;

    private static final Locale DUTCH = Locale.forLanguageTag("nl-BE");
    private static final DateTimeFormatter DUTCH_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", DUTCH);
    private static final Pattern BLOCK_TAGS = Pattern.compile(
            "</?(p|div|br|li|ul|ol|h[1-6]|blockquote|pre|table|tr|td|th|figure|figcaption|section|article|hr)\\b[^>]*>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TAGS = Pattern.compile("<[^>]+>");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private Content() {
    }

    // ---------------------------------------------------------------- kinds

    public static boolean isEpisode(Page page) {
        return page instanceof DocumentPage d && EPISODES.equals(d.collectionId());
    }

    public static boolean isBlogPost(Page page) {
        return page instanceof DocumentPage d && BLOG.equals(d.collectionId());
    }

    public static boolean isTopic(Page page) {
        return page instanceof DocumentPage d && TOPICS.equals(d.collectionId());
    }

    public static boolean isHome(Page page) {
        return "/".equals(page.url().path());
    }

    /** Episodes or articles, newest first. */
    public static List<DocumentPage> newestFirst(Site site, String collection) {
        RoqCollection c = site.collections().get(collection);
        if (c == null) {
            return List.of();
        }
        List<DocumentPage> list = new ArrayList<>(c);
        list.sort(Comparator.comparing(Page::date, Comparator.nullsLast(Comparator.naturalOrder())).reversed());
        return list;
    }

    // ---------------------------------------------------------------- text

    /** "2 november 2026" (UC-002 BR-006). */
    public static String dutchDate(ZonedDateTime date) {
        return date == null ? "" : DUTCH_DATE.format(date);
    }

    public static String plain(String html) {
        if (html == null) {
            return "";
        }
        String text = BLOCK_TAGS.matcher(html).replaceAll(" ");
        text = TAGS.matcher(text).replaceAll("");
        text = text.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&rsquo;", "’").replace("&lsquo;", "‘")
                .replace("&ldquo;", "“").replace("&rdquo;", "”").replace("&hellip;", "…").replace("&ndash;", "–")
                .replace("&mdash;", "—");
        return SPACES.matcher(text).replaceAll(" ").trim();
    }

    /**
     * Cut at a word boundary and add "..." only when something was cut (UC-003 A1). A text that already ends in "..."
     * keeps that one mark. Only a first word longer than the limit is cut inside the word.
     */
    public static String truncate(String text, int maxChars) {
        if (text == null || text.length() <= maxChars) {
            return text == null ? "" : text;
        }
        String cut = text.substring(0, maxChars);
        if (!Character.isWhitespace(text.charAt(maxChars))) {
            int lastSpace = cut.lastIndexOf(' ');
            if (lastSpace > 0) {
                cut = cut.substring(0, lastSpace);
            }
        }
        return cut.strip() + "...";
    }

    public static int wordCount(Page page) {
        String text = plain(page.content());
        return text.isEmpty() ? 0 : SPACES.split(text).length;
    }

    /** Word count divided by 200, rounded up (UC-003 BR-001). */
    public static int readingMinutes(Page page) {
        return (wordCount(page) + WORDS_PER_MINUTE - 1) / WORDS_PER_MINUTE;
    }

    /** The automatic summary: the first 70 words of the text, with "..." when there are more (UC-003 A1). */
    public static String autoSummary(Page page) {
        return firstWords(plain(page.content()), SUMMARY_WORDS);
    }

    static String firstWords(String text, int count) {
        String[] words = text.isEmpty() ? new String[0] : SPACES.split(text);
        if (words.length <= count) {
            return String.join(" ", words);
        }
        return String.join(" ", List.of(words).subList(0, count)) + "...";
    }

    /** An article's own summary when it has one, else the automatic summary (UC-003 A1). */
    public static String summary(Page page) {
        String own = page.data().getString("summary");
        if (isBlogPost(page) && own != null && !own.isBlank()) {
            return plain(own);
        }
        return autoSummary(page);
    }

    // ---------------------------------------------------------------- episodes

    /** Numbered: "S02E05" or, on cards, "Aflevering 5"; a special: its label or "Special" (UC-001 BR-003). */
    public static String badge(Page page, boolean shortForm) {
        Integer season = season(page);
        Integer episode = integer(page.data().getValue("episode"));
        if (season != null && episode != null && season > 0 && episode > 0) {
            return shortForm ? "Aflevering " + episode : "S%02dE%02d".formatted(season, episode);
        }
        if (isSpecial(page)) {
            String label = page.data().getString("special_label");
            return label == null || label.isBlank() ? "Special" : label;
        }
        return "";
    }

    public static boolean isSpecial(Page page) {
        return page.data().getBoolean("special", false);
    }

    public static Integer season(Page page) {
        return integer(page.data().getValue("season"));
    }

    /**
     * The group of an episode: its season, or the specials (UC-001 BR-004). Every episode has a season (UC-007
     * BR-006); the front matter check stops one without, so here it is a bug, not something to guess around.
     */
    public static SeasonGroup.Key seasonKey(Page page) {
        if (isSpecial(page)) {
            return new SeasonGroup.Key("special", "Specials", true);
        }
        Integer s = season(page);
        if (s == null) {
            throw new IllegalStateException(page.source().file().relativePath() + " has no season (UC-007 BR-006)");
        }
        return new SeasonGroup.Key("season-" + s, "Seizoen " + s, false);
    }

    /** Consecutive episodes of the same season (or the specials) under one heading. */
    public static List<SeasonGroup> groupBySeason(List<? extends Page> episodes) {
        List<SeasonGroup> groups = new ArrayList<>();
        for (Page episode : episodes) {
            SeasonGroup.Key key = seasonKey(episode);
            if (groups.isEmpty() || !groups.getLast().key().equals(key)) {
                groups.add(new SeasonGroup(key, new ArrayList<>()));
            }
            groups.getLast().episodes().add(episode);
        }
        return groups;
    }

    public record SeasonGroup(Key key, List<Page> episodes) {
        public record Key(String id, String label, boolean special) {
        }

        public String label() {
            return key.label();
        }

        public boolean special() {
            return key.special();
        }
    }

    // ---------------------------------------------------------------- people

    /** Guest ids of an episode; older episodes use a single {@code guest} key. */
    public static List<String> guestIds(Page page) {
        List<String> ids = new ArrayList<>();
        JsonArray guests = page.data().getJsonArray("guests");
        if (guests != null && !guests.isEmpty()) {
            for (Object g : guests) {
                Object id = g instanceof JsonObject o ? o.getValue("id") : g;
                if (id != null && !String.valueOf(id).isBlank()) {
                    ids.add(String.valueOf(id));
                }
            }
        } else if (page.data().getValue("guest") != null) {
            ids.add(String.valueOf(page.data().getValue("guest")));
        }
        return ids;
    }

    /** Guests with a profile; a reference without profile is left out (UC-002 A2). */
    public static List<People.Person> guests(Page page, People people) {
        return guestIds(page).stream().map(people::get).filter(Objects::nonNull).toList();
    }

    /** Authors by profile id, or for older articles by bare name (UC-003 A2). */
    public static List<Author> authors(Page page, People people) {
        List<Author> authors = new ArrayList<>();
        JsonArray list = page.data().getJsonArray("authors");
        if (list != null) {
            for (Object a : list) {
                if (a instanceof JsonObject o) {
                    if (o.getString("id") != null) {
                        People.Person p = people.get(o.getString("id"));
                        if (p != null) {
                            authors.add(new Author(o.getString("id"), p.name(), p));
                        }
                    } else if (o.getString("name") != null) {
                        authors.add(new Author(null, o.getString("name"), null));
                    }
                }
            }
        } else if (page.data().getString("author") != null) {
            authors.add(new Author(null, page.data().getString("author"), null));
        }
        return authors;
    }

    public record Author(String id, String name, People.Person profile) {
    }

    // ---------------------------------------------------------------- topics

    /** "Developer Life" → "developer-life" (UC-004 BR-001), like Hugo's urlize. */
    public static String topicKey(String name) {
        String n = Normalizer.normalize(name.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return n.replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    public static List<String> topics(Page page) {
        JsonArray topics = page.data().getJsonArray("topics");
        if (topics == null) {
            return List.of();
        }
        return topics.stream().filter(Objects::nonNull).map(String::valueOf).toList();
    }

    public static List<String> cardTopics(Page page) {
        List<String> all = topics(page);
        return all.subList(0, Math.min(CARD_TOPICS, all.size()));
    }

    /** Episodes and articles about a topic, each newest first. */
    public static TopicItems itemsAbout(Site site, String topicId) {
        List<DocumentPage> episodes = newestFirst(site, EPISODES).stream()
                .filter(p -> topics(p).stream().anyMatch(t -> topicKey(t).equals(topicId))).toList();
        List<DocumentPage> posts = newestFirst(site, BLOG).stream()
                .filter(p -> topics(p).stream().anyMatch(t -> topicKey(t).equals(topicId))).toList();
        return new TopicItems(episodes, posts);
    }

    public record TopicItems(List<DocumentPage> episodes, List<DocumentPage> posts) {
        public int size() {
            return episodes.size() + posts.size();
        }

        /** Three items per page, episodes and articles counted together (UC-004 BR-002). */
        public int pages() {
            return Math.max(1, (size() + 2) / 3);
        }
    }

    /** Topic names in Dutch alphabetical order, ignoring case and accents (UC-004 Step 2). */
    private static final Collator TOPIC_ORDER = Collator.getInstance(Locale.of("nl", "BE"));

    /** All topic pages, alphabetically by name, that have at least one item (UC-004 Step 2). */
    public static List<TopicEntry> topicDirectory(Site site) {
        RoqCollection topics = site.collections().get(TOPICS);
        if (topics == null) {
            return List.of();
        }
        return topics.stream()
                .map(t -> new TopicEntry(t, itemsAbout(site, t.data().getString("id")).size()))
                .filter(e -> e.count() > 0)
                .sorted(Comparator.comparing(e -> e.page().data().getString("name"), TOPIC_ORDER))
                .toList();
    }

    public record TopicEntry(DocumentPage page, int count) {
    }

    // ---------------------------------------------------------------- related content

    /**
     * Related episodes and articles: first episodes sharing a guest (UC-002 BR-001), then content sharing two of the
     * first three topics, or for an article any episode sharing one topic (UC-002 BR-002, UC-003 BR-002); at most
     * three of each, newest first, no duplicates (UC-002 BR-003).
     */
    public static Related related(Page page) {
        Site site = page.site();
        List<DocumentPage> all = new ArrayList<>();
        all.addAll(newestFirst(site, EPISODES));
        all.addAll(newestFirst(site, BLOG));
        all.sort(Comparator.comparing(Page::date, Comparator.nullsLast(Comparator.naturalOrder())).reversed());

        Set<DocumentPage> episodes = new LinkedHashSet<>();
        Set<DocumentPage> posts = new LinkedHashSet<>();
        String self = page.url().path();

        List<String> guestIds = guestIds(page);
        if (!guestIds.isEmpty()) {
            for (DocumentPage candidate : all) {
                if (isEpisode(candidate) && !candidate.url().path().equals(self)
                        && guestIds(candidate).stream().anyMatch(guestIds::contains)) {
                    episodes.add(candidate);
                }
            }
        }

        List<String> topics = cardTopics(page);
        if (!topics.isEmpty()) {
            for (DocumentPage candidate : all) {
                if (candidate.url().path().equals(self)) {
                    continue;
                }
                long shared = cardTopics(candidate).stream().filter(topics::contains).count();
                boolean articleToEpisode = isBlogPost(page) && isEpisode(candidate) && shared > 0;
                if (shared > 1 || articleToEpisode) {
                    if (isEpisode(candidate)) {
                        episodes.add(candidate);
                    } else if (isBlogPost(candidate)) {
                        posts.add(candidate);
                    }
                }
            }
        }
        return new Related(episodes.stream().limit(3).toList(), posts.stream().limit(3).toList());
    }

    public record Related(List<DocumentPage> episodes, List<DocumentPage> posts) {
        public boolean isEmpty() {
            return episodes.isEmpty() && posts.isEmpty();
        }
    }

    // ---------------------------------------------------------------- helpers

    static Integer integer(Object value) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Integer.valueOf(s.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
