package dev.jcast.site;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.jcast.site.ScriptRunner.write;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The release of the prepared episode (scripts/release/release-episode.sh), run with bash on throwaway git
 * repositories: a bare "origin" with trunk and one prepared episode branch, and a clone of it as the workflow's
 * checkout. The moment "now", the manual run and the front matter check are injected through the environment.
 */
@Tag("UC-008")
@DisplayName("UC-008 Release Scheduled Episode: the release script")
class UC008ReleaseScheduledEpisodeTest {

    /** A first Monday in winter (Brussels is UTC+1): 08:00 is 07:00 UTC. */
    private static final String WINTER_0800 = "2026-12-07T07:00:00Z";
    /** A first Monday in summer (Brussels is UTC+2): 08:00 is 06:00 UTC. */
    private static final String SUMMER_0800 = "2026-06-01T06:00:00Z";

    @TempDir
    Path base;

    private Path origin;
    private Path dev;
    private Path runner;
    private Path output;

    @BeforeAll
    static void needsTools() {
        // JUnit assumption: AssertJ cannot skip a test; the script needs bash and git.
        Assumptions.assumeTrue(ScriptRunner.available("bash", "--version") && ScriptRunner.available("git", "--version"),
                "bash and git are needed");
    }

    @BeforeEach
    void originWithTrunk() throws Exception {
        origin = base.resolve("origin.git");
        dev = base.resolve("dev");
        output = base.resolve("github-output.txt");
        git(base, "init", "-q", "--bare", "-b", "trunk", origin.toString());
        git(base, "clone", "-q", origin.toString(), dev.toString());
        configure(dev);
        write(dev.resolve("content/readme.txt"), "trunk\n");
        git(dev, "add", ".");
        git(dev, "commit", "-q", "-m", "first");
        git(dev, "push", "-q", "origin", "HEAD:trunk");
    }

    // ------------------------------------------------------------------------------------------- fixtures

    private static Map<String, String> isolated() {
        // Neither the global nor the system git configuration of whoever runs the tests (signing, hooks) is read.
        return new HashMap<>(Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1"));
    }

    private ScriptRunner.Result git(Path in, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        ScriptRunner.Result result = ScriptRunner.run(in, isolated(), command);
        assertThat(result.exitCode()).as("git %s: %s", String.join(" ", args), result.err()).isZero();
        return result;
    }

    private void configure(Path repository) throws Exception {
        git(repository, "config", "user.name", "Test");
        git(repository, "config", "user.email", "test@example.org");
        git(repository, "config", "commit.gpgsign", "false");
        git(repository, "config", "tag.gpgsign", "false");
    }

    /** Commits one file on the branch the dev clone is on, and pushes it as the given remote branch. */
    private void commitAndPush(String file, String content, String remoteBranch) throws Exception {
        write(dev.resolve(file), content);
        git(dev, "add", ".");
        git(dev, "commit", "-q", "-m", "change " + file);
        git(dev, "push", "-q", "origin", "HEAD:refs/heads/" + remoteBranch);
    }

    /** A prepared episode branch from the current trunk, with one commit of its own. */
    private void episodeBranch(String branch) throws Exception {
        git(dev, "checkout", "-q", "-B", branch, "origin/trunk");
        commitAndPush("content/" + branch.replace('/', '-') + ".txt", "episode\n", branch);
    }

    /** Trunk moves on after the episode was prepared, so that the release has something to replay onto. */
    private void trunkMovesOn(String file, String content) throws Exception {
        git(dev, "checkout", "-q", "-B", "work", "origin/trunk");
        commitAndPush(file, content, "trunk");
        git(dev, "fetch", "-q", "origin");
    }

    private ScriptRunner.Result release(String now, String event, String frontMatterCheck) throws Exception {
        runner = base.resolve("runner-" + System.nanoTime());
        git(base, "clone", "-q", origin.toString(), runner.toString());
        configure(runner);
        Files.deleteIfExists(output);
        Map<String, String> env = isolated();
        env.put("RELEASE_NOW", now);
        env.put("GITHUB_EVENT_NAME", event);
        env.put("FRONTMATTER_CHECK", frontMatterCheck);
        env.put("GITHUB_OUTPUT", output.toString());
        return ScriptRunner.run(runner, env, List.of("bash",
                ScriptRunner.SCRIPTS.resolve("release/release-episode.sh").toString()));
    }

    private ScriptRunner.Result scheduled(String now) throws Exception {
        return release(now, "schedule", "true");
    }

    private ScriptRunner.Result manual(String now, String frontMatterCheck) throws Exception {
        return release(now, "workflow_dispatch", frontMatterCheck);
    }

    private String remote(String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git", "--git-dir", origin.toString()));
        command.addAll(List.of(args));
        ScriptRunner.Result result = ScriptRunner.run(base, isolated(), command);
        assertThat(result.exitCode()).as(result.err()).isZero();
        return result.out().strip();
    }

    private String trunk() throws Exception {
        return remote("rev-parse", "trunk");
    }

    private String refs() throws Exception {
        return remote("for-each-ref", "--format=%(refname) %(objectname)");
    }

    private String githubOutput() throws IOException {
        return Files.exists(output) ? Files.readString(output) : "";
    }

    // ------------------------------------------------------------------------------------------- step 2 to 5

    @Test
    @DisplayName("Pre-1, Steps 2-5, Post-S-1: the prepared episode is replayed on trunk, the tag is set and the branch is gone")
    void releasesThePreparedEpisode() throws Exception {
        episodeBranch("feat/s01e02");
        trunkMovesOn("content/other.txt", "later\n");
        assertThat(refs()).as("Pre-1: the episode is prepared apart from trunk").contains("refs/heads/feat/s01e02");

        ScriptRunner.Result result = scheduled(WINTER_0800);

        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
        assertThat(remote("ls-tree", "-r", "--name-only", "trunk")).contains("content/feat-s01e02.txt")
                .contains("content/other.txt");
        assertThat(remote("tag", "-l", "released/*")).isEqualTo("released/feat/s01e02");
        assertThat(remote("cat-file", "-t", "released/feat/s01e02")).as("an annotated tag").isEqualTo("tag");
        assertThat(refs()).doesNotContain("refs/heads/feat/s01e02");
        assertThat(githubOutput()).contains("released=true");
    }

    @Test
    @DisplayName("BR-004: trunk moves forward to the released episode and gets no merge commit")
    void trunkFastForwardsWithoutMerge() throws Exception {
        episodeBranch("feat/s01e02");
        trunkMovesOn("content/other.txt", "later\n");
        String trunkBefore = trunk();

        assertThat(scheduled(WINTER_0800).exitCode()).isZero();

        assertThat(remote("merge-base", "--is-ancestor", trunkBefore, "trunk")).isEmpty();
        assertThat(remote("rev-list", "--merges", "--count", "trunk")).isEqualTo("0");
        assertThat(remote("rev-list", "--count", trunkBefore + "..trunk")).isEqualTo("1");
    }

    @Test
    @DisplayName("BR-002: a branch feature/sXXeXX is found as well as feat/sXXeXX")
    void featureBranchIsFound() throws Exception {
        episodeBranch("feature/s03e04");
        assertThat(scheduled(WINTER_0800).exitCode()).isZero();
        assertThat(remote("tag", "-l", "released/*")).isEqualTo("released/feature/s03e04");
    }

    @Test
    @DisplayName("BR-002, A1: a branch that is not named by its season and episode code is not a prepared episode")
    void otherBranchNamesAreNotEpisodes() throws Exception {
        episodeBranch("feat/s3e4");
        episodeBranch("feat/s01e02-extra");
        episodeBranch("feat/quarkus-roq");
        episodeBranch("fix/s01e02");
        String before = refs();

        ScriptRunner.Result result = scheduled(WINTER_0800);

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("No episode branch found");
        assertThat(refs()).as("Post-F-1").isEqualTo(before);
    }

    @Test
    @DisplayName("Step 6: the release leaves before_sha, the trunk the live site was built from, for the deploy")
    void deployGetsTheTrunkBeforeTheRelease() throws Exception {
        episodeBranch("feat/s01e02");
        String trunkBefore = trunk();
        scheduled(WINTER_0800);
        assertThat(githubOutput()).contains("before_sha=" + trunkBefore);
        assertThat(trunk()).isNotEqualTo(trunkBefore);
    }

    // ------------------------------------------------------------------------------------------- BR-001

    private void assertSkippedWithoutRelease(ScriptRunner.Result result, String refsBefore) throws Exception {
        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
        assertThat(result.out()).contains("skipping");
        assertThat(githubOutput()).doesNotContain("released=true");
        assertThat(refs()).as("Post-F-1").isEqualTo(refsBefore);
    }

    @Test
    @DisplayName("BR-001: the first Monday of the month from 08:00 Brussels time in winter releases")
    void firstMondayInWinter() throws Exception {
        episodeBranch("feat/s01e02");
        ScriptRunner.Result result = scheduled(WINTER_0800);
        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
        assertThat(result.out()).contains("running job");
        assertThat(remote("tag", "-l", "released/*")).isNotEmpty();
    }

    @Test
    @DisplayName("BR-001: the first Monday of the month from 08:00 Brussels time in summer releases")
    void firstMondayInSummer() throws Exception {
        episodeBranch("feat/s01e02");
        ScriptRunner.Result result = scheduled(SUMMER_0800);
        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
        assertThat(result.out()).contains("running job");
        assertThat(remote("tag", "-l", "released/*")).isNotEmpty();
    }

    @Test
    @DisplayName("BR-001: at 07:59 Brussels time in winter nothing is released")
    void oneMinuteBeforeEightInWinter() throws Exception {
        episodeBranch("feat/s01e02");
        String before = refs();
        assertSkippedWithoutRelease(scheduled("2026-12-07T06:59:00Z"), before);
    }

    @Test
    @DisplayName("BR-001: at 07:59 Brussels time in summer nothing is released")
    void oneMinuteBeforeEightInSummer() throws Exception {
        episodeBranch("feat/s01e02");
        String before = refs();
        assertSkippedWithoutRelease(scheduled("2026-06-01T05:59:00Z"), before);
    }

    @Test
    @DisplayName("BR-001: the second Monday of the month releases nothing")
    void secondMonday() throws Exception {
        episodeBranch("feat/s01e02");
        String before = refs();
        assertSkippedWithoutRelease(scheduled("2026-12-14T07:00:00Z"), before);
    }

    @Test
    @DisplayName("BR-001: a day in the first week that is not a Monday releases nothing")
    void firstTuesday() throws Exception {
        episodeBranch("feat/s01e02");
        String before = refs();
        assertSkippedWithoutRelease(scheduled("2026-12-08T07:00:00Z"), before);
    }

    @Test
    @DisplayName("A3: a manual release skips the date check")
    void manualReleaseSkipsTheDateCheck() throws Exception {
        episodeBranch("feat/s01e02");
        ScriptRunner.Result result = manual("2026-12-09T03:00:00Z", "true");
        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
        assertThat(result.out()).contains("Manual run");
        assertThat(remote("tag", "-l", "released/*")).isEqualTo("released/feat/s01e02");
        assertThat(refs()).doesNotContain("refs/heads/feat/s01e02");
    }

    // ------------------------------------------------------------------------------------------- A1, A2

    @Test
    @DisplayName("A1: without a prepared episode and without a release in the last twelve hours the missing episode is reported")
    void noEpisodeAndNoRecentRelease() throws Exception {
        String before = refs();
        ScriptRunner.Result result = scheduled(WINTER_0800);
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("No episode branch found");
        assertThat(githubOutput()).doesNotContain("released=true");
        assertThat(refs()).as("Post-F-1").isEqualTo(before);
    }

    private void releasedAt(String isoTime) throws Exception {
        Map<String, String> env = isolated();
        env.put("GIT_COMMITTER_DATE", isoTime);
        env.put("GIT_AUTHOR_DATE", isoTime);
        ScriptRunner.Result tag = ScriptRunner.run(dev, env,
                List.of("git", "tag", "-a", "-m", "Released", "released/feat/s01e01", "origin/trunk"));
        assertThat(tag.exitCode()).as(tag.err()).isZero();
        git(dev, "push", "-q", "origin", "released/feat/s01e01");
    }

    @Test
    @DisplayName("A1: without a prepared episode the run ends without action when one was released in the last twelve hours")
    void noEpisodeButReleasedRecently() throws Exception {
        releasedAt("2026-12-07T07:00:00Z");
        String before = refs();
        ScriptRunner.Result result = scheduled("2026-12-07T18:59:00Z");
        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
        assertThat(result.out()).contains("Already released in the last 12 hours");
        assertThat(githubOutput()).doesNotContain("released=true");
        assertThat(refs()).isEqualTo(before);
    }

    @Test
    @DisplayName("A1: a release more than twelve hours ago does not count: the missing episode is reported")
    void releasedLongAgo() throws Exception {
        releasedAt("2026-12-07T07:00:00Z");
        ScriptRunner.Result result = scheduled("2026-12-07T19:01:00Z");
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("No episode branch found");
    }

    @Test
    @DisplayName("A2, Post-F-1: more than one prepared episode is reported and nothing is released")
    void twoPreparedEpisodes() throws Exception {
        episodeBranch("feat/s01e02");
        episodeBranch("feature/s01e03");
        String before = refs();
        ScriptRunner.Result result = scheduled(WINTER_0800);
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("Multiple episode branches").contains("feat/s01e02")
                .contains("feature/s01e03");
        assertThat(githubOutput()).doesNotContain("released=true");
        assertThat(refs()).isEqualTo(before);
    }

    // ------------------------------------------------------------------------------------------- A4, A5

    @Test
    @DisplayName("A4, Post-F-1: an episode that conflicts with trunk is reported; trunk and the branch stay as they were")
    void episodeDoesNotFit() throws Exception {
        write(dev.resolve("content/shared.txt"), "one\n");
        git(dev, "add", ".");
        git(dev, "commit", "-q", "-m", "shared");
        git(dev, "push", "-q", "origin", "HEAD:trunk");
        git(dev, "checkout", "-q", "-B", "feat/s01e02", "origin/trunk");
        commitAndPush("content/shared.txt", "episode\n", "feat/s01e02");
        git(dev, "checkout", "-q", "-B", "work", "origin/trunk");
        commitAndPush("content/shared.txt", "trunk\n", "trunk");
        String before = refs();

        ScriptRunner.Result result = scheduled(WINTER_0800);

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("does not rebase cleanly");
        assertThat(githubOutput()).doesNotContain("released=true");
        assertThat(refs()).isEqualTo(before);
    }

    @Test
    @DisplayName("A5, Post-F-1: an episode whose front matter check fails is reported; trunk and the branch stay as they were")
    void frontMatterInvalid() throws Exception {
        episodeBranch("feat/s01e02");
        String before = refs();

        ScriptRunner.Result result = release(WINTER_0800, "schedule", "false");

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("breaks the front matter check");
        assertThat(githubOutput()).doesNotContain("released=true");
        assertThat(refs()).isEqualTo(before);
    }

    @Test
    @DisplayName("Step 4: the front matter check runs on the episode replayed on trunk")
    void checkRunsOnTheRebasedEpisode() throws Exception {
        episodeBranch("feat/s01e02");
        trunkMovesOn("content/other.txt", "later\n");
        // Passes only when both the episode and what trunk gained since are in the tree.
        ScriptRunner.Result result = release(WINTER_0800, "schedule",
                "test -f content/feat-s01e02.txt -a -f content/other.txt");
        assertThat(result.exitCode()).as(result.out() + result.err()).isZero();
        assertThat(remote("tag", "-l", "released/*")).isNotEmpty();
    }

    @Test
    @DisplayName("Step 5, Post-F-1: trunk, the tag and the branch removal go together; when the remote refuses one, nothing changes")
    void releaseIsAllOrNothing() throws Exception {
        episodeBranch("feat/s01e02");
        // The remote refuses release tags, as it would refuse a push it is not allowed to take.
        Path hook = origin.resolve("hooks/pre-receive");
        write(hook, "#!/bin/sh\nwhile read old new ref; do\n  case \"$ref\" in refs/tags/released/*) exit 1 ;; esac\ndone\n");
        hook.toFile().setExecutable(true);
        String before = refs();

        ScriptRunner.Result result = release(WINTER_0800, "schedule", "true");

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.out()).contains("could not be pushed");
        assertThat(githubOutput()).doesNotContain("released=true");
        assertThat(refs()).as("trunk not moved, branch not removed, no tag").isEqualTo(before);
    }
}
