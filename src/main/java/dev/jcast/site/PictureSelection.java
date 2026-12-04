package dev.jcast.site;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import io.quarkiverse.roq.frontmatter.runtime.model.DocumentPage;
import io.quarkiverse.roq.frontmatter.runtime.model.Site;
import io.quarkiverse.roq.generator.runtime.RoqSelection;
import io.quarkiverse.roq.generator.runtime.SelectedPath;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Tells the generator about every resized image, which no page links to with an {@code href} the generator could
 * follow. The pictures are the ones the templates show, asked for through the same {@link JCastExtensions} methods,
 * plus the {@code page.picture('name')} calls in the text of an episode or article.
 */
@ApplicationScoped
public class PictureSelection {

    @Inject
    Site site;

    @Inject
    People people;

    @Inject
    Pictures pictures;

    /** The {@code page.picture('name')} calls in the text of an episode or article. */
    private static final Pattern PICTURE_IN_TEXT = Pattern.compile("page\\.picture\\('([^']+)'\\)");

    @Produces
    @Singleton
    RoqSelection pictures() {
        List<Pictures.Picture> used = new ArrayList<>();
        for (DocumentPage episode : Content.newestFirst(site, Content.EPISODES)) {
            used.add(JCastExtensions.thumbnailPicture(episode));
        }
        for (DocumentPage post : Content.newestFirst(site, Content.BLOG)) {
            used.add(JCastExtensions.blogPicture(post));
        }
        for (String collection : List.of(Content.EPISODES, Content.BLOG)) {
            for (DocumentPage page : Content.newestFirst(site, collection)) {
                inText(page).forEach(name -> used.add(JCastExtensions.picture(page, name)));
            }
        }
        people.map().values().forEach(person -> used.add(JCastExtensions.portraitPicture(person)));
        return new RoqSelection(pictures.used(used).stream()
                .map(path -> SelectedPath.builder().path(path).build()).toList());
    }

    private static List<String> inText(DocumentPage page) {
        try {
            Path source = Path.of(page.source().file().siteDirPath()).resolve(page.source().file().relativePath());
            return PICTURE_IN_TEXT.matcher(Files.readString(source)).results().map(m -> m.group(1)).toList();
        } catch (IOException | RuntimeException unreadable) {
            return List.of();
        }
    }
}
