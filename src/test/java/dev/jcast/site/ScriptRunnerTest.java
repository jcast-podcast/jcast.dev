package dev.jcast.site;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The scripts under test never write to the GitHub Actions step the tests run in. */
@DisplayName("Scripts under test are kept away from the GitHub Actions step")
class ScriptRunnerTest {

    @Test
    @DisplayName("the step's summary page, outputs and annotations are not passed on to a script under test")
    void stepFilesAreNotInherited() {
        Map<String, String> environment = new HashMap<>(Map.of("GITHUB_ACTIONS", "true",
                "GITHUB_STEP_SUMMARY", "/runner/summary", "GITHUB_OUTPUT", "/runner/output", "GITHUB_ENV", "/runner/env",
                "GITHUB_PATH", "/runner/path", "GITHUB_STATE", "/runner/state", "GITHUB_SHA", "abc", "HOME", "/home"));
        ScriptRunner.isolate(environment);
        assertThat(environment).doesNotContainKeys("GITHUB_ACTIONS", "GITHUB_STEP_SUMMARY", "GITHUB_OUTPUT",
                "GITHUB_ENV", "GITHUB_PATH", "GITHUB_STATE").containsKeys("GITHUB_SHA", "HOME");
    }

    @Test
    @DisplayName("a test that checks the summary sets its own file, and the script gets that one")
    void ownSummaryIsPassedOn(@TempDir Path folder) throws Exception {
        ScriptRunner.Result result = ScriptRunner.run(folder, Map.of("GITHUB_STEP_SUMMARY", "/tmp/own-summary.md"),
                List.of("sh", "-c", "printf '%s' \"${GITHUB_STEP_SUMMARY:-unset}\""));
        assertThat(result.out()).isEqualTo("/tmp/own-summary.md");
    }
}
