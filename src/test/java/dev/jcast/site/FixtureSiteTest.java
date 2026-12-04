package dev.jcast.site;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The fixture site (see {@link FixtureSiteProfile}) needs the site's own list pages, feeds and sitemap: Roq reads one
 * content folder and does not follow symbolic links, so they are copies. They must stay the pages the site serves, or
 * the fixture tests would check an old version.
 */
class FixtureSiteTest {

    private static final Path SITE = Path.of("content");
    private static final Path FIXTURE = Path.of("src/test/fixture-site/content");

    /** about.html is not on the list: the fixture lists its own hosts and topics on it. */
    private static final List<String> COPIES = List.of("404.html", "blog-feed.xml", "blog.html", "episodes-feed.xml",
            "episodes.html", "index.html", "index.xml", "sitemap.xml", "topics.html");

    @Test
    void listPagesAreCopiesOfTheSite() throws IOException {
        for (String page : COPIES) {
            assertThat(Files.readString(FIXTURE.resolve(page)))
                    .as("%s changed: copy content/%s to %s again", page, page, FIXTURE)
                    .isEqualTo(Files.readString(SITE.resolve(page)));
        }
    }
}
