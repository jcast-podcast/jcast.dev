package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * UC-005: the about page. The hosts and their order are those the about page's own front matter lists (BR-001),
 * their texts and links come from data/people.
 */
@QuarkusTest
@RoqAndRoll(port = 18205) // its own port, see RoqServerReady
@Tag("UC-005")
@DisplayName("UC-005 Meet The Crew")
class UC005MeetTheCrewTest {

    /** A host as shown on the about page. */
    private record Crew(String name, String intro, String picture, List<String> links) {
    }

    private final JsonNode settings = dataFile("settings.yml");

    private static List<String> hostIds() {
        List<String> ids = new ArrayList<>();
        frontMatter("about.html").get("hosts").forEach(h -> ids.add(h.get("id").asText()));
        return ids;
    }

    private static List<Crew> crew() {
        String html = get("/about/");
        List<Crew> crew = new ArrayList<>();
        for (String member : allMatches(html, "(?s)<article class=\"crew-member\">.*?</article>")) {
            crew.add(new Crew(text(firstMatch(member, "(?s)<h3>(.*?)</h3>")),
                    text(firstMatch(member, "(?s)<div class=\"crew-info\">.*?<p>(.*?)</p>")),
                    firstMatch(member, "(?s)<picture>.*?</picture>"),
                    allMatches(member, "<a href=\"([^\"]+)\"[^>]*aria-label")));
        }
        return crew;
    }

    @Test
    @DisplayName("Precondition: every host of the about page has a person profile")
    void hostsHaveAProfile() {
        assertThat(hostIds()).isNotEmpty();
        for (String id : hostIds()) {
            assertThat(person(id).get("name").asText()).isNotBlank();
        }
    }

    @Test
    @DisplayName("Step 1: the about page can be opened")
    void aboutPageOpens() {
        String html = get("/about/");
        assertThat(text(firstMatch(html, "(?s)<h1 class=\"list-page-title\">(.*?)</h1>")))
                .isEqualTo(frontMatter("about.html").get("title").asText());
    }

    @Test
    @DisplayName("Step 2: shows who the podcast is for")
    void showsWhoThePodcastIsFor() {
        String html = text(get("/about/"));
        assertThat(html).contains("Voor wie:").contains("developers").contains("architects").contains("tech leads");
    }

    @Test
    @DisplayName("Step 2: shows where to listen: the website, Spotify, Apple Podcasts and the podcast feed")
    void showsWhereToListen() {
        String html = get("/about/");
        String line = firstMatch(html, "(?s)<strong>Luisteren:</strong>(.*?)</p>");
        assertThat(line).isNotNull();
        List<String> links = allMatches(line, "<a href=\"([^\"]+)\"");
        assertThat(links).contains("/episodes/", platformUrl("spotify"), platformUrl("apple"),
                dataFile("podcast.yml").get("webFeed").asText());
        when().get("/episodes/").then().statusCode(200);
    }

    @Test
    @DisplayName("Step 2: shows how to contact the crew: Instagram and e-mail")
    void showsHowToContactTheCrew() {
        String html = get("/about/");
        String line = firstMatch(html, "(?s)<strong>Hallo zeggen\\?</strong>(.*?)</p>");
        assertThat(line).isNotNull();
        assertThat(allMatches(line, "<a href=\"([^\"]+)\"")).containsExactly(settings.get("instagram").asText(),
                "mailto:" + settings.get("email").asText());
    }

    @Test
    @DisplayName("Step 3: shows the main topics of the podcast")
    void showsTheMainTopics() {
        List<String> expected = new ArrayList<>();
        frontMatter("about.html").get("topics").forEach(t -> expected.add(t.asText()));
        String pills = firstMatch(get("/about/"), "(?s)<div class=\"about-card-topics\".*?</div>");
        assertThat(allMatches(pills, "(?s)<a class=\"topic-pill\" [^>]*>(.*?)</a>").stream().map(SiteSupport::text))
                .containsExactlyElementsOf(expected);
        assertThat(allMatches(pills, "<a class=\"topic-pill\" href=\"([^\"]+)\"")).containsExactlyElementsOf(
                expected.stream().map(t -> "/topics/" + topicKey(t) + "/").toList());
    }

    @Test
    @DisplayName("Step 4, BR-001: shows each host, in the order the about page lists them")
    void showsEachHostInOrder() {
        List<String> expected = hostIds().stream().map(id -> person(id).get("name").asText()).toList();
        assertThat(text(get("/about/"))).contains("De JCrew");
        assertThat(crew().stream().map(Crew::name).toList()).containsExactlyElementsOf(expected);
    }

    @Test
    @DisplayName("Step 4: shows each host's portrait as a picture with WebP and JPEG (UC-001 BR-007)")
    void showsThePortraits() {
        List<Crew> crew = crew();
        List<String> ids = hostIds();
        for (int i = 0; i < ids.size(); i++) {
            String stem = stem(person(ids.get(i)).get("image").asText());
            assertThat(crew.get(i).picture()).as("portrait of %s", crew.get(i).name())
                    .contains("<source type=\"image/webp\" srcset=\"" + stem + "-")
                    .contains(stem + "-").containsPattern("width=\"\\d+\" height=\"\\d+\"");
        }
    }

    @Test
    @DisplayName("Step 4: shows a short introduction of each host (the about text)")
    void showsTheIntroduction() {
        List<Crew> crew = crew();
        List<String> ids = hostIds();
        for (int i = 0; i < ids.size(); i++) {
            JsonNode host = person(ids.get(i));
            assertThat(host.get("about_blurb")).as("%s has an about text", ids.get(i)).isNotNull();
            assertThat(crew.get(i).intro()).as("introduction of %s", host.get("name").asText())
                    .isEqualTo(normalized(host.get("about_blurb").asText()));
        }
    }

    @Test
    @DisplayName("BR-002: a host shows the website, LinkedIn and Instagram links that are filled in")
    void hostShowsTheLinksThatAreFilledIn() {
        List<Crew> crew = crew();
        List<String> ids = hostIds();
        for (int i = 0; i < ids.size(); i++) {
            JsonNode host = person(ids.get(i));
            List<String> expected = new ArrayList<>();
            addIfFilled(expected, host.get("url"));
            addIfFilled(expected, host.path("socials").get("linkedin"));
            addIfFilled(expected, host.path("socials").get("instagram"));
            assertThat(crew.get(i).links()).as("links of %s", host.get("name").asText())
                    .containsExactlyElementsOf(expected);
        }
    }

    @Test
    @DisplayName("BR-002: a link that is not filled in is not shown, and no other profile is shown")
    void hostShowsNoLinksThatAreNotFilledIn() {
        // Viktor has a website and LinkedIn but no Instagram; Maarten and Oumaima also have GitHub, which is not shown.
        JsonNode viktor = person("viktor-van-steenweghen");
        assertThat(viktor.path("socials").has("instagram")).isFalse();
        Crew shown = crew().stream().filter(c -> c.name().equals(viktor.get("name").asText())).findFirst().orElseThrow();
        assertThat(shown.links()).noneMatch(l -> l.contains("instagram"));
        for (String id : List.of("maarten-casteels", "oumaima-zerouali")) {
            JsonNode host = person(id);
            assertThat(host.path("socials").get("github")).as("%s has GitHub in the data", id).isNotNull();
            Crew crew = crew().stream().filter(c -> c.name().equals(host.get("name").asText())).findFirst().orElseThrow();
            assertThat(crew.links()).as("links of %s", id).noneMatch(l -> l.contains("github.com"));
        }
        JsonNode maarten = person("maarten-casteels");
        assertThat(maarten.path("socials").has("instagram")).isFalse();
        assertThat(crew().stream().filter(c -> c.name().equals(maarten.get("name").asText())).findFirst().orElseThrow()
                .links()).noneMatch(l -> l.contains("instagram"));
    }

    @Test
    @DisplayName("Step 5: the topics the Listener can follow exist")
    void topicLinksLeadToATopicPage() {
        String pills = firstMatch(get("/about/"), "(?s)<div class=\"about-card-topics\".*?</div>");
        for (String href : allMatches(pills, "<a class=\"topic-pill\" href=\"([^\"]+)\"")) {
            when().get(href).then().statusCode(200);
        }
    }

    @Test
    @DisplayName("Step 5: the links to the hosts and the contact channels can be followed: internal ones open, external ones open in a new window")
    void hostAndContactLinksCanBeFollowed() {
        String html = get("/about/");
        String card = firstMatch(html, "(?s)<article class=\"about-card\">.*?</article>");
        List<String> links = new ArrayList<>(allMatches(card, "<a [^>]*href=\"[^\"]+\"[^>]*>"));
        for (String member : allMatches(html, "(?s)<div class=\"crew-socials\">.*?</div>")) {
            links.addAll(allMatches(member, "<a [^>]*href=\"[^\"]+\"[^>]*>"));
        }
        assertThat(links).isNotEmpty();
        for (String link : links) {
            String href = firstMatch(link, "href=\"([^\"]+)\"");
            if (href.startsWith("/")) {
                when().get(href).then().statusCode(200);
            } else if (!href.startsWith("mailto:")) {
                // The tests stay offline: an external site is not requested, only checked to be a real address.
                assertThat(href).as("external link").startsWith("https://");
                assertThat(link).as("%s opens in a new window", href)
                        .contains("target=\"_blank\"").contains("rel=\"noopener noreferrer\"");
            }
        }
    }

    private String platformUrl(String key) {
        for (JsonNode p : settings.get("platforms")) {
            if (p.get("key").asText().equals(key)) {
                return p.get("url").asText();
            }
        }
        throw new AssertionError("platform " + key);
    }

    private static void addIfFilled(List<String> links, JsonNode value) {
        if (value != null && !value.asText().isBlank()) {
            links.add(value.asText());
        }
    }
}
