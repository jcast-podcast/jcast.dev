package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static dev.jcast.site.SiteSupport.step;
import static dev.jcast.site.SiteSupport.stepIndex;
import static dev.jcast.site.SiteSupport.workflow;
import static org.assertj.core.api.Assertions.assertThat;

/** The release as wired in .github/workflows/auto-release-episode.yml, read as YAML. */
@Tag("UC-008")
@DisplayName("UC-008 Release Scheduled Episode: the release workflow")
class UC008ReleaseWorkflowTest {

    private static final String RELEASE = "Find, check and release episode branch";

    private final JsonNode release = workflow("auto-release-episode.yml");

    @Test
    @DisplayName("Step 1, BR-001: the schedule runs on days 1 to 7 at 06:00 and 07:00 UTC, which is 08:00 Brussels time in summer and winter")
    void scheduledForTheFirstWeek() {
        assertThat(release.at("/on/schedule")).hasSize(1);
        assertThat(release.at("/on/schedule/0/cron").asText()).isEqualTo("0 6-7 1-7 * *");
    }

    @Test
    @DisplayName("BR-001: the date and time guard is the script's, which the workflow runs without skipping it")
    void guardIsInTheScript() {
        JsonNode run = step(release, RELEASE);
        assertThat(run.path("run").asText()).isEqualTo("bash scripts/release/release-episode.sh");
        assertThat(run.has("if")).as("no condition that could skip the script").isFalse();
        assertThat(run.has("continue-on-error")).isFalse();
    }

    @Test
    @DisplayName("A3: a Crew Member can start the release by hand")
    void manualStart() {
        assertThat(release.at("/on").has("workflow_dispatch")).isTrue();
    }

    @Test
    @DisplayName("BR-003: releases queue in one group and a running release is never cancelled")
    void oneReleaseAtATime() {
        assertThat(release.at("/concurrency/group").asText()).isNotBlank();
        assertThat(release.at("/concurrency/cancel-in-progress").isBoolean()).isTrue();
        assertThat(release.at("/concurrency/cancel-in-progress").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("Step 6: after a release the deploy is started on trunk with the trunk it was released onto as before_sha")
    void deployIsStartedWithBeforeSha() {
        JsonNode deploy = step(release, "Trigger deploy");
        assertThat(stepIndex(release, "Trigger deploy")).isGreaterThan(stepIndex(release, RELEASE));
        assertThat(step(release, RELEASE).path("id").asText()).isEqualTo("merge");
        assertThat(deploy.path("if").asText()).isEqualTo("steps.merge.outputs.released == 'true'");
        assertThat(deploy.path("run").asText()).contains("gh workflow run deploy.yml --ref trunk")
                .contains("before_sha=\"${{ steps.merge.outputs.before_sha }}\"");
    }
}
