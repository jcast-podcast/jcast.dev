///usr/bin/env jbang "$0" "$@" ; exit $?
//DEPS org.jsoup:jsoup:1.24.1
//JAVA 25+

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Checks the site Roq generated, after the build and before the deploy (UC-007 step 7, A6, BR-008): every internal link, image, script,
 * stylesheet and player must point at a file that exists in the output, so a broken site never replaces the live one.
 * The sitemap and the RSS feeds are checked the same way.
 *
 * <p>Two kinds of dead link, and only one stops a deploy. A link the templates emit (navigation, pagination, cards,
 * thumbnails, feeds) is broken on every page that uses the template: that is a bug in this repository and an error.
 * A link a crew member typed in the text of an episode or article ({@code .episode-body}, without the platform links
 * in {@code .episode-meta}) is reported as a warning: it is fixed in that one page and should not block the release
 * of the next episode.
 *
 * <p>It reads files instead of making requests, so it needs no server. External links are not checked: another site
 * being down is no reason to stop a deploy of this one.
 *
 * <p>A page that moved keeps its earlier address as an alias (UC-007 BR-012): Roq writes a redirect page there. With
 * the live sitemap, fetched before the deploy, every address the live site has must still be in the build, as the page
 * or as its redirect, so a restructuring never leaves a dead address behind. A link to a redirect page works, but
 * costs the reader a detour: it is a warning, to be replaced by the new address.
 *
 * <p>Usage, from the root of the repository: {@code jbang scripts/validate/BuiltSite.java [output-dir]
 * [live-sitemap]}; the output directory defaults to {@code target/roq}. An empty or missing live sitemap (the live
 * site could not be read) skips that check.
 */
public class BuiltSite {

    static final String SITE = "https://jcast.dev";

    /** Every attribute that loads or links another file of the site. */
    static final String LINKS = "a[href], link[href], img[src], script[src], iframe[src], source[src], source[srcset],"
            + " img[srcset], video[src], video[poster], audio[src]";

    /** Where the text a crew member wrote is rendered; everything else comes from a template. */
    static final String AUTHORED = ".episode-body";
    static final String TEMPLATE_INSIDE_AUTHORED = ".episode-meta";

    private final Path output;
    private final Map<String, Set<String>> errors = new TreeMap<>();
    private final Map<String, Set<String>> warnings = new TreeMap<>();
    /** The redirect pages of the build (the aliases), by their address, with the address they lead to. */
    private final Map<String, String> redirects = new TreeMap<>();
    private final Set<String> lost = new TreeSet<>();
    private int checked;

    BuiltSite(Path output) {
        this.output = output;
    }

    public static void main(String[] args) throws IOException {
        Path output = Path.of(args.length > 0 ? args[0] : "target/roq");
        if (!Files.isDirectory(output)) {
            System.out.println("error: " + output + " is missing; generate the site first");
            System.exit(1);
        }
        BuiltSite check = new BuiltSite(output);
        check.run();
        if (args.length > 1) {
            check.keepsLiveAddresses(Path.of(args[1]));
        }
        System.exit(check.print());
    }

    void run() throws IOException {
        try (Stream<Path> files = Files.walk(output)) {
            for (Path file : files.filter(f -> f.getFileName().toString().equals("index.html")).toList()) {
                Element refresh = Jsoup.parse(file.toFile(), StandardCharsets.UTF_8.name())
                        .selectFirst("meta[http-equiv=refresh]");
                if (refresh != null) {
                    String address = "/" + output.relativize(file.getParent()).toString().replace('\\', '/');
                    redirects.put(address.endsWith("/") ? address : address + "/",
                            refresh.attr("content").replaceFirst("(?i)^\\s*\\d+\\s*;\\s*url=", ""));
                }
            }
        }
        try (Stream<Path> files = Files.walk(output)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                String name = file.getFileName().toString();
                if (name.endsWith(".html")) {
                    checkPage(file);
                } else if (name.endsWith(".xml")) {
                    checkFeed(file);
                }
            }
        }
    }

    private void checkPage(Path file) throws IOException {
        Document page = Jsoup.parse(file.toFile(), StandardCharsets.UTF_8.name(), SITE + "/" + output.relativize(file));
        boolean redirect = page.selectFirst("meta[http-equiv=refresh]") != null;
        for (Element element : page.select(LINKS)) {
            boolean authored = element.closest(AUTHORED) != null && element.closest(TEMPLATE_INSIDE_AUTHORED) == null;
            for (String link : links(element)) {
                check(file, link, authored);
                if (!redirect) {
                    checkNotMoved(file, link);
                }
            }
        }
    }

    /** UC-007 BR-012: a link to an earlier address of a page is a warning, with the address to use instead. */
    private void checkNotMoved(Path from, String link) {
        String path = sitePath(link);
        if (path == null) {
            return;
        }
        String target = redirects.get(path.endsWith("/") ? path : path + "/");
        if (target != null) {
            warnings.computeIfAbsent("/" + output.relativize(from), p -> new TreeSet<>())
                    .add(link + " (moved, link to " + target + ")");
        }
    }

    /**
     * UC-007 BR-012, A9 and A10: every address of the live sitemap is still served by the build, as the page or as the
     * redirect of an alias. A page that moved without an alias would leave a dead address behind.
     */
    void keepsLiveAddresses(Path liveSitemap) throws IOException {
        if (!Files.isRegularFile(liveSitemap) || Files.size(liveSitemap) == 0) {
            System.out.println("warning: no live sitemap at " + liveSitemap + "; the addresses of the live site are not"
                    + " checked");
            return;
        }
        Document sitemap = Jsoup.parse(Files.readString(liveSitemap), SITE, Parser.xmlParser());
        for (Element loc : sitemap.select("loc")) {
            String path = sitePath(loc.text());
            if (path != null) {
                checked++;
                if (!exists(path)) {
                    lost.add(path);
                }
            }
        }
    }

    /** The sitemap and the feeds name absolute addresses of the site's own pages. */
    private void checkFeed(Path file) throws IOException {
        Document feed = Jsoup.parse(Files.readString(file), SITE, Parser.xmlParser());
        for (Element element : feed.select("loc, link, guid, enclosure[url]")) {
            String link = element.hasAttr("url") ? element.attr("url") : element.text();
            if (link.startsWith(SITE)) {
                check(file, link, false);
            }
        }
    }

    private static List<String> links(Element element) {
        List<String> links = new ArrayList<>();
        for (String attribute : List.of("href", "src", "poster")) {
            if (element.hasAttr(attribute)) {
                links.add(element.attr(attribute));
            }
        }
        if (element.hasAttr("srcset")) {
            for (String candidate : element.attr("srcset").split(",")) {
                links.add(candidate.trim().split("\\s+")[0]);
            }
        }
        return links;
    }

    private void check(Path from, String link, boolean authored) {
        String path = sitePath(link);
        if (path == null) {
            return;
        }
        checked++;
        if (!exists(path)) {
            String page = "/" + output.relativize(from);
            (authored ? warnings : errors).computeIfAbsent(page, p -> new TreeSet<>()).add(link);
        }
    }

    /** The path of a link to this site, or null for an external link, an anchor, mail and the like. */
    private static String sitePath(String link) {
        String value = link.trim();
        if (value.isEmpty() || value.startsWith("#")) {
            return null;
        }
        if (value.startsWith(SITE + "/") || value.equals(SITE)) {
            value = value.substring(SITE.length());
        } else if (value.startsWith("//") || value.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")) {
            return null;
        }
        if (!value.startsWith("/")) {
            // Relative links do not occur in the templates; resolving them needs the page, so leave them to the
            // browser test rather than guess.
            return null;
        }
        String path = URI.create("x:" + value.replace(" ", "%20")).getSchemeSpecificPart();
        int cut = indexOfAny(path, '?', '#');
        return URLDecoder.decode(cut < 0 ? path : path.substring(0, cut), StandardCharsets.UTF_8);
    }

    /** A path is served when it names a file, or a folder with an index.html (the address of a page). */
    private boolean exists(String path) {
        Path target = output.resolve(path.substring(1)).normalize();
        if (!target.startsWith(output.normalize())) {
            return false;
        }
        if (path.endsWith("/")) {
            return Files.isRegularFile(target.resolve("index.html"));
        }
        return Files.isRegularFile(target) || Files.isRegularFile(target.resolve("index.html"));
    }

    private static int indexOfAny(String text, char... chars) {
        int first = -1;
        for (char c : chars) {
            int i = text.indexOf(c);
            if (i >= 0 && (first < 0 || i < first)) {
                first = i;
            }
        }
        return first;
    }

    int print() {
        boolean actions = System.getenv("GITHUB_ACTIONS") != null;
        print(warnings, "warning", actions);
        print(errors, "error", actions);
        lost.forEach(path -> System.out.println(actions
                ? "::error::" + path + " is live but not in the build: add it to the aliases of the page that"
                        + " replaces it"
                : "error: " + path + " is live but not in the build: add it to the aliases of the page that replaces"
                        + " it"));
        int errorCount = errors.values().stream().mapToInt(Set::size).sum() + lost.size();
        int warningCount = warnings.values().stream().mapToInt(Set::size).sum();
        System.out.println(checked + " link(s) checked: " + errorCount + " error(s), " + warningCount + " warning(s)");
        return errorCount == 0 ? 0 : 1;
    }

    private static void print(Map<String, Set<String>> problems, String kind, boolean actions) {
        problems.forEach((page, links) -> links.forEach(link -> System.out.println(actions
                ? "::" + kind + "::" + page + " links to " + link + ", which is not in the site"
                : kind + ": " + page + ": " + link + " is not in the site")));
    }
}
