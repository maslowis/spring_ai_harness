package org.maslowis.spring.ai.harness.tool.impl;

import lombok.RequiredArgsConstructor;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.tool.LLMToolBase;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.maslowis.spring.ai.harness.tool.LLMToolResult;
import org.maslowis.spring.ai.harness.tool.guard.PathInspector;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceViolationException;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.maslowis.spring.ai.harness.agent.ContentUtils.isBlank;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class WriteTool extends LLMToolBase<WriteTool.Input> {

    private final WorkspaceGuard workspaceGuard;
    private final LLMToolContext context;

    @Override
    public String name() {
        return "Write";
    }

    @Override
    public String description() {
        return """
               Writes a file to the local filesystem, overwriting it if it exists.
               Usage:
               - Use this tool to create a new file or to rewrite one completely
               - If the file exists, you MUST use read_file on it first. This tool fails
                 if you did not
               """;
    }

    @Override
    public Class<Input> inputType() {
        return Input.class;
    }

    @Override
    public boolean isReadOnly() {
        return false;
    }

    @Override
    public PermissionDecision checkPermissions(Input input, LLMToolContext context) {
        return PathInspector.checkWrite(workspaceGuard, getPath(input), context.permissions());
    }

    @Override
    public LLMToolResult call(Input input) {
        if (input == null || isBlank(input.path)) {
            return LLMToolResult.error("File path is empty");
        }

        if (input.content == null) {
            return LLMToolResult.error("File content is null");
        }

        Path file;
        try {
            file = workspaceGuard.resolve(input.path());
        } catch (WorkspaceViolationException e) {
            return LLMToolResult.error("Path parse error: %s".formatted(e.getMessage()));
        }

        if (Files.isDirectory(file)) {
            return LLMToolResult.error(input.path + " — it is folder, it is not file.");
        }

        var notEditable = context.fileStateCache().whyFileNotEditable(file);

        if (notEditable != null) {
            return LLMToolResult.error(notEditable);
        }

        try {
            Path directory = file.getParent();
            if (directory != null) {
                Files.createDirectories(directory);
            }
            Files.writeString(file, input.content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return LLMToolResult.error("Fail write file %s: %s".formatted(input.path, e.getMessage()));
        }
        context.fileStateCache().save(file);

        return LLMToolResult.success("File %s saved, lines count: %s".formatted(input.path, input.content.lines().count()));
    }

    public record Input(@ToolParam(description = "Path to the file, relative to the project root")
                        String path,
                        @ToolParam(description = "Full new content of the file")
                        String content) implements Pathable {
    }
}
