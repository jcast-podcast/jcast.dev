package dev.jcast.site;

import io.quarkiverse.roq.frontmatter.runtime.model.DocumentPage;
import io.quarkiverse.roq.frontmatter.runtime.model.Page;
import io.quarkiverse.roq.frontmatter.runtime.model.RoqCollection;
import io.quarkiverse.roq.frontmatter.runtime.model.Site;
import io.quarkus.arc.Arc;
import io.quarkus.qute.RawString;
import io.quarkus.qute.TemplateExtension;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Qute extension methods used by the templates; the rules themselves live in {@link Content}. */
@TemplateExtension
public final class JCastExtensions {

    /** How long the summary on an article or episode card is, in characters. */
    static final int CARD_SUMMARY_CHARS = 250;

    private JCastExtensions() {
    }

    // ---------------------------------------------------------------- dates and text

    static String nlDate(ZonedDateTime date) {
        return Content.dutchDate(date);
    }

    static String isoDateTime(ZonedDateTime date) {
        return date == null ? "" : date.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    static String isoDate(ZonedDateTime date) {
        return date == null ? "" : date.format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    static String topicKey(String topicName) {
        return Content.topicKey(topicName);
    }

    // ---------------------------------------------------------------- pages

    static boolean isEpisode(Page page) {
        return Content.isEpisode(page);
    }

    static boolean isArticlePage(Page page) {
        return Content.isEpisode(page) || Content.isBlogPost(page);
    }

    static boolean isHome(Page page) {
        return Content.isHome(page);
    }

    static String badge(Page page) {
        return Content.badge(page, false);
    }

    static String shortBadge(Page page) {
        return Content.badge(page, true);
    }

    static boolean special(Page page) {
        return Content.isSpecial(page);
    }

    static String summary(Page page, int maxChars) {
        return Content.truncate(Content.summary(page), maxChars);
    }

    static int readingMinutes(Page page) {
        return Content.readingMinutes(page);
    }

    static List<String> cardTopics(Page page) {
        return Content.cardTopics(page);
    }

    static List<String> allTopics(Page page) {
        return Content.topics(page);
    }

    static List<People.Person> guests(Page page) {
        return Content.guests(page, people());
    }

    static List<Content.Author> authors(Page page) {
        return Content.authors(page, people());
    }

    static Content.Related related(Page page) {
        return Content.related(page);
    }

    /** Title for the head and breadcrumbs: a topic page shows its topic name. */
    static String displayTitle(Page page) {
        if (Content.isTopic(page)) {
            return page.data().getString("name");
        }
        String heading = page.data().getString("heading");
        return heading != null && !heading.isBlank() ? heading : page.title();
    }

    /**
     * Meta description: topic description, else page description, else for an article the summary its card shows
     * (UC-003 BR-004), else the site's.
     */
    static String metaDescription(Page page) {
        if (Content.isTopic(page)) {
            String d = page.data().getString("description");
            if (d != null && !d.isBlank()) {
                return d;
            }
        }
        String description = page.data().getString("description");
        if (description != null && !description.isBlank() && !Content.isTopic(page)) {
            return description;
        }
        if (Content.isBlogPost(page)) {
            return summary(page, CARD_SUMMARY_CHARS);
        }
        return settings().description();
    }

    static String thumbnailAlt(Page page) {
        String alt = page.data().getString("thumbnail_alt");
        return alt != null && !alt.isBlank() ? alt : "Thumbnail van aflevering " + page.title();
    }

    static String blogImageAlt(Page page) {
        String alt = page.data().getString("image_alt");
        return alt != null && !alt.isBlank() ? alt : "Afbeelding bij blogpost " + page.title();
    }

    static String thumbnail(Page page) {
        return Images.display(page, "thumbnail");
    }

    static String blogImage(Page page) {
        return Images.display(page, "image");
    }

    /** The episode image in the widths of a card or page header (UC-001 BR-007), see {@link Pictures}. */
    static Pictures.Picture thumbnailPicture(Page page) {
        return pictures().of(Images.display(page, "thumbnail"), Pictures.THUMBNAIL);
    }

    static Pictures.Picture blogPicture(Page page) {
        return pictures().of(Images.display(page, "image"), Pictures.THUMBNAIL);
    }

    static Pictures.Picture portraitPicture(People.Person person) {
        return pictures().of(person.portrait(), Pictures.PORTRAIT);
    }

    /**
     * A file attached to the page, for an image in the text of an article:
     * {@code {#include partials/picture img=page.picture('photo.png') alt="..." sizes="..." /}}. An image that cannot be
     * resized, such as an SVG, gives a plain {@code <img>}.
     */
    static Pictures.Picture picture(Page page, String name) {
        return pictures().of(Pictures.attached(page, name), Pictures.THUMBNAIL);
    }

    private static Pictures pictures() {
        return Arc.container().select(Pictures.class).get();
    }

    /** Absolute image for Open Graph and Twitter cards, falling back to the site logo. */
    static String socialImage(Page page) {
        String image = Images.social(page, "thumbnail", "image");
        return image != null ? image : Images.absolute(page, settings().ogImage());
    }

    /** The sitemap's lastmod: when the page last changed, see {@link LastModified}; empty when unknown. */
    static String sitemapLastmod(Page page) {
        ZonedDateTime changed = LastModified.of(page);
        return changed == null ? "" : isoDateTime(changed.withZoneSameInstant(Content.ZONE));
    }

    static RawString jsonLd(Page page) {
        return new RawString(JsonLd.render(page, settings(), podcast(), people()));
    }

    // ---------------------------------------------------------------- site

    static List<DocumentPage> episodesNewestFirst(Site site) {
        return Content.newestFirst(site, Content.EPISODES);
    }

    static List<DocumentPage> feedItems(Site site, String collection) {
        if ("all".equals(collection)) {
            List<DocumentPage> all = new ArrayList<>(Content.newestFirst(site, Content.EPISODES));
            all.addAll(Content.newestFirst(site, Content.BLOG));
            all.sort(Comparator.comparing(Page::date).reversed());
            return all;
        }
        return Content.newestFirst(site, collection);
    }

    static List<Content.SeasonGroup> bySeason(List<? extends Page> episodes) {
        return Content.groupBySeason(episodes);
    }

    static List<Content.TopicEntry> topicDirectory(Site site) {
        return Content.topicDirectory(site);
    }

    static Content.TopicItems topicItems(Page topicPage) {
        return Content.itemsAbout(topicPage.site(), topicPage.data().getString("id"));
    }

    /** The collections by name: Roq lists them in a different order on every build. */
    static List<RoqCollection> collectionsByName(Site site) {
        return site.collections().list().stream().sorted(Comparator.comparing(RoqCollection::id)).toList();
    }

    static int currentYear(Site site) {
        return ZonedDateTime.now().getYear();
    }

    private static Settings settings() {
        return Arc.container().select(Settings.class).get();
    }

    private static Podcast podcast() {
        return Arc.container().select(Podcast.class).get();
    }

    private static People people() {
        return Arc.container().select(People.class).get();
    }
}
