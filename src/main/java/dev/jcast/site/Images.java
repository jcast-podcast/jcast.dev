package dev.jcast.site;

import java.util.List;

import io.quarkiverse.roq.frontmatter.runtime.model.Page;

/**
 * Resolves the images named in front matter.
 * <p>
 * Episodes and articles are page bundles: their images are attached files. Older front matter still names a legacy
 * site path ({@code thumbnail: "/images/thumbnails/s01e01.webp"}, {@code image: "/images/blog/logo.png"}); those
 * paths stay published by {@code scripts/export-legacy-images.sh} (UC-007 BR-002), so the canonical image address of
 * such a page is the legacy path, while the page itself shows the attached file.
 */
public final class Images {

    private static final List<String> LEGACY_NAMES = List.of("thumbnail.webp", "thumbnail.png", "thumbnail.jpg",
            "thumbnail.jpeg", "thumbnails.webp", "thumbnails.png", "thumbnails.jpg", "thumbnails.jpeg");

    private Images() {
    }

    /** Address to show the image named by {@code key} (thumbnail, image), relative to the site; null when none. */
    public static String display(Page page, String key) {
        String value = page.data().getString(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.startsWith("http://") || value.startsWith("https://")) {
            return value;
        }
        String attached = attached(page, value);
        if (attached != null) {
            return attached;
        }
        return value.startsWith("/") ? value : null;
    }

    /** Absolute canonical address of the image named by {@code key}; the legacy path when the key holds one. */
    public static String canonical(Page page, String key) {
        String value = page.data().getString(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.startsWith("http://") || value.startsWith("https://")) {
            return value;
        }
        if (value.startsWith("/")) {
            return absolute(page, value);
        }
        String attached = attached(page, value);
        return attached == null ? null : absolute(page, attached);
    }

    /**
     * Image for social media previews: {@code social_image} when attached, else the canonical image of the first
     * fallback key that has one.
     */
    public static String social(Page page, String... fallbackKeys) {
        String social = page.data().getString("social_image");
        if (social != null && !social.isBlank()) {
            if (social.startsWith("/")) {
                return absolute(page, social);
            }
            String attached = attached(page, social);
            if (attached != null) {
                return absolute(page, attached);
            }
        }
        for (String key : fallbackKeys) {
            String c = canonical(page, key);
            if (c != null) {
                return c;
            }
        }
        return null;
    }

    public static String absolute(Page page, String path) {
        if (path == null || path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        }
        return page.site().url().absolute().replaceAll("/$", "") + (path.startsWith("/") ? path : "/" + path);
    }

    /** The attached file for a front matter value: same name, same base name, or the bundle's thumbnail. */
    private static String attached(Page page, String value) {
        List<String> files;
        try {
            files = page.files();
        } catch (RuntimeException notADirectoryPage) {
            return null;
        }
        String base = value.substring(value.lastIndexOf('/') + 1);
        for (String candidate : List.of(value, base)) {
            if (files.contains(candidate)) {
                return page.file(candidate).path();
            }
        }
        if (value.startsWith("/") || base.startsWith("thumbnail")) {
            for (String legacy : LEGACY_NAMES) {
                if (files.contains(legacy)) {
                    return page.file(legacy).path();
                }
            }
        }
        return null;
    }
}
