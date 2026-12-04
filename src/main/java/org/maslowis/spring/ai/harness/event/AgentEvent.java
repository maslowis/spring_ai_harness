package org.maslowis.spring.ai.harness.event;

import org.maslowis.spring.ai.harness.tool.context.TodoItem;
import org.springframework.ai.chat.messages.Message;

import java.time.Duration;
import java.util.List;

public sealed interface AgentEvent {

    record Request(String userMessage) implements AgentEvent {
    }

    record Answer(String assistantMessage) implements AgentEvent {
    }

    record RoundSuccess(int turns, Duration duration) implements AgentEvent {
    }

    record RoundLimitReached(int maxTurns, Duration duration) implements AgentEvent {
    }

    record ToolCallStat(String toolName, String callId, String input) implements AgentEvent {
    }

    record ToolCallEnd(String toolName, String callId, String preview, boolean error,
                       Duration duration) implements AgentEvent {
    }

    record CallChatModel(int turn, List<Message> prompt) implements AgentEvent {
    }

    record PermissionResolved(String toolName, boolean granted) implements AgentEvent {
    }

    record PermissionRequested(String toolName, String target, String reason) implements AgentEvent {
    }

    record TodosUpdated(List<TodoItem> todos) implements AgentEvent {
    }

    record ContextCompressed(String reason) implements AgentEvent {
    }

    record RepeatedCallBlocked(String name, int callCount) implements AgentEvent {
    }

    record SubAgentStarted(String description) implements AgentEvent {
    }

    record SubAgentFinished(String description, int length, Duration between) implements AgentEvent {
    }
}
