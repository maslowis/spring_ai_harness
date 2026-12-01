package org.maslowis.spring.ai.harness.tool;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class SpringToolCallbackAdapter {

    private final LLMToolExecutor toolExecutor;

    public List<ToolCallback> toolCallbacks() {
        return toolExecutor.tools().stream().map(this::toSpringToolCallback).toList();
    }

    private ToolCallback toSpringToolCallback(LLMTool<?> tool) {
        var toolDefinition = ToolDefinition.builder()
                                           .name(tool.name())
                                           .description(tool.description())
                                           .inputSchema(tool.inputSchema())
                                           .build();

        return new ToolCallback() {
            @Override
            @NonNull
            public ToolDefinition getToolDefinition() {
                return toolDefinition;
            }

            @Override
            @NonNull
            public String call(@NonNull String toolInput) {
                var result = toolExecutor.execute(tool.name(), "spring-ai", toolInput);
                return switch (result) {
                    case LLMToolResult success when !success.error() -> success.content();
                    case LLMToolResult error -> "{\"error\": \"" + error.content().replace("\"", "\\\"") + "\"}";
                };
            }
        };
    }
}
