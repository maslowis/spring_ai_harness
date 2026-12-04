package org.maslowis.spring.ai.harness.agent;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import org.maslowis.spring.ai.harness.context.Compactor;
import org.maslowis.spring.ai.harness.context.ContextManager;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.maslowis.spring.ai.harness.tool.SpringToolCallbackAdapter;
import org.maslowis.spring.ai.harness.tool.context.TodoStore;
import org.maslowis.spring.ai.harness.tool.guard.RepeatedToolCallGuard;
import org.maslowis.spring.ai.harness.tool.impl.AgentTool;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Agent {
    private static final String BLOCK_NOTICE = """
                                               TOOL CALL BLOCKED — HARD RESTRICTION
                                               The previous tool call was blocked. This operation and all previously failed approaches are strictly forbidden.
                                               You MUST NOT retry any blocked or previously failed operation, including with identical, equivalent, or superficially modified arguments.
                                               You MAY continue the original task ONLY if you can identify a genuinely different, untried approach that could make meaningful progress.
                                               If no such approach exists, you MUST STOP immediately and clearly explain to the user why the task cannot be completed and what is blocking you.
                                               Under no circumstances attempt a blocked operation again.
                                               """;
    private final String agentId;
    private final boolean subAgent;
    private final Conversation conversation;
    private final ChatModel chatModel;
    private final ApplicationEventPublisher eventPublisher;
    private final AgentProperties properties;
    private final LLMToolExecutor toolExecutor;
    private final SpringToolCallbackAdapter toolCallbackAdapter;
    private final ContextManager contextManager;
    private final TodoStore todoStore;
    private final Compactor compactor;

    @Builder.Default
    private boolean agentsListed = false;

    public String run(String userMessage) {
        final var startTime = Instant.now();
        final var maxTurns = properties.maxTurns();

        compactor.autocompact(conversation);
        conversation.addUserMessage(userMessage);

        publishEvent(new AgentEvent.Request(userMessage));
        addSystemReminder(todoStore.reminderAfterUserMessage());
        if (!agentsListed) {
            addSystemReminder(Optional.of(AgentTool.LISTING_REMINDER));
            agentsListed = true;
        }

        final var repeatedCallGuard = new RepeatedToolCallGuard();
        for (var turn = 1; turn <= maxTurns; turn++) {
            compactor.microcompact(conversation);
            final var prompt = conversation.toPromptMessages();
            publishEvent(new AgentEvent.CallChatModel(turn, prompt));
            var assistantMessage = callChatModel(prompt);
            conversation.addAssistantMessage(assistantMessage);

            if (!assistantMessage.hasToolCalls()) {
                publishEvent(new AgentEvent.Answer(assistantMessage.getText()));
                publishEvent(new AgentEvent.RoundSuccess(turn, Duration.between(startTime, Instant.now())));
                return assistantMessage.getText();
            }

            callTools(assistantMessage.getToolCalls(), repeatedCallGuard);
        }
        publishEvent(new AgentEvent.RoundLimitReached(maxTurns, Duration.between(startTime, Instant.now())));

        return "Agent cycle reached max turns = %d".formatted(maxTurns);
    }


    private void callTools(List<AssistantMessage.ToolCall> toolCalls, RepeatedToolCallGuard repeatedCallGuard) {
        boolean anyBlocked = false;
        var toolResponses = new ArrayList<ToolResponseMessage.ToolResponse>();

        for (AssistantMessage.ToolCall toolCall : toolCalls) {
            final var toolResult = repeatedCallGuard.execute(toolExecutor, toolCall, eventPublisher);
            anyBlocked |= repeatedCallGuard.blocked();
            todoStore.countToolResult(toolCall.arguments(), toolResult);
            toolResponses.add(new ToolResponseMessage.ToolResponse(toolCall.id(), toolCall.name(), toolResult.content()));
        }
        conversation.addToolResponseMessage(ToolResponseMessage.builder().responses(toolResponses).build());

        if (anyBlocked) {
            conversation.addUserMessage(BLOCK_NOTICE);
        } else {
            addSystemReminder(todoStore.reminderAfterToolResults());
        }
    }

    private AssistantMessage callChatModel(List<Message> promptMessages) {
        var prompt = Prompt.builder()
                           .messages(promptMessages)
                           .chatOptions(toolOptions())
                           .build();

        return Optional.ofNullable(chatModel.call(prompt).getResult())
                       .orElseThrow((() -> new RuntimeException("Chat model response is null")))
                       .getOutput();
    }

    private ChatOptions toolOptions() {
        return chatModel.getOptions()
                        .mutate()
                        .combineWith(ToolCallingChatOptions.builder().
                                                           toolCallbacks(toolCallbackAdapter.toolCallbacks()))
                        .build();
    }

    private boolean mainAgent() {
        return !subAgent;
    }

    private void publishEvent(AgentEvent agentEvent) {
        if (mainAgent()) {
            eventPublisher.publishEvent(agentEvent);
        }
    }

    private void addSystemReminder(Optional<String> reminder) {
        if (reminder.isPresent() && mainAgent()) {
            conversation.addSystemReminder(reminder.get());
        }
    }

}
