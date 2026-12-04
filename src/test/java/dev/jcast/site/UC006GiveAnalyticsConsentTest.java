package dev.jcast.site;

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
 * UC-006 as far as the generated site shows it. What the consent script does in the browser (remembering the answer,
 * loading the analytics, asking again after closing) needs a browser test tool and is not tested here.
 */
@QuarkusTest
@RoqAndRoll
@Tag("UC-006")
@DisplayName("UC-006 Give Analytics Consent")
class UC006GiveAnalyticsConsentTest {

    /** Every page of the site: those of the sitemap, the home page and the page for an unknown address. */
    private static List<String> pages() {
        List<String> paths = new ArrayList<>(List.of("/", "/404.html"));
        for (String loc : allMatches(get("/sitemap.xml"), "<loc>([^<]+)</loc>")) {
            String path = loc.replaceFirst("^https?://[^/]+", "");
            if (!paths.contains(path)) {
                paths.add(path);
            }
        }
        return paths;
    }

    @Test
    @DisplayName("Step 1: any page can be opened (the pages tested here)")
    void pagesCanBeOpened() {
        assertThat(pages()).hasSizeGreaterThan(20).contains("/about/", "/blog/", "/episodes/", "/topics/");
        pages().forEach(page -> when().get(page).then().statusCode(200));
    }

    @Test
    @DisplayName("Step 2: every page asks whether the visit may be measured anonymously")
    void everyPageAsksForConsent() {
        for (String page : pages()) {
            String html = get(page);
            String dialog = firstMatch(html, "(?s)<dialog id=\"cookie-consent-banner\".*?</dialog>");
            assertThat(dialog).as("consent question on %s", page).isNotNull();
            assertThat(text(dialog)).as("question on %s", page).contains("analytics (anoniem)")
                    .contains("Wil je dat we je bezoek meten?");
        }
    }

    @Test
    @DisplayName("Step 3: the question offers accepting")
    void questionOffersAccepting() {
        for (String page : pages()) {
            assertThat(get(page)).as("accept button on %s", page).containsPattern(
                    "<button id=\"accept-cookies\">\\s*Ja, is goed\\s*</button>");
        }
    }

    @Test
    @DisplayName("A1: the question offers declining")
    void questionOffersDeclining() {
        for (String page : pages()) {
            assertThat(get(page)).as("decline button on %s", page).containsPattern(
                    "<button id=\"decline-cookies\">\\s*Nee, liever niet\\s*</button>");
        }
    }

    @Test
    @DisplayName("Steps 3-5, A2, BR-002: every page loads the consent script that handles the answer")
    void everyPageLoadsTheConsentScript() {
        for (String page : pages()) {
            assertThat(allMatches(get(page), "<script src=\"(/js/cookie-consent\\.js)\""))
                    .as("consent script on %s", page).containsExactly("/js/cookie-consent.js");
        }
        when().get("/js/cookie-consent.js").then().statusCode(200);
    }

    @Test
    @DisplayName("BR-001: no page loads the analytics itself; only the consent script may")
    void noPageLoadsTheAnalytics() {
        for (String page : pages()) {
            String html = get(page);
            assertThat(html.contains("ga-init.js")).as("ga-init.js on %s", page).isFalse();
            assertThat(html.contains("googletagmanager")).as("Google Tag Manager on %s", page).isFalse();
            assertThat(html.contains("google-analytics")).as("Google Analytics on %s", page).isFalse();
            assertThat(html.contains("gtag(")).as("inline gtag on %s", page).isFalse();
            assertThat(html.contains("dataLayer")).as("inline dataLayer on %s", page).isFalse();
        }
    }

    @Test
    @DisplayName("BR-001: the analytics address is only in the consent script")
    void analyticsAddressIsOnlyInTheConsentScript() {
        assertThat(get("/js/cookie-consent.js")).contains("googletagmanager.com/gtag/js");
        for (String script : allMatches(get("/"), "<script src=\"(/js/[^\"]+)\"")) {
            if (!script.equals("/js/cookie-consent.js")) {
                assertThat(get(script)).as("script %s", script).doesNotContain("googletagmanager");
            }
        }
    }

    // Not tested, needs a browser test tool: Step 4 and BR-002 (the answer is remembered on the device, the question is
    // not asked again), Step 5 (an accepted visit is measured, also on later pages), A1 steps 1-2 (refusal remembered,
    // nothing measured), A2 (closing the question without answering measures nothing and asks again on the next page).
}
