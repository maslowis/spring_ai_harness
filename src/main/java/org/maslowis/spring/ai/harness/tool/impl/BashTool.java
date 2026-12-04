package org.maslowis.spring.ai.harness.tool.impl;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.tool.LLMToolBase;
import org.maslowis.spring.ai.harness.tool.LLMToolResult;
import org.maslowis.spring.ai.harness.tool.SubAgentTool;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.maslowis.spring.ai.harness.tool.guard.CommandInspector;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class BashTool extends LLMToolBase<BashTool.Input> implements SubAgentTool<BashTool.Input> {
    static final int MAX_OUTPUT_CHARS = 8_000;
    static final int DEFAULT_TIMEOUT_SECONDS = 120;

    private final WorkspaceGuard workspaceGuard;

    @Override
    public String name() {
        return "Bash";
    }

    @Override
    public String description() {
        return """
               Executes a shell command in the project directory and returns its exit code and output.
               - Use this to build and run tests. On Windows commands run in cmd.exe, otherwise /bin/sh.
               - Prefer Read, Grep, Glob and Edit for inspecting or editing files.
               - Only the last %d output characters are retained.
               - A command may require the user's confirmation or be refused."""
                .formatted(MAX_OUTPUT_CHARS);
    }

    @Override
    public Class<Input> inputType() {
        return Input.class;
    }

    @Override
    public LLMToolResult call(Input input) {
        if (input.command() == null || input.command().isBlank()) {
            return LLMToolResult.error("Command is empty");
        }
        int timeout = input.timeoutSeconds() == null ? DEFAULT_TIMEOUT_SECONDS : input.timeoutSeconds();
        if (timeout < 1 || timeout > 600) {
            return LLMToolResult.error("Timeout should be 1 - 600 sec");
        }
        Path script = null;
        Process process = null;
        try {
            script = writeScript(input.command());
            process = startProcess(script);
            CompletableFuture<String> output = readOutputInBackground(process);
            if (!process.waitFor(timeout, TimeUnit.SECONDS)) {
                return LLMToolResult.error("command did not fit into %d seconds and was interrupted".formatted(timeout));
            }
            return report(process.exitValue(), output.get(5, TimeUnit.SECONDS));
        } catch (IOException failure) {
            return LLMToolResult.error("failed to run command: " + failure.getMessage());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return LLMToolResult.error("Command interrupted");
        } catch (ExecutionException | TimeoutException failure) {
            return LLMToolResult.error("failed to read output: " + failure.getMessage());
        } finally {
            cleanUp(process, script);
        }
    }

    private static Path writeScript(String command) throws IOException {
        Path script = Files.createTempFile("harness-", isWindows() ? ".cmd" : ".sh");
        // chcp 65001 switches Windows console to UTF-8, otherwise Russian output will arrive unreadable to the model.
        String body = isWindows()
                      ? "@echo off\r\nchcp 65001 > nul\r\n" + command + "\r\n"
                      : "#!/bin/sh\n" + command + "\n";
        Files.writeString(script, body, StandardCharsets.UTF_8);
        return script;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    }

    private Process startProcess(Path script) throws IOException {
        List<String> shell = isWindows() ? List.of("cmd.exe", "/d", "/c", script.toString()) : List.of("/bin/sh", script.toString());
        ProcessBuilder builder = new ProcessBuilder(shell).directory(workspaceGuard.root().toFile()).redirectErrorStream(true);
        provideJdk(builder.environment());
        Process process = builder.start();
        // Close input: a command that decides to ask something will get EOF and finish.
        process.getOutputStream().close();
        return process;
    }

    private static void provideJdk(Map<String, String> environment) {
        String javaHome = System.getProperty("java.home");
        if (javaHome == null || javaHome.isBlank()) return;
        environment.putIfAbsent("JAVA_HOME", javaHome);
        // On Windows the variable may be named Path, not PATH.
        String pathKey = environment.keySet().stream().filter(key -> key.equalsIgnoreCase("PATH")).findFirst().orElse("PATH");
        String javaBin = Path.of(javaHome, "bin").toString();
        String path = environment.getOrDefault(pathKey, "");
        if (!path.contains(javaBin)) environment.put(pathKey, javaBin + File.pathSeparator + path);
    }

    private static CompletableFuture<String> readOutputInBackground(Process process) {
        return CompletableFuture.supplyAsync(() -> readTail(process.getInputStream()));
    }

    /**
     * We keep the last MAX_OUTPUT_CHARS characters: build errors and test results are printed at the end.
     */
    private static String readTail(InputStream stream) {
        StringBuilder tail = new StringBuilder();
        boolean truncated = false;
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            char[] buffer = new char[2048];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                tail.append(buffer, 0, read);
                if (tail.length() > MAX_OUTPUT_CHARS) {
                    tail.delete(0, tail.length() - MAX_OUTPUT_CHARS);
                    truncated = true;
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        return (truncated ? "… (Output truncated at the start)\n" : "") + tail;
    }


    private static LLMToolResult report(int exitCode, String output) {
        return LLMToolResult.success("Exit code: %d%n%s".formatted(exitCode, output.isBlank() ? "(output is empty)" : output));
    }

    /**
     * Что бы ни случилось: процесс убит вместе с потомками, временный файл удалён.
     */
    private static void cleanUp(@Nullable Process process, @Nullable Path script) {
        if (process != null && process.isAlive()) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
        }
        try {
            if (script != null) {
                Files.deleteIfExists(script);
            }
        } catch (IOException ignored) {
            // A cleanup error does not replace the command result.
        }
    }


    @Override
    public boolean isReadOnly() {
        return false;
    }

    @Override
    public PermissionDecision checkPermissions(Input input, LLMToolContext context) {
        return CommandInspector.check(input.command, context.permissions());
    }

    public record Input(@ToolParam(description = "Shell command to execute")
                        String command,

                        @Nullable @ToolParam(required = false, description = "What this command does")
                        String description,

                        @Nullable
                        @ToolParam(
                                required = false,
                                description = "Timeout in seconds, default 120, maximum 600")
                        Integer timeoutSeconds) {
    }
}
