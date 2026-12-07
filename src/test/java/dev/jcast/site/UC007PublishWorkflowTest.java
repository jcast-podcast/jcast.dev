package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.jcast.site.SiteSupport.step;
import static dev.jcast.site.SiteSupport.stepIndex;
import static dev.jcast.site.SiteSupport.workflow;
import static org.assertj.core.api.Assertions.assertThat;

/** The publication as wired in .github/workflows/deploy.yml, read as YAML: what starts it, its order and its queue. */
@Tag("UC-007")
@DisplayName("UC-007 Publish Content: the deploy workflow")
class UC007PublishWorkflowTest {

    private static final String SYNC = "Sync to S3";

    private final JsonNode deploy = workflow("deploy.yml");

    @Test
    @DisplayName("Step 3: a push to trunk starts the publication, and so does a manual start (the release of UC-008)")
    void startedByPushToTrunkAndByHand() {
        assertThat(deploy.at("/on/push/branches")).extracting(JsonNode::asText).containsExactly("trunk");
        assertThat(deploy.at("/on").has("workflow_dispatch")).isTrue();
    }

    @Test
    @DisplayName("Step 8, Post-S-1: the build replaces the live site by a sync to the S3 bucket")
    void syncReplacesTheLiveSite() {
        String run = step(deploy, SYNC).path("run").asText();
        assertThat(run).contains("aws s3 sync target/roq/").contains("--delete");
    }

    @Test
    @DisplayName("Post-F-1: the front matter check, the build, the image check and the link check all come before the sync")
    void checksComeBeforeTheSync() {
        int sync = stepIndex(deploy, SYNC);
        List<String[]> checks = List.of(
                new String[] {"Check the front matter", "scripts/validate/Frontmatter.java"},
                new String[] {"Test and generate site with Roq", "quarkus:run"},
                new String[] {"Verify image output", "scripts/verify-image-output.sh"},
                new String[] {"Check the links in the built site", "scripts/validate/BuiltSite.java"});
        for (String[] check : checks) {
            JsonNode step = step(deploy, check[0]);
            assertThat(step.path("run").asText()).as(check[0]).contains(check[1]);
            assertThat(step.has("continue-on-error")).as(check[0] + " can fail the run").isFalse();
            assertThat(stepIndex(deploy, check[0])).as(check[0] + " before the sync").isLessThan(sync);
        }
    }

    @Test
    @DisplayName("A7, BR-010: publications queue in one group and a running one is never cancelled")
    void oneAtATimeAndNeverCancelled() {
        assertThat(deploy.at("/concurrency/group").asText()).isNotBlank();
        assertThat(deploy.at("/concurrency/cancel-in-progress").isBoolean()).isTrue();
        assertThat(deploy.at("/concurrency/cancel-in-progress").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("A9, BR-012: the link check of the deploy and of every pull request reads the live sitemap, fetched before it, so a lost live address stops the publication")
    void linkCheckKeepsTheLiveAddresses() {
        for (JsonNode flow : List.of(deploy, workflow("check.yml"))) {
            String fetch = step(flow, "Keep the live sitemap").path("run").asText();
            assertThat(fetch).contains("https://jcast.dev/sitemap.xml").contains("$RUNNER_TEMP/live-sitemap.xml");
            String check = step(flow, "Check the links in the built site").path("run").asText();
            assertThat(check)
                    .contains("scripts/validate/BuiltSite.java target/roq \"$RUNNER_TEMP/live-sitemap.xml\"");
            assertThat(stepIndex(flow, "Keep the live sitemap"))
                    .isLessThan(stepIndex(flow, "Check the links in the built site"));
            assertThat(step(flow, "Keep the live sitemap").has("continue-on-error")).isFalse();
        }
        assertThat(step(deploy, "Submit URLs to IndexNow").path("env").path("PREVIOUS_SITEMAP").asText())
                .isEqualTo("${{ runner.temp }}/live-sitemap.xml");
    }

    @Test
    @DisplayName("Step 9: every pull request previews what its deploy would tell the Search Engine, without sending it")
    void pullRequestPreviewsTheNotification() {
        JsonNode check = workflow("check.yml");
        JsonNode preview = step(check, "Preview the IndexNow submission");
        assertThat(preview.path("run").asText()).contains("scripts/submit-indexnow.sh");
        assertThat(preview.at("/env/DRY_RUN").asText()).isEqualTo("true");
        assertThat(preview.at("/env/PREVIOUS_SITEMAP").asText()).isEqualTo("${{ runner.temp }}/live-sitemap.xml");
        assertThat(stepIndex(check, "Keep the live sitemap")).isLessThan(stepIndex(check, "Preview the IndexNow submission"));
        assertThat(step(deploy, "Submit URLs to IndexNow").path("env").has("DRY_RUN")).as("the deploy sends").isFalse();
    }

    @Test
    @DisplayName("BR-009: the deploy and every pull request check out the full history, which the sitemap dates come from")
    void fullHistoryForTheSitemapDates() {
        for (String file : List.of("deploy.yml", "check.yml")) {
            assertThat(step(workflow(file), "Checkout repository").at("/with/fetch-depth").asInt(1)).as(file)
                    .isZero();
        }
    }
}
