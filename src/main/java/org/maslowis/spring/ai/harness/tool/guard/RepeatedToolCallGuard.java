package org.maslowis.spring.ai.harness.tool.guard;

import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.maslowis.spring.ai.harness.tool.LLMToolResult;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.context.ApplicationEventPublisher;

public class RepeatedToolCallGuard {

    static final int LIMIT = 3;

    private static final String REFUSAL = """
                                          Your last tool call was blocked and NOT executed:
                                          %s %s
                                          Last result: %s
                                          Do not send this call again. Your next tool call must differ from it in tool name or arguments.
                                          If no different call can help, answer the user without calling tools.""";

    private record Call(String toolName, String arguments) {

    }

    private Call lastCall;
    private int callCount;
    private LLMToolResult lastResult;

    public LLMToolResult execute(LLMToolExecutor executor, AssistantMessage.ToolCall toolCall, ApplicationEventPublisher publisher) {
        Call call = new Call(toolCall.name(), toolCall.arguments());
        if (!call.equals(lastCall)) {
            lastCall = call;
            callCount = 0;
        }
        callCount++;
        if (blocked()) {
            publisher.publishEvent(new AgentEvent.RepeatedCallBlocked(toolCall.name(), callCount));

            return LLMToolResult.error(REFUSAL.formatted(toolCall.name(), toolCall.arguments(), lastResult));
        }
        lastResult = executor.execute(toolCall.name(), toolCall.id(), toolCall.arguments());
        return lastResult;
    }

    public boolean blocked() {
        return callCount > LIMIT;
    }
}
