package dev.jcast.site;

import io.vertx.core.buffer.Buffer;
import io.vertx.ext.web.Router;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

/**
 * Serves the resized images {@link Pictures} offers, such as {@code /episodes/x/thumbnail-640w.webp}, ahead of Roq's
 * own handler. An address that matches the pattern but names no image of the site is passed on, and so ends as a 404.
 */
@ApplicationScoped
public class PictureRoute {

    @Inject
    Pictures pictures;

    void register(@Observes Router router) {
        router.getWithRegex(Pictures.VARIANT.pattern()).order(Integer.MIN_VALUE + 100).blockingHandler(context -> {
            Pictures.Variant variant = pictures.variant(context.normalizedPath());
            if (variant == null) {
                context.next();
                return;
            }
            context.response().putHeader("Content-Type", variant.contentType())
                    .end(Buffer.buffer(variant.bytes()));
        });
    }
}
