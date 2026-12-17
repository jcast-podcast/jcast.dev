///usr/bin/env jbang "$0" "$@" ; exit $?
//DEPS org.yaml:snakeyaml:2.5
//JAVA 25+

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Lists the episodes and articles on trunk whose date has come but that the live site does not show yet (UC-009).
 *
 * <p>Roq leaves a page dated in the future out of the build, and the site is only built when trunk moves. A post
 * merged ahead of its date would stay offline until some later, unrelated push. publish-due.yml runs this every half
 * hour and starts a deploy when it prints anything.
 *
 * <p>A page is due when it is not a draft and its date is now or earlier in Brussels time; a date without a time is
 * the start of that day, as Roq reads it. It is live when the live sitemap lists its address. Comparing with the live
 * site rather than with a date window means a missed or failed run is caught up by the next one.
 *
 * <p>Usage, from the root of the repository: {@code jbang scripts/publish/DuePages.java [sitemap-url]}. Prints one
 * address per line; exits 1 when the live sitemap cannot be read, so a failed check never looks like "nothing due".
 */
public class DuePages {

    static final String SITE = "https://jcast.dev";
    static final ZoneId BRUSSELS = ZoneId.of("Europe/Brussels");
    static final Pattern FRONT_MATTER = Pattern.compile("\\A---\\R(.*?)\\R---\\R", Pattern.DOTALL);
    static final Pattern LOC = Pattern.compile("<loc>\\s*([^<\\s]+)\\s*</loc>");

    public static void main(String[] args) throws IOException, InterruptedException {
        String sitemapUrl = args.length > 0 ? args[0] : SITE + "/sitemap.xml";
        Set<String> live = liveAddresses(sitemapUrl);
        ZonedDateTime now = ZonedDateTime.now(BRUSSELS);
        Set<String> due = new TreeSet<>();
        due.addAll(due(Path.of("content/episodes"), now, folder -> "/episodes/" + folder.toLowerCase(Locale.ROOT) + "/"));
        due.addAll(due(Path.of("content/blog"), now, null));
        due.stream().filter(address -> !live.contains(address)).forEach(System.out::println);
    }

    /** The addresses of the due pages of one collection; a blog article's address is its slug. */
    static Set<String> due(Path section, ZonedDateTime now, java.util.function.Function<String, String> address)
            throws IOException {
        Set<String> due = new TreeSet<>();
        if (!Files.isDirectory(section)) {
            return due;
        }
        List<Path> bundles;
        try (Stream<Path> folders = Files.list(section)) {
            bundles = folders.filter(Files::isDirectory).filter(f -> Files.exists(f.resolve("index.md"))).toList();
        }
        for (Path bundle : bundles) {
            Path page = bundle.resolve("index.md");
            Map<String, Object> fm;
            try {
                fm = frontMatter(page);
            } catch (YAMLException unreadable) {
                // One broken page must not keep the other due pages offline (UC-009 A4).
                System.err.println("warning: " + page + ": cannot read the front matter, left out");
                continue;
            }
            if (fm == null) {
                System.err.println("warning: " + page + ": no front matter, left out");
                continue;
            }
            if (Boolean.TRUE.equals(fm.get("draft"))) {
                continue;
            }
            ZonedDateTime date = date(page, fm.get("date"));
            if (date == null || date.isAfter(now)) {
                continue;
            }
            String folder = bundle.getFileName().toString();
            Object slug = fm.get("slug");
            due.add(SITE + (address != null ? address.apply(folder)
                    : "/blog/" + (slug == null ? folder : slug.toString()) + "/"));
        }
        return due;
    }

    /** A front matter date as Roq reads it: a date alone is the start of that day in Brussels. */
    static ZonedDateTime date(Path page, Object value) {
        if (value instanceof Date date) {
            // SnakeYAML reads a bare date as midnight UTC: keep the day, take Brussels midnight.
            ZonedDateTime utc = date.toInstant().atZone(ZoneOffset.UTC);
            return utc.toLocalTime().equals(LocalTime.MIDNIGHT)
                    ? utc.toLocalDate().atStartOfDay(BRUSSELS)
                    : utc.withZoneSameInstant(BRUSSELS);
        }
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        try {
            return LocalDate.parse(text).atStartOfDay(BRUSSELS);
        } catch (DateTimeParseException notADate) {
            try {
                return OffsetDateTime.parse(text).atZoneSameInstant(BRUSSELS);
            } catch (DateTimeParseException unreadable) {
                System.err.println("warning: " + page + ": cannot read the date '" + text + "', left out");
                return null;
            }
        }
    }

    static Map<String, Object> frontMatter(Path page) throws IOException {
        Matcher matcher = FRONT_MATTER.matcher(Files.readString(page));
        if (!matcher.find()) {
            return null;
        }
        Object parsed = new Yaml(new SafeConstructor(new LoaderOptions())).load(matcher.group(1));
        if (!(parsed instanceof Map<?, ?> map)) {
            return null;
        }
        return map.entrySet().stream().collect(Collectors.toMap(e -> String.valueOf(e.getKey()), e -> e.getValue() == null ? "" : e.getValue()));
    }

    static Set<String> liveAddresses(String sitemapUrl) throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(sitemapUrl))
                .timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofString());
        Set<String> addresses = new TreeSet<>();
        Matcher loc = LOC.matcher(response.body());
        while (loc.find()) {
            addresses.add(loc.group(1));
        }
        if (response.statusCode() != 200 || addresses.isEmpty()) {
            System.err.println("error: " + sitemapUrl + " answered " + response.statusCode() + " with "
                    + addresses.size() + " addresses; not deciding what is due");
            System.exit(1);
        }
        return addresses;
    }
}
