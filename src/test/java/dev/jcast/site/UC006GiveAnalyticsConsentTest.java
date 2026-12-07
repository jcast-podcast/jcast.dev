package dev.jcast.site;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import io.quarkiverse.playwright.InjectPlaywright;
import io.quarkiverse.playwright.WithPlaywright;
import io.quarkiverse.roq.testing.RoqAndRoll;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtendWith;

import java.net.URL;
import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.List;

import static dev.jcast.site.SiteSupport.*;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * UC-006: what the generated site shows, and what the consent script does in a headless browser. Measuring is a
 * request to Google Tag Manager or Google Analytics; the browser tests record those requests and abort them, so
 * nothing leaves the machine.
 */
@QuarkusTest
@RoqAndRoll(port = 18206) // its own port, see RoqServerReady
@WithPlaywright
@ExtendWith(BrowserEvidence.KeptOnFailure.class)
@Tag("UC-006")
@DisplayName("UC-006 Give Analytics Consent")
class UC006GiveAnalyticsConsentTest {

    @TestHTTPResource
    URL site;

    @InjectPlaywright
    BrowserContext context;

    /** Screenshots and a trace of every visit, kept when the test fails. */
    private BrowserEvidence evidence;

    @BeforeEach
    void recordTheVisits(TestInfo test) {
        evidence = new BrowserEvidence(test);
    }

    /** A fresh device: its own storage, every request to the analytics provider recorded and aborted. */
    private record Device(BrowserEvidence.Visit visit, List<String> measured) implements AutoCloseable {
        BrowserContext context() {
            return visit.context();
        }

        @Override
        public void close() {
            visit.close();
        }
    }

    private Device device() {
        BrowserContext fresh = context.browser().newContext();
        List<String> measured = new CopyOnWriteArrayList<>();
        String local = "http://" + site.getHost() + ":" + site.getPort() + "/";
        fresh.route("**/*", route -> {
            String url = route.request().url();
            if (url.matches("^https?://[^/]*(googletagmanager|google-analytics)\\.com([/?].*)?$")) {
                measured.add(url);
                route.abort();
            } else if (url.startsWith("data:") || url.startsWith(local)) {
                route.resume();
            } else {
                route.abort();
            }
        });
        return new Device(evidence.open(fresh), measured);
    }

    private Page open(Device device, String path) {
        Page page = device.context().newPage();
        page.navigate(site + path.substring(1));
        page.waitForLoadState(LoadState.NETWORKIDLE);
        return page;
    }

    private static boolean asking(Page page) {
        return (Boolean) page.evaluate("document.getElementById('cookie-consent-banner').open");
    }

    private static String remembered(Page page) {
        return (String) page.evaluate("localStorage.getItem('cookieConsent')");
    }

    private static void settle(Page page) {
        page.waitForLoadState(LoadState.NETWORKIDLE);
        page.waitForTimeout(500);
    }

    private static void waitUntil(BooleanSupplier condition) {
        long end = System.currentTimeMillis() + 5000;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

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

    // ---------------------------------------------------------------- in the browser

    @Test
    @DisplayName("Pre-1, Step 1, Step 2, BR-001, Post-F-1: a fresh device is asked, and nothing is measured before it answers")
    void freshDeviceIsAskedAndNotMeasured() {
        try (Device device = device()) {
            for (String path : List.of("/", "/about/", "/topics/")) {
                Page page = open(device, path);
                settle(page);
                assertThat(asking(page)).as("question on %s", path).isTrue();
                assertThat(remembered(page)).as("answer on %s", path).isNull();
                page.close();
            }
            assertThat(device.measured()).as("measured without an answer").isEmpty();
        }
    }

    @Test
    @DisplayName("Step 3, Step 4, Step 5, BR-001, Post-S-1, Post-S-2: accepting is remembered and starts measuring, also on later pages")
    void acceptingIsRememberedAndMeasures() {
        try (Device device = device()) {
            Page page = open(device, "/");
            settle(page);
            assertThat(device.measured()).as("measured before accepting").isEmpty();
            page.locator("#accept-cookies").click();
            waitUntil(() -> !device.measured().isEmpty());
            assertThat(remembered(page)).as("remembered answer").isEqualTo("accepted");
            assertThat(asking(page)).as("question after accepting").isFalse();
            assertThat(device.measured()).as("measured after accepting").isNotEmpty();
            device.measured().clear();

            // Post-S-2: visits are measured from now on, without asking again.
            Page later = open(device, "/about/");
            waitUntil(() -> !device.measured().isEmpty());
            assertThat(asking(later)).as("question on the next page").isFalse();
            assertThat(device.measured()).as("measured on the next page").isNotEmpty();
        }
    }

    @Test
    @DisplayName("A1, Post-F-1: declining is remembered, nothing is measured and the question is not asked again")
    void decliningIsRememberedAndNotMeasured() {
        try (Device device = device()) {
            Page page = open(device, "/");
            page.locator("#decline-cookies").click();
            settle(page);
            assertThat(remembered(page)).as("remembered refusal").isEqualTo("declined");
            assertThat(asking(page)).as("question after declining").isFalse();
            Page later = open(device, "/about/");
            settle(later);
            assertThat(asking(later)).as("question on the next page").isFalse();
            assertThat(remembered(later)).isEqualTo("declined");
            assertThat(device.measured()).as("measured after declining").isEmpty();
        }
    }

    @Test
    @DisplayName("A2, Post-F-1: closing the question without answering measures nothing and asks again on the next page")
    void closingTheQuestionAsksAgain() {
        try (Device device = device()) {
            Page page = open(device, "/");
            assertThat(asking(page)).isTrue();
            page.keyboard().press("Escape");
            settle(page);
            assertThat(asking(page)).as("question after Escape").isFalse();
            assertThat(remembered(page)).as("answer after Escape").isNull();
            Page later = open(device, "/about/");
            settle(later);
            assertThat(asking(later)).as("question on the next page").isTrue();
            assertThat(device.measured()).as("measured after closing").isEmpty();
        }
    }

    @Test
    @DisplayName("BR-002: an earlier acceptance measures every page without asking, an earlier refusal never asks or measures")
    void rememberedAnswerIsHonouredOnEveryPage() {
        try (Device accepted = device()) {
            accepted.context().addInitScript("localStorage.setItem('cookieConsent', 'accepted')");
            for (String path : List.of("/", "/about/", "/topics/")) {
                accepted.measured().clear();
                Page page = open(accepted, path);
                waitUntil(() -> !accepted.measured().isEmpty());
                assertThat(asking(page)).as("question on %s", path).isFalse();
                assertThat(accepted.measured()).as("measured on %s", path).isNotEmpty();
                page.close();
            }
        }
        try (Device declined = device()) {
            declined.context().addInitScript("localStorage.setItem('cookieConsent', 'declined')");
            for (String path : List.of("/", "/about/")) {
                Page page = open(declined, path);
                settle(page);
                assertThat(asking(page)).as("question on %s", path).isFalse();
                page.close();
            }
            assertThat(declined.measured()).as("measured after an earlier refusal").isEmpty();
        }
    }
}
