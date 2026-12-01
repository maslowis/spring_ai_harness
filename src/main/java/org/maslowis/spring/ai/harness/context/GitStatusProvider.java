package org.maslowis.spring.ai.harness.context;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.agent.AgentProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;


@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class GitStatusProvider {

    /**
     * A long status would push the task itself out of the window — hence the limit.
     */
    static final int MAX_STATUS_CHARS = 2000;

    private static final int TIMEOUT_SECONDS = 5;

    private final AgentProperties properties;

    /**
     * @return a prompt block or {@code null} if this is not a repository
     * or git is unavailable — then stay silent
     */
    public @Nullable String describe() {
        if (!Files.isDirectory(properties.getWorkspaceRoot().resolve(".git"))) {
            return null;
        }

        String branch = git("rev-parse", "--abbrev-ref", "HEAD");
        if (branch == null) {
            return null;
        }

        String status = git("--no-optional-locks", "status", "--short");
        String log = git("log", "--oneline", "-n", "5");

        StringBuilder out = new StringBuilder();
        out.append("This is the repository state at the start of the conversation. It does not update during it.\n");
        out.append("Current branch: ").append(branch).append('\n');
        out.append("\nModified files:\n").append(truncate(status));
        if (log != null && !log.isBlank()) {
            out.append("\n\nRecent commits:\n").append(log);
        }
        return out.toString();
    }

    private static String truncate(@Nullable String status) {
        if (status == null || status.isBlank()) {
            return "(no changes)";
        }
        if (status.length() <= MAX_STATUS_CHARS) {
            return status;
        }
        return status.substring(0, MAX_STATUS_CHARS)
               + "\n...(lines is cut off) Full info to 'git status'";
    }

    /**
     * A launch error is not a reason to fail: without git context the agent simply works as before.
     */
    private @Nullable String git(String... args) {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        try {
            Process process = new ProcessBuilder(command)
                    .directory(properties.getWorkspaceRoot().toFile())
                    .redirectErrorStream(true)
                    .start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return null;
            }
            return process.exitValue() == 0 ? output.strip() : null;
        } catch (IOException gitNotAvailable) {
            return null;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}