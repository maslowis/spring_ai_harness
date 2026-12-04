package org.maslowis.spring.ai.harness.tool;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.Accessors;
import org.maslowis.spring.ai.harness.agent.ContentUtils;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.permission.PermissionService;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.springframework.ai.util.JsonHelper;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Getter
@Accessors(fluent = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class LLMToolExecutor {

    private final ApplicationEventPublisher eventPublisher;
    private final LLMToolContext toolContext;
    private final PermissionService permissionService;
    private final Map<String, LLMTool<?>> tools;
    private final JsonHelper json = new JsonHelper();

    public List<LLMTool<?>> tools() {
        return List.copyOf(tools.values());
    }

    public LLMToolResult execute(String toolName, String id, String toolInput) {
        var tool = tools.get(toolName);

        if (tool == null) {
            return LLMToolResult.error("Unknown tool %s. Available tools: %s "
                                               .formatted(toolName, tools.keySet()));
        }
        eventPublisher.publishEvent(new AgentEvent.ToolCallStat(toolName, id, normalizeInput(tool, toolInput)));
        Instant startTime = Instant.now();
        var result = invoke(tool, toolInput);
        eventPublisher.publishEvent(new AgentEvent.ToolCallEnd(toolName,
                                                               id,
                                                               ContentUtils.preview(result.content()),
                                                               result.error(),
                                                               Duration.between(startTime, Instant.now())));
        return result;
    }

    private <I> String normalizeInput(LLMTool<I> tool, String toolInput) {
        try {
            var input = json.fromJson(toolInput, tool.inputType());
            return input == null ? "" : ContentUtils.preview(tool.printInput(input));
        } catch (Exception e) {
            return "Invalid arguments %s for tool %s: %s".formatted(toolInput, tool.name(), e.getMessage());
        }
    }

    private <I> LLMToolResult invoke(LLMTool<I> tool, String args) {
        I input;
        try {
            input = json.fromJson(args, tool.inputType());
        } catch (Exception e) {
            return LLMToolResult.error("Unable to parse arguments for tool %s: %s".formatted(tool.name(), e.getMessage()));
        }

        try {
            var decision = permissionService.authorize(tool, input, toolContext);

            if (decision.behavior() != PermissionBehavior.ALLOW)
                return LLMToolResult.error("Call tool %s denied: %s".formatted(tool.name(), decision.reason()));

            return tool.call(input);
        } catch (Exception e) {
            return LLMToolResult.error("Error calling tool %s: %s %s".formatted(tool.name(), e.getClass().getSimpleName(), e.getMessage()));
        }
    }
}
