package dev.jcast.site;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import com.luciad.imageio.webp.WebPImageReaderSpi;
import com.luciad.imageio.webp.WebPImageWriterSpi;
import com.luciad.imageio.webp.WebPWriteParam;

import io.quarkiverse.roq.frontmatter.runtime.model.DocumentPage;
import io.quarkiverse.roq.frontmatter.runtime.model.Page;
import io.quarkiverse.roq.frontmatter.runtime.model.Site;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Responsive images (UC-001 BR-007, UC-007 BR-007): every thumbnail and portrait is offered in a few widths, as WebP
 * and as JPEG, so a phone does
 * not download the 1200 pixel original to show it 320 pixels wide.
 * <p>
 * Roq has no image processing. A variant has an address next to its original, {@code thumbnail.webp} giving
 * {@code thumbnail-640w.webp} and {@code thumbnail-640w.jpg}; {@link PictureRoute} serves it, made here on the first
 * request and kept in a cache folder, and {@link PictureSelection} hands every variant the site uses to the generator.
 * Dev mode and the generated site therefore serve the same files.
 */
@Singleton
public class Pictures {

    /** Episode and article images: cards, and the image at the top of the page. */
    public static final List<Integer> THUMBNAIL = List.of(320, 640, 1024);
    /** Portraits of hosts, guests and authors. */
    public static final List<Integer> PORTRAIT = List.of(96, 192, 320);

    static final Set<Integer> WIDTHS = Set.of(96, 192, 320, 640, 1024);
    static final Pattern VARIANT = Pattern.compile("^(/.+)-(\\d+)w\\.(webp|jpg)$");
    private static final List<String> EXTENSIONS = List.of("webp", "png", "jpg", "jpeg");
    private static final float QUALITY = 0.85f;
    /** Bump to throw away the cached variants after a change in how they are made. */
    private static final String RECIPE = "1";

    static {
        System.setProperty("java.awt.headless", "true");
    }

    private final Map<Path, Size> sizes = new ConcurrentHashMap<>();
    private volatile Map<String, Path> bundles;

    @Inject
    Site site;

    @ConfigProperty(name = "jcast.pictures.cache", defaultValue = "target/pictures")
    Path cache;

    public record Size(int width, int height) {
    }

    /**
     * An image ready for a {@code <picture>}: without sets when there is nothing to resize (an external address, a
     * file that cannot be read), in which case the template shows a plain {@code <img>}.
     */
    public record Picture(String src, String webpSet, String jpgSet, Integer width, Integer height) {

        public boolean responsive() {
            return webpSet != null;
        }
    }

    /** The picture for an image address of the site, in the given widths; null when there is no address. */
    public Picture of(String url, List<Integer> widths) {
        if (url == null || url.isBlank()) {
            return null;
        }
        Path source = source(url);
        Size size = source == null ? null : size(source);
        if (size == null || !source.equals(source(stem(url)))) {
            return new Picture(url, null, null, null, null);
        }
        String stem = stem(url);
        int middle = widths.get(widths.size() / 2);
        return new Picture(stem + "-" + middle + "w.jpg", set(stem, widths, "webp"), set(stem, widths, "jpg"), middle,
                Math.round((float) size.height() * middle / size.width()));
    }

    /** The address of a file attached to a page, or the name as given when it is not attached. */
    static String attached(Page page, String name) {
        try {
            return page.files().contains(name) ? page.file(name).path() : name;
        } catch (RuntimeException notADirectoryPage) {
            return name;
        }
    }

    /** Every variant address the given picture uses. */
    static List<String> variants(Picture picture) {
        if (picture == null || !picture.responsive()) {
            return List.of();
        }
        return Pattern.compile(",\\s*").splitAsStream(picture.webpSet() + ", " + picture.jpgSet())
                .map(candidate -> candidate.split("\\s+")[0]).toList();
    }

    /** The bytes of a variant address, or null when it names no variant of an image of this site. */
    public Variant variant(String path) {
        Matcher matcher = VARIANT.matcher(path);
        if (!matcher.matches()) {
            return null;
        }
        int width = Integer.parseInt(matcher.group(2));
        Path source = source(matcher.group(1));
        if (source == null || !WIDTHS.contains(width)) {
            return null;
        }
        String format = matcher.group(3);
        return new Variant(format.equals("webp") ? "image/webp" : "image/jpeg", cached(source, width, format));
    }

    public record Variant(String contentType, byte[] bytes) {
    }

    private static String stem(String url) {
        int dot = url.lastIndexOf('.');
        return dot > url.lastIndexOf('/') ? url.substring(0, dot) : url;
    }

    private static String set(String stem, List<Integer> widths, String format) {
        return widths.stream().map(w -> stem + "-" + w + "w." + format + " " + w + "w")
                .collect(Collectors.joining(", "));
    }

    /**
     * The file behind an image address: {@code /images/...} lives in {@code public/}, anything else is a file
     * attached to an episode or article. An address without extension takes the first of webp, png, jpg, jpeg.
     */
    Path source(String url) {
        if (url.startsWith("http://") || url.startsWith("https://") || !url.startsWith("/") || url.contains("..")) {
            return null;
        }
        int slash = url.lastIndexOf('/');
        String dir = url.substring(0, slash + 1);
        String name = url.substring(slash + 1);
        Path folder = dir.startsWith("/images/") ? siteDir().resolve("public" + dir) : bundles().get(dir);
        if (folder == null) {
            return null;
        }
        if (name.equals(stem(name))) {
            for (String extension : EXTENSIONS) {
                Path candidate = folder.resolve(name + "." + extension);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
            return null;
        }
        Path file = folder.resolve(name);
        return EXTENSIONS.contains(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT))
                && Files.isRegularFile(file) ? file : null;
    }

    /** The address of every episode and article, with the folder its files are in. */
    private Map<String, Path> bundles() {
        if (bundles == null) {
            Map<String, Path> found = new ConcurrentHashMap<>();
            for (String collection : List.of(Content.EPISODES, Content.BLOG)) {
                for (DocumentPage page : Content.newestFirst(site, collection)) {
                    found.putIfAbsent(page.url().path(), folder(page));
                }
            }
            bundles = found;
        }
        return bundles;
    }

    private static Path folder(Page page) {
        return Path.of(page.source().file().siteDirPath()).resolve(page.source().file().relativePath()).getParent();
    }

    private Path siteDir() {
        return Path.of(site.index().source().file().siteDirPath());
    }

    private Size size(Path source) {
        return sizes.computeIfAbsent(source, file -> {
            try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
                ImageReader reader = reader(file);
                reader.setInput(in);
                try {
                    return new Size(reader.getWidth(0), reader.getHeight(0));
                } finally {
                    reader.dispose();
                }
            } catch (IOException | RuntimeException unreadable) {
                return null;
            }
        });
    }

    /** A variant from the cache, made first when it is not there. The key covers the source's size and date. */
    private byte[] cached(Path source, int width, String format) {
        try {
            String key = source.toAbsolutePath() + "|" + Files.size(source) + "|" + Files.getLastModifiedTime(source)
                    + "|" + width + "|" + format + "|" + RECIPE;
            Path file = cache.resolve(sha1(key) + "." + format);
            if (Files.isRegularFile(file)) {
                return Files.readAllBytes(file);
            }
            byte[] bytes = encode(resize(read(source), width), format);
            Files.createDirectories(cache);
            Path partial = Files.createTempFile(cache, "variant", ".part");
            Files.write(partial, bytes);
            Files.move(partial, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            return bytes;
        } catch (IOException e) {
            throw new UncheckedIOException("cannot make the " + width + "w " + format + " of " + source, e);
        }
    }

    private static BufferedImage read(Path source) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(source.toFile())) {
            ImageReader reader = reader(source);
            reader.setInput(in);
            try {
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    /** WebP through its own reader, so it works whatever class loader ImageIO's registry saw first. */
    private static ImageReader reader(Path file) throws IOException {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".webp")) {
            return new WebPImageReaderSpi().createReaderInstance(null);
        }
        Iterator<ImageReader> readers = ImageIO.getImageReadersBySuffix(name.substring(name.lastIndexOf('.') + 1));
        if (!readers.hasNext()) {
            throw new IOException("no reader for " + file);
        }
        return readers.next();
    }

    /**
     * Scaled to the width, keeping the proportions. Halving step by step before the last, smaller step keeps the
     * detail a single jump from 1200 to 96 pixels would lose. Smaller originals are scaled up, as Hugo did.
     */
    static BufferedImage resize(BufferedImage image, int width) {
        int height = Math.max(1, Math.round((float) image.getHeight() * width / image.getWidth()));
        BufferedImage current = image;
        while (current.getWidth() / 2 >= width) {
            current = draw(current, current.getWidth() / 2, Math.max(1, current.getHeight() / 2));
        }
        return draw(current, width, height);
    }

    private static BufferedImage draw(BufferedImage image, int width, int height) {
        BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(image, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return target;
    }

    static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageWriter writer;
        ImageWriteParam param;
        BufferedImage pixels;
        if (format.equals("webp")) {
            writer = new WebPImageWriterSpi().createWriterInstance(null);
            WebPWriteParam webp = new WebPWriteParam(Locale.ROOT);
            webp.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            webp.setCompressionType(webp.getCompressionTypes()[WebPWriteParam.LOSSY_COMPRESSION]);
            webp.setCompressionQuality(QUALITY);
            param = webp;
            pixels = image;
        } else {
            writer = ImageIO.getImageWritersByFormatName("jpeg").next();
            param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(QUALITY);
            pixels = opaque(image);
        }
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(pixels, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    /** JPEG has no transparency: a transparent logo is laid on white, as Hugo did. */
    private static BufferedImage opaque(BufferedImage image) {
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.drawImage(image, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }

    private static String sha1(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Every variant address the site's pages use, for the generator. */
    Set<String> used(List<Picture> pictures) {
        Set<String> paths = new LinkedHashSet<>();
        pictures.forEach(picture -> paths.addAll(variants(picture)));
        return paths;
    }
}
