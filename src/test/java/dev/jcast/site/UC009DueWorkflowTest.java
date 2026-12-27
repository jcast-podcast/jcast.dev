package dev.jcast.site;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static dev.jcast.site.SiteSupport.step;
import static dev.jcast.site.SiteSupport.stepIndex;
import static dev.jcast.site.SiteSupport.workflow;
import static org.assertj.core.api.Assertions.assertThat;

/** The check for due content as wired in .github/workflows/publish-due.yml, read as YAML. */
@Tag("UC-009")
@DisplayName("UC-009 Publish Due Content: the workflow")
class UC009DueWorkflowTest {

    private static final String DUE = "Find due posts that are not live";
    private static final String START = "Start the deploy";

    private final JsonNode publish = workflow("publish-due.yml");

    @Test
    @DisplayName("Step 1: the check runs every half hour, at minutes 7 and 37")
    void everyHalfHour() {
        assertThat(publish.at("/on/schedule")).hasSize(1);
        assertThat(publish.at("/on/schedule/0/cron").asText()).isEqualTo("7,37 * * * *");
    }

    @Test
    @DisplayName("Pre-1, Step 2: the check reads the main line, trunk, before it looks for due pages")
    void readsTheMainLine() {
        JsonNode checkout = step(publish, "Checkout repository");
        assertThat(checkout.path("uses").asText()).startsWith("actions/checkout@");
        assertThat(checkout.at("/with/ref").asText()).isEqualTo("trunk");
        assertThat(stepIndex(publish, "Checkout repository")).isLessThan(stepIndex(publish, DUE));
    }

    @Test
    @DisplayName("A3: a Crew Member can start the check by hand")
    void manualStart() {
        assertThat(publish.at("/on").has("workflow_dispatch")).isTrue();
    }

    @Test
    @DisplayName("Step 5, A1: the deploy starts only when the search printed something, and without it nothing starts")
    void deployOnlyWhenSomethingIsDue() {
        JsonNode due = step(publish, DUE);
        assertThat(due.path("id").asText()).isEqualTo("due");
        assertThat(due.path("run").asText()).contains("jbang scripts/publish/DuePages.java > \"$RUNNER_TEMP/due.txt\"")
                .contains("if [ -s \"$RUNNER_TEMP/due.txt\" ]; then")
                .contains("echo \"deploy=true\" >> \"$GITHUB_OUTPUT\"")
                .contains("echo \"deploy=false\" >> \"$GITHUB_OUTPUT\"");
        JsonNode start = step(publish, START);
        assertThat(start.path("if").asText()).isEqualTo("steps.due.outputs.deploy == 'true'");
        assertThat(start.path("run").asText()).contains("gh workflow run deploy.yml --ref trunk");
    }

    @Test
    @DisplayName("Post-F-1: the deploy step comes after the search, which can fail the run and so stops it")
    void failingSearchStopsTheDeploy() {
        assertThat(stepIndex(publish, START)).isGreaterThan(stepIndex(publish, DUE));
        assertThat(step(publish, DUE).has("continue-on-error")).isFalse();
        assertThat(step(publish, START).has("continue-on-error")).isFalse();
    }
}
