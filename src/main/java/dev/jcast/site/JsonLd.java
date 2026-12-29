package dev.jcast.site;

import io.quarkiverse.roq.frontmatter.runtime.model.Page;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Schema.org structured data for a page (port of the Hugo partial seo/jsonld.html). */
public final class JsonLd {

    /** Schema.org role names for the people on an episode or series. */
    static final String HOST = "host";
    static final String GUEST = "guest";

    private final Page page;
    private final Settings settings;
    private final Podcast podcast;
    private final People people;
    private final String base;
    private final String siteRoot;
    private final String seriesBase;
    private final String seriesId;

    JsonLd(Page page, Settings settings, Podcast podcast, People people) {
        this.page = page;
        this.settings = settings;
        this.podcast = podcast;
        this.people = people;
        this.siteRoot = page.site().url().absolute().replaceAll("/$", "");
        this.base = siteRoot + "/";
        this.seriesBase = podcast.url() != null ? podcast.url() : base;
        this.seriesId = seriesBase + "#podcast-series";
    }

    public static String render(Page page, Settings settings, Podcast podcast, People people) {
        JsonObject root = new JsonObject().put("@context", "https://schema.org")
                .put("@graph", new JsonLd(page, settings, podcast, people).graph());
        // Never let content close the script element.
        return root.encode().replace("</", "<\\/");
    }

    JsonArray graph() {
        JsonArray graph = new JsonArray();
        String title = page.site().title();
        String mainEntity = null;

        JsonObject org = new JsonObject().put("@type", "Organization").put("@id", base + "#org").put("name", title)
                .put("url", base);
        if (settings.ogImage() != null) {
            org.put("logo", Images.absolute(page, settings.ogImage()));
        }
        if (settings.description() != null) {
            org.put("description", settings.description());
        }
        String spotify = spotify();
        if (spotify != null) {
            org.put("sameAs", new JsonArray().add(spotify));
        }
        graph.add(org);

        graph.add(new JsonObject().put("@type", "WebSite").put("@id", base + "#website").put("name", title)
                .put("url", base).put("description", settings.description() == null ? "" : settings.description())
                .put("publisher", ref(base + "#org")));

        if (Content.isHome(page) || Content.isEpisode(page) || isEpisodeList()) {
            graph.add(series());
        }

        if (Content.isEpisode(page)) {
            mainEntity = episode(graph);
        }
        if (Content.isBlogPost(page)) {
            mainEntity = article(graph);
        }
        if (isBlogList()) {
            String blogId = siteRoot + "/blog/#blog";
            graph.add(new JsonObject().put("@type", "Blog").put("@id", blogId).put("name", pageTitle())
                    .put("url", permalink()).put("publisher", ref(base + "#org"))
                    .put("isPartOf", ref(base + "#website")));
            mainEntity = blogId;
        }

        JsonObject webpage = new JsonObject().put("@type", "WebPage").put("@id", permalink() + "#webpage")
                .put("url", permalink()).put("name", pageTitle()).put("isPartOf", ref(base + "#website"));
        if (mainEntity != null) {
            webpage.put("mainEntity", ref(mainEntity));
        }
        if (isAboutPage()) {
            JsonArray crew = crew(graph);
            if (!crew.isEmpty()) {
                webpage.put("about", crew);
            }
        }
        graph.add(webpage);

        if (!Content.isHome(page)) {
            JsonObject breadcrumb = breadcrumb();
            if (breadcrumb != null) {
                graph.add(breadcrumb);
            }
        }
        return graph;
    }

    private JsonObject series() {
        JsonObject series = new JsonObject().put("@type", "PodcastSeries").put("@id", seriesId)
                .put("name", podcast.name() != null ? podcast.name() : page.site().title())
                .put("description", podcast.description() != null ? podcast.description() : settings.description())
                .put("url", podcast.url() != null ? podcast.url() : base);
        if (podcast.inLanguage() != null) {
            series.put("inLanguage", podcast.inLanguage());
        }
        if (podcast.image() != null) {
            series.put("image", Images.absolute(page, podcast.image()));
        }
        if (podcast.webFeed() != null) {
            series.put("webFeed", Images.absolute(page, podcast.webFeed()));
        }
        Set<String> sameAs = new LinkedHashSet<>();
        // Platforms by key, as the Hugo site listed them.
        settings.platforms().stream().sorted(java.util.Comparator.comparing(Settings.Platform::key))
                .map(Settings.Platform::url).filter(JsonLd::present).map(String::trim).forEach(sameAs::add);
        if (podcast.sameAs() != null) {
            podcast.sameAs().stream().filter(JsonLd::present).map(String::trim).forEach(sameAs::add);
        }
        if (!sameAs.isEmpty()) {
            series.put("sameAs", new JsonArray(new ArrayList<>(sameAs)));
        }
        Set<String> hostKeys = new LinkedHashSet<>();
        if (podcast.seasons() != null) {
            podcast.seasons().forEach(s -> {
                if (s.hosts() != null) {
                    hostKeys.addAll(s.hosts());
                }
            });
        }
        JsonArray roles = hosts(new ArrayList<>(hostKeys));
        if (!roles.isEmpty()) {
            series.put("actor", roles);
        }
        return series;
    }

    private String episode(JsonArray graph) {
        Integer seasonNumber = Content.season(page);
        Podcast.Season season = podcast.season(seasonNumber);

        List<String> hostKeys = new ArrayList<>();
        JsonArray episodeHosts = page.data().getJsonArray("hosts");
        if (episodeHosts != null && !episodeHosts.isEmpty()) {
            episodeHosts.forEach(h -> hostKeys.add(h instanceof JsonObject o ? o.getString("id") : String.valueOf(h)));
        } else if (season != null && season.hosts() != null) {
            hostKeys.addAll(season.hosts());
        }
        JsonArray actors = hosts(hostKeys);

        Set<String> seen = new LinkedHashSet<>();
        for (String guestId : Content.guestIds(page)) {
            People.Person guest = people.get(guestId);
            if (guest == null || !present(guest.name()) || !seen.add(guestId.trim().toLowerCase(Locale.ROOT))) {
                continue;
            }
            String personId = guestId.startsWith("http") ? guestId : "guest-" + guestId;
            actors.add(role(GUEST, person(guest, personId)));
        }

        if (seasonNumber != null) {
            JsonObject s = new JsonObject().put("@type", "PodcastSeason")
                    .put("@id", seriesBase + "#season-" + seasonNumber).put("seasonNumber", seasonNumber)
                    .put("partOfSeries", ref(seriesId));
            if (season != null && season.image() != null) {
                s.put("image", Images.absolute(page, season.image()));
            }
            graph.add(s);
        }

        String description = page.data().getString("description");
        if (!present(description)) {
            description = Content.autoSummary(page);
        }
        String episodeId = permalink() + "#episode";
        JsonObject episode = new JsonObject().put("@type", "PodcastEpisode").put("@id", episodeId)
                .put("name", page.title()).put("url", permalink()).put("description", description)
                .put("datePublished", page.date().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                .put("partOfSeries", ref(seriesId));
        putLanguage(episode);
        audio(episode);
        Integer number = Content.integer(page.data().getValue("episode"));
        if (number != null) {
            episode.put("episodeNumber", number);
        }
        String image = Images.canonical(page, "thumbnail");
        if (image != null) {
            episode.put("image", image);
        }
        if (seasonNumber != null) {
            episode.put("partOfSeason", ref(seriesBase + "#season-" + seasonNumber));
        }
        if (!actors.isEmpty()) {
            episode.put("actor", actors);
        }
        graph.add(episode);
        return episodeId;
    }

    private String article(JsonArray graph) {
        String articleId = permalink() + "#article";
        JsonArray authors = new JsonArray();
        for (Content.Author author : Content.authors(page, people)) {
            if (author.profile() != null) {
                authors.add(person(author.profile(), "author-" + author.id()));
            } else if (present(author.name())) {
                authors.add(new JsonObject().put("@type", "Person").put("name", author.name()));
            }
        }
        JsonObject article = new JsonObject().put("@type", "BlogPosting").put("@id", articleId)
                .put("headline", page.title()).put("mainEntityOfPage", ref(permalink() + "#webpage"))
                .put("isPartOf", ref(siteRoot + "/blog/#blog")).put("url", permalink())
                .put("datePublished", page.date().format(DateTimeFormatter.ISO_LOCAL_DATE))
                .put("publisher", ref(base + "#org"))
                .put("description", JCastExtensions.metaDescription(page));
        putLanguage(article);
        ZonedDateTime modified = LastModified.of(page);
        if (modified != null) {
            article.put("dateModified",
                    modified.withZoneSameInstant(Content.ZONE).format(DateTimeFormatter.ISO_LOCAL_DATE));
        }
        if (!authors.isEmpty()) {
            article.put("author", authors);
        }
        String image = Images.social(page, "image");
        if (image != null) {
            article.put("image", image);
        }
        graph.add(article);
        return articleId;
    }

    /** The page's own {@code language} (an episode in English), else the language of the podcast. */
    private void putLanguage(JsonObject node) {
        String language = page.data().getString("language");
        if (!present(language)) {
            language = podcast.inLanguage();
        }
        if (present(language)) {
            node.put("inLanguage", language);
        }
    }

    /** The recording and its length, when the front matter has them. */
    private void audio(JsonObject episode) {
        Integer seconds = Content.integer(page.data().getValue("duration"));
        String duration = seconds == null ? null : Duration.ofSeconds(seconds).toString();
        if (duration != null) {
            episode.put("duration", duration);
        }
        String url = page.data().getString("audio");
        if (present(url)) {
            JsonObject audio = new JsonObject().put("@type", "AudioObject").put("contentUrl", url)
                    .put("encodingFormat", "audio/mpeg");
            if (duration != null) {
                audio.put("duration", duration);
            }
            episode.put("associatedMedia", audio);
        }
    }

    /** Adds the hosts the about page lists to the graph, and returns references to them. */
    private JsonArray crew(JsonArray graph) {
        JsonArray refs = new JsonArray();
        JsonArray listed = page.data().getJsonArray("hosts");
        if (listed == null) {
            return refs;
        }
        for (Object entry : listed) {
            String key = entry instanceof JsonObject o ? o.getString("id") : String.valueOf(entry);
            People.Person host = people.get(key);
            if (host != null && present(host.name())) {
                JsonObject person = person(host, "person-" + key);
                graph.add(person);
                refs.add(ref(person.getString("@id")));
            }
        }
        return refs;
    }

    private JsonObject breadcrumb() {
        String path = page.url().path().replaceAll("^/|/$", "");
        if (path.isEmpty()) {
            return null;
        }
        String[] segments = path.split("/");
        JsonArray items = new JsonArray().add(item(1, page.site().title(), base));
        if (segments.length == 1) {
            items.add(item(2, pageTitle(), permalink()));
        } else {
            String section = switch (segments[0]) {
                case "episodes" -> "Afleveringen";
                case "blog" -> "Blog";
                case "topics" -> "Onderwerpen";
                default -> Character.toUpperCase(segments[0].charAt(0)) + segments[0].substring(1);
            };
            items.add(item(2, section, siteRoot + "/" + segments[0] + "/"));
            items.add(item(3, pageTitle(), permalink()));
        }
        return new JsonObject().put("@type", "BreadcrumbList").put("@id", permalink() + "#breadcrumb")
                .put("itemListElement", items);
    }

    private JsonArray hosts(List<String> personKeys) {
        JsonArray roles = new JsonArray();
        for (String key : personKeys) {
            People.Person p = people.get(key);
            if (p != null && present(p.name())) {
                roles.add(role(HOST, person(p, null)));
            }
        }
        return roles;
    }

    /** A person in a role on the series or an episode: {@link #HOST} or {@link #GUEST}. */
    private static JsonObject role(String roleName, JsonObject person) {
        return new JsonObject().put("@type", "Role").put("roleName", roleName).put("actor", person);
    }

    private JsonObject person(People.Person data, String fallbackId) {
        JsonObject person = new JsonObject().put("@type", "Person").put("name", data.name());
        String id = present(data.id()) ? data.id() : fallbackId;
        if (present(id)) {
            person.put("@id", id.startsWith("http") ? id : base + "#" + id);
        }
        if (present(data.url())) {
            person.put("url", data.url());
        }
        // UC-007 BR-013: sameAs is the canonical list of the profile; the social links never stand in for it.
        List<String> sameAs = data.sameAs();
        if (sameAs != null && !sameAs.isEmpty()) {
            person.put("sameAs", new JsonArray(new ArrayList<>(sameAs)));
        }
        if (present(data.portrait())) {
            person.put("image", Images.absolute(page, data.portrait()));
        }
        return person;
    }

    private String spotify() {
        Settings.Platform p = settings.platform("spotify");
        if (p != null && present(p.url())) {
            return p.url();
        }
        if (podcast.sameAs() != null) {
            return podcast.sameAs().stream().filter(u -> u.contains("open.spotify.com/show")).findFirst().orElse(null);
        }
        return null;
    }

    private boolean isEpisodeList() {
        return page.url().path().startsWith("/episodes/") && !(page instanceof io.quarkiverse.roq.frontmatter.runtime.model.DocumentPage);
    }

    private boolean isAboutPage() {
        return "/about/".equals(page.url().path());
    }

    private boolean isBlogList() {
        return page.url().path().startsWith("/blog/") && !(page instanceof io.quarkiverse.roq.frontmatter.runtime.model.DocumentPage);
    }

    private String pageTitle() {
        return JCastExtensions.displayTitle(page);
    }

    private String permalink() {
        return page.url().absolute();
    }

    private static JsonObject item(int position, String name, String url) {
        return new JsonObject().put("@type", "ListItem").put("position", position).put("name", name).put("item", url);
    }

    private static JsonObject ref(String id) {
        return new JsonObject().put("@id", id);
    }

    private static boolean present(String s) {
        return s != null && !s.isBlank();
    }
}
