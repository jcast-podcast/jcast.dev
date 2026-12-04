package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.jcast.site.SiteSupport.*;
import static org.assertj.core.api.Assertions.assertThat;

/** UC-005 on the fixture site (src/test/fixture-site): the edge cases the released content has no example of. */
@QuarkusTest
@TestProfile(FixtureSiteProfile.class)
@RoqAndRoll(port = 18215) // its own port, see RoqServerReady
@Tag("UC-005")
@DisplayName("UC-005 Meet The Crew (fixture site)")
class UC005FixtureTest {

    @Test
    @DisplayName("A1: a host without about text is introduced by the bio, or else by the description")
    void hostWithoutAboutText() {
        JsonNode withBio = person(FIXTURE, "host_bio");
        JsonNode withDescription = person(FIXTURE, "host_desc");
        assertThat(withBio.has("about_blurb")).isFalse();
        assertThat(withDescription.has("about_blurb")).isFalse();
        assertThat(withBio.has("bio")).as("first host has a bio and a description").isTrue();
        assertThat(withBio.has("description")).isTrue();
        assertThat(withDescription.has("bio")).as("second host has a description only").isFalse();

        List<String> intros = allMatches(get("/about/"), "(?s)<div class=\"crew-info\">.*?<p>(.*?)</p>").stream()
                .map(SiteSupport::text).toList();
        assertThat(intros).containsExactly(withBio.get("bio").asText(), withDescription.get("description").asText());
    }

    @Test
    @DisplayName("BR-002: a link that is empty or blank is not filled in, so it is not shown")
    void blankLinksAreNotShown() {
        JsonNode filled = person(FIXTURE, "host_bio");
        JsonNode blank = person(FIXTURE, "host_desc");
        assertThat(blank.get("url").asText()).isEmpty();
        assertThat(blank.path("socials").get("linkedin").asText()).isEmpty();
        assertThat(blank.path("socials").get("instagram").asText()).isBlank();

        List<String> members = allMatches(get("/about/"), "(?s)<article class=\"crew-member\">.*?</article>");
        assertThat(members).hasSize(2);
        assertThat(allMatches(members.get(0), "<a href=\"([^\"]+)\"[^>]*aria-label"))
                .containsExactly(filled.get("url").asText(), filled.path("socials").get("linkedin").asText());
        assertThat(allMatches(members.get(1), "<a href=\"([^\"]*)\"[^>]*aria-label")).isEmpty();
    }
}
