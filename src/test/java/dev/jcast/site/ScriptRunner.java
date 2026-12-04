package dev.jcast.site;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs a script of the repository as a process, in a fixture directory, and returns what it printed. */
final class ScriptRunner {

    /** Where the repository's scripts are, as an absolute path: the tests run from the repository root. */
    static final Path SCRIPTS = Path.of("scripts").toAbsolutePath();

    record Result(int exitCode, String out, String err) {
    }

    private ScriptRunner() {
    }

    /** Whether a program can be started with the PATH of this JVM. */
    static boolean available(String program, String versionFlag) {
        try {
            Process p = new ProcessBuilder(program, versionFlag).redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            return p.waitFor(60, TimeUnit.SECONDS);
        } catch (IOException | InterruptedException e) {
            return false;
        }
    }

    static Result run(Path workingDirectory, Map<String, String> env, List<String> command)
            throws IOException, InterruptedException {
        Path out = Files.createTempFile("script-out", ".txt");
        Path err = Files.createTempFile("script-err", ".txt");
        try {
            ProcessBuilder builder = new ProcessBuilder(command).directory(workingDirectory.toFile())
                    .redirectOutput(out.toFile()).redirectError(err.toFile());
            // The scripts print GitHub annotations when this is set; the tests read the plain form.
            builder.environment().remove("GITHUB_ACTIONS");
            builder.environment().putAll(env);
            Process process = builder.start();
            assertThat(process.waitFor(300, TimeUnit.SECONDS)).as("%s finished in time", command).isTrue();
            return new Result(process.exitValue(), Files.readString(out, StandardCharsets.UTF_8),
                    Files.readString(err, StandardCharsets.UTF_8));
        } finally {
            Files.deleteIfExists(out);
            Files.deleteIfExists(err);
        }
    }

    static Result jbang(Path workingDirectory, String script, String... args)
            throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("jbang", SCRIPTS.resolve(script).toString()));
        command.addAll(List.of(args));
        return run(workingDirectory, Map.of(), command);
    }

    static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
