package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static dev.jcast.site.SiteSupport.job;
import static dev.jcast.site.SiteSupport.step;
import static dev.jcast.site.SiteSupport.stepIndex;
import static dev.jcast.site.SiteSupport.steps;
import static dev.jcast.site.SiteSupport.workflow;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The publication as wired in .github/workflows/, read as YAML: deploy.yml (what starts it, its jobs, their order and
 * its queue), build.yml (the build and its checks, shared with every pull request) and check.yml (the pull request).
 */
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the workflows")
class UC007PublishWorkflowTest {

    private static final String BUILD = "./.github/workflows/build.yml";
    private static final String SITE = "actions/download-artifact@";

    private final JsonNode deploy = workflow("deploy.yml");
    private final JsonNode check = workflow("check.yml");
    private final JsonNode build = job(workflow("build.yml"), "build");

    /** The step that takes the artifact "site" into target/, as the build handed it on. */
    private static int takesTheSite(JsonNode job) {
        List<JsonNode> steps = steps(job);
        for (int i = 0; i < steps.size(); i++) {
            JsonNode step = steps.get(i);
            if (step.path("uses").asText().startsWith(SITE) && step.at("/with/name").asText().equals("site")) {
                assertThat(step.at("/with/path").asText()).isEqualTo("target");
                return i;
            }
        }
        throw new AssertionError("the job does not take the built site");
    }

    @Test
    @DisplayName("Step 3: a push to trunk starts the publication, and so does a manual start (the due content of UC-009)")
    void startedByPushToTrunkAndByHand() {
        assertThat(deploy.at("/on/push/branches")).extracting(JsonNode::asText).containsExactly("trunk");
        assertThat(deploy.at("/on").has("workflow_dispatch")).isTrue();
    }

    @Test
    @DisplayName("Step 4 to 7: the deploy and every pull request build and check with the one shared definition")
    void oneBuildForDeployAndPullRequest() {
        assertThat(job(deploy, "build").path("uses").asText()).isEqualTo(BUILD);
        assertThat(job(check, "build").path("uses").asText()).isEqualTo(BUILD);
        assertThat(workflow("build.yml").at("/on").has("workflow_call")).isTrue();
    }

    @Test
    @DisplayName("Post-F-1: the front matter check, the build, the image check and the link check all come before the site is handed on")
    void checksComeBeforeTheSiteIsHandedOn() {
        int handedOn = stepIndex(build, "Hand on the built site");
        List<String[]> checks = List.of(
                new String[] {"Check the front matter", "scripts/validate/Frontmatter.java"},
                new String[] {"Test and generate site with Roq", "quarkus:run"},
                new String[] {"Verify image output", "scripts/verify-image-output.sh"},
                new String[] {"Check the links in the built site", "scripts/validate/BuiltSite.java"});
        for (String[] check : checks) {
            JsonNode step = step(build, check[0]);
            assertThat(step.path("run").asText()).as(check[0]).contains(check[1]);
            assertThat(step.has("continue-on-error")).as(check[0] + " can fail the run").isFalse();
            assertThat(step.has("if")).as(check[0] + " always runs").isFalse();
            assertThat(stepIndex(build, check[0])).as(check[0] + " before the site is handed on").isLessThan(handedOn);
        }
        JsonNode site = step(build, "Hand on the built site");
        assertThat(site.at("/with/name").asText()).isEqualTo("site");
        assertThat(site.at("/with/path").asText()).contains("target/roq/").contains("target/live-sitemap.xml");
        assertThat(site.at("/with/if-no-files-found").asText()).isEqualTo("error");
    }

    @Test
    @DisplayName("Step 8, Post-S-1: only after the build, the checked site replaces the live site by a sync to the S3 bucket")
    void syncReplacesTheLiveSite() {
        JsonNode publish = job(deploy, "deploy");
        assertThat(publish.path("needs").asText()).isEqualTo("build");
        String run = step(publish, "Sync to S3").path("run").asText();
        assertThat(run).contains("aws s3 sync target/roq/").contains("--delete");
        assertThat(takesTheSite(publish)).isLessThan(stepIndex(publish, "Sync to S3"));
        assertThat(publish.at("/environment/name").asText()).isEqualTo("production");
        assertThat(publish.at("/environment/url").asText()).isEqualTo("https://jcast.dev");
    }

    @Test
    @DisplayName("Step 8: the keys of the S3 bucket are given to the job that syncs, and to no other job")
    void awsKeysOnlyWhereTheSyncIs() {
        List<String> withKeys = new ArrayList<>();
        for (JsonNode flow : List.of(deploy, check, workflow("build.yml"))) {
            for (Map.Entry<String, JsonNode> job : flow.path("jobs").properties()) {
                if (job.getValue().toString().contains("secrets.AWS_")) {
                    withKeys.add(job.getKey());
                }
            }
        }
        assertThat(withKeys).containsExactly("deploy");
    }

    @Test
    @DisplayName("Step 9, A11: the Search Engine is told only once the live site serves the build, checked and not waited for")
    void searchEngineIsToldOnlyOnceTheBuildIsLive() {
        JsonNode verify = job(deploy, "verify");
        assertThat(verify.path("needs").asText()).isEqualTo("deploy");
        assertThat(takesTheSite(verify)).isLessThan(stepIndex(verify, "Compare jcast.dev with the build"));
        assertThat(step(verify, "Compare jcast.dev with the build").path("run").asText())
                .isEqualTo("bash scripts/verify-live.sh");
        JsonNode notify = job(deploy, "notify");
        assertThat(notify.path("needs").asText()).isEqualTo("verify");
        assertThat(deploy.toString()).as("no guessed wait").doesNotContain("sleep");
    }

    @Test
    @DisplayName("A7, BR-010: publications queue in one group and a running one is never cancelled")
    void oneAtATimeAndNeverCancelled() {
        assertThat(deploy.at("/concurrency/group").asText()).isNotBlank();
        assertThat(deploy.at("/concurrency/cancel-in-progress").isBoolean()).isTrue();
        assertThat(deploy.at("/concurrency/cancel-in-progress").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("A9, BR-012: the link check reads the live sitemap, fetched before it, so a lost live address stops the publication; IndexNow compares with that same sitemap")
    void linkCheckKeepsTheLiveAddresses() {
        String fetch = step(build, "Keep the live sitemap").path("run").asText();
        assertThat(fetch).contains("https://jcast.dev/sitemap.xml").contains("-o target/live-sitemap.xml");
        assertThat(step(build, "Check the links in the built site").path("run").asText())
                .contains("scripts/validate/BuiltSite.java target/roq target/live-sitemap.xml");
        assertThat(stepIndex(build, "Keep the live sitemap"))
                .isLessThan(stepIndex(build, "Check the links in the built site"));
        assertThat(step(build, "Keep the live sitemap").has("continue-on-error")).isFalse();
        JsonNode notify = job(deploy, "notify");
        assertThat(step(notify, "Submit URLs to IndexNow").at("/env/PREVIOUS_SITEMAP").asText())
                .isEqualTo("target/live-sitemap.xml");
        assertThat(takesTheSite(notify)).isLessThan(stepIndex(notify, "Submit URLs to IndexNow"));
    }

    @Test
    @DisplayName("Step 9: every pull request previews what its deploy would tell the Search Engine, without sending it")
    void pullRequestPreviewsTheNotification() {
        JsonNode preview = job(check, "preview");
        assertThat(preview.path("needs").asText()).isEqualTo("build");
        JsonNode run = step(preview, "Preview the IndexNow submission");
        assertThat(run.path("run").asText()).contains("scripts/submit-indexnow.sh");
        assertThat(run.at("/env/DRY_RUN").asText()).isEqualTo("true");
        assertThat(run.at("/env/PREVIOUS_SITEMAP").asText()).isEqualTo("target/live-sitemap.xml");
        assertThat(takesTheSite(preview)).isLessThan(stepIndex(preview, "Preview the IndexNow submission"));
        assertThat(step(job(deploy, "notify"), "Submit URLs to IndexNow").path("env").has("DRY_RUN"))
                .as("the deploy sends").isFalse();
    }

    @Test
    @DisplayName("BR-009: the build checks out the full history, which the sitemap dates come from, and so does IndexNow, whose fallback reads it")
    void fullHistoryForTheSitemapDates() {
        assertThat(step(build, "Checkout repository").at("/with/fetch-depth").asInt(1)).isZero();
        assertThat(step(job(deploy, "notify"), "Checkout repository").at("/with/fetch-depth").asInt(1)).isZero();
    }

    @Test
    @DisplayName("Post-F-1: a failed check keeps, for a few days, the test reports and the screenshots and traces of the failing browser tests")
    void failureKeepsItsEvidence() {
        JsonNode evidence = step(build, "Keep the evidence of the failure");
        assertThat(evidence.path("if").asText()).isEqualTo("failure()");
        assertThat(evidence.at("/with/path").asText()).contains("target/browser-evidence/")
                .contains("target/surefire-reports/");
        assertThat(evidence.at("/with/retention-days").asInt()).isBetween(1, 7);
        assertThat(stepIndex(build, "Keep the evidence of the failure"))
                .isGreaterThan(stepIndex(build, "Check the links in the built site"));
    }
}
