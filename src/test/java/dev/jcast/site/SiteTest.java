package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import io.vertx.core.json.JsonObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Generates the whole site once (any template error fails the build) and checks what belongs to no use case: the
 * feeds, the page for an unknown address, the structured data and the social image.
 */
@QuarkusTest
@RoqAndRoll(port = 18200) // its own port, see RoqServerReady
class SiteTest {

    @Test
    void homePageHasItsTitle() {
        assertThat(get("/")).contains("<title>JCast - De Nederlandstalige developer podcast");
    }

    @Test
    void episodeStructuredDataIsValid() {
        JsonObject episode = podcastEpisode("/episodes/s01e01-professional-developer-what/");
        assertThat(episode.getString("name")).isNotBlank();
        assertThat(episode.getString("image")).as("legacy image address")
                .isEqualTo("https://jcast.dev/images/thumbnails/s01e01.webp");
        assertThat(roles(episode)).extracting(Role::name).containsOnly(JsonLd.HOST);
    }

    @Test
    void guestIsTaggedAsGuest() {
        JsonObject episode = podcastEpisode(
                "/episodes/s02e01-van-commodore-64-tot-java-champion-code-begrijpelijk-maken/");
        assertThat(roles(episode)).contains(
                new Role(JsonLd.GUEST, "Frank Delporte"),
                new Role(JsonLd.HOST, "Oumaima Zerouali"),
                new Role(JsonLd.HOST, "Viktor Van Steenweghen"),
                new Role(JsonLd.HOST, "Maarten Casteels"));
    }

    @Test
    @DisplayName("UC-007 BR-013: a person's sameAs is the canonical list of the profile, never the social links")
    void sameAsIsTheCanonicalListOfTheProfile() {
        JsonObject episode = podcastEpisode(
                "/episodes/s02e01-van-commodore-64-tot-java-champion-code-begrijpelijk-maken/");
        for (String id : List.of("maarten-casteels", "frank-delporte")) {
            JsonNode profile = person(id);
            List<String> expected = new ArrayList<>();
            profile.path("sameAs").forEach(link -> expected.add(link.asText()));
            assertThat(expected).as("%s has a canonical sameAs list", id).isNotEmpty();
            JsonObject actor = episode.getJsonArray("actor").stream().map(JsonObject.class::cast)
                    .map(role -> role.getJsonObject("actor"))
                    .filter(p -> profile.get("name").asText().equals(p.getString("name")))
                    .findFirst().orElseThrow(() -> new AssertionError("no actor " + id));
            assertThat(new ArrayList<>(actor.getJsonArray("sameAs").getList())).as("sameAs of %s", id)
                    .containsExactlyElementsOf(expected);
        }
    }

    @Test
    @DisplayName("UC-007 BR-013: a guest with social links but without a sameAs list has no sameAs")
    void socialLinksDoNotStandInForSameAs() {
        JsonNode profile = person("kevin-dubois");
        assertThat(profile.path("socials").size()).as("Kevin Dubois has social links").isPositive();
        assertThat(profile.has("sameAs")).as("Kevin Dubois has no sameAs list").isFalse();
        JsonObject episode = podcastEpisode("/episodes/s02-special-quarkus-ai-en-waarom-java-nog-lang-niet-klaar-is/");
        JsonObject kevin = episode.getJsonArray("actor").stream().map(JsonObject.class::cast)
                .map(role -> role.getJsonObject("actor"))
                .filter(p -> "Kevin Dubois".equals(p.getString("name")))
                .findFirst().orElseThrow(() -> new AssertionError("no actor Kevin Dubois"));
        assertThat(kevin.containsKey("sameAs")).as(kevin.encode()).isFalse();
    }

    @Test
    void episodeStructuredDataNamesItsRecordingAndLanguage() {
        JsonObject episode = podcastEpisode(
                "/episodes/s02-special-josh-long-over-ai-de-jvm-en-vijftien-jaar-spring-developer-advocacy/");
        assertThat(episode.getString("inLanguage")).isEqualTo("en");
        assertThat(episode.getString("duration")).isEqualTo("PT49M59S");
        assertThat(episode.getJsonObject("associatedMedia").getString("contentUrl")).endsWith(".mp3");
    }

    @Test
    void llmsTextListsTheEpisodes() {
        assertThat(get("/llms.txt")).startsWith("# JCast")
                .contains("/episodes/s01e01-professional-developer-what/)", "Frank Delporte", "taal: en")
                .doesNotContain("&#39;", "{=");
    }

    /** A person's role on an episode, as the structured data names it. */
    private record Role(String name, String person) {
    }

    private static List<Role> roles(JsonObject episode) {
        return episode.getJsonArray("actor").stream().map(JsonObject.class::cast)
                .map(r -> new Role(r.getString("roleName"), r.getJsonObject("actor").getString("name")))
                .toList();
    }

    /** The PodcastEpisode node of the page's JSON-LD graph. */
    private static JsonObject podcastEpisode(String path) {
        Matcher m = Pattern.compile("<script type=\"application/ld\\+json\">(.*?)</script>", Pattern.DOTALL)
                .matcher(get(path));
        assertThat(m.find()).as("JSON-LD on %s", path).isTrue();
        JsonObject ld = new JsonObject(m.group(1).replace("<\\/", "</"));
        return ld.getJsonArray("@graph").stream().map(JsonObject.class::cast)
                .filter(node -> "PodcastEpisode".equals(node.getString("@type")))
                .findFirst().orElseThrow(() -> new AssertionError("no PodcastEpisode on " + path));
    }

    @Test
    void socialImageUsesBundleFile() {
        assertThat(get("/episodes/s01e01-professional-developer-what/")).contains(
                "og:image\" content=\"https://jcast.dev/episodes/s01e01-professional-developer-what/social.png\"");
    }

    /** Only the widths the site offers, of images that exist: anything else is not a page of the site. */
    @Test
    void unknownImageVariantsAreNotFound() {
        String episode = "/episodes/s01e01-professional-developer-what/";
        when().get(episode + "thumbnail-500w.webp").then().statusCode(404);
        when().get(episode + "nothing-320w.webp").then().statusCode(404);
        when().get("/episodes/no-such-episode/thumbnail-320w.webp").then().statusCode(404);
    }

    @Test
    void feedsAndSitemapExist() {
        assertThat(get("/index.xml")).contains("<rss");
        assertThat(get("/episodes/index.xml")).contains("<item>");
        assertThat(get("/blog/index.xml")).contains("<item>");
        assertThat(get("/sitemap.xml")).contains("/episodes/s01e01-professional-developer-what/")
                .doesNotContain("index.xml");
    }

    @Test
    void notFoundPageExists() {
        assertThat(get("/404.html")).contains("Deze route bestaat niet");
    }
}
