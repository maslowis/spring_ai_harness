package org.maslowis.spring.ai.harness.agent;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.maslowis.spring.ai.harness.context.Compactor;
import org.maslowis.spring.ai.harness.context.ContextManager;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.maslowis.spring.ai.harness.tool.SpringToolCallbackAdapter;
import org.maslowis.spring.ai.harness.tool.context.TodoStore;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.util.JsonHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Scope("prototype")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class Agent {

    private Conversation conversation;

    private final ChatModel chatModel;
    private final ApplicationEventPublisher eventPublisher;
    private final AgentProperties agentProperties;
    private final LLMToolExecutor toolExecutor;
    private final SpringToolCallbackAdapter toolCallbackAdapter;
    private final ContextManager context;
    private final TodoStore todos;
    private final Compactor compactor;
    private final JsonHelper json = new JsonHelper();

    @PostConstruct
    private void init() {
        conversation = new Conversation(context.systemPrompt());
    }

    public String run(String userMessage) {
        eventPublisher.publishEvent(new AgentEvent.Request(userMessage));
        var startTime = Instant.now();
        compactor.autocompact(conversation);
        conversation.addUserMessage(userMessage);
        todos.reminderAfterUserMessage().ifPresent(conversation::addSystemReminder);
        var maxTurns = agentProperties.maxTurns();

        for (var turn = 1; turn <= maxTurns; turn++) {
            compactor.microcompact(conversation);
            var prompt = conversation.toPromptMessages();
            eventPublisher.publishEvent(new AgentEvent.CallChatModel(turn, prompt));
            var assistantMessage = callChatModel(prompt);
            conversation.addAssistantMessage(assistantMessage);
            eventPublisher.publishEvent(new AgentEvent.Answer(assistantMessage.getText()));

            if (!assistantMessage.hasToolCalls()) {
                eventPublisher.publishEvent(new AgentEvent.RoundSuccess(turn, Duration.between(startTime, Instant.now())));
                return assistantMessage.getText();
            }

            var toolResponseMessage = callTools(assistantMessage.getToolCalls());
            conversation.addToolResponseMessage(toolResponseMessage);
            todos.reminderAfterToolResults().ifPresent(conversation::addSystemReminder);
        }
        eventPublisher.publishEvent(new AgentEvent.RoundLimitReached(maxTurns, Duration.between(startTime, Instant.now())));

        return "Agent cycle reached max turns = %d".formatted(maxTurns);
    }

    private ToolResponseMessage callTools(List<AssistantMessage.ToolCall> toolCalls) {
        var toolResponses = new ArrayList<ToolResponseMessage.ToolResponse>();

        for (AssistantMessage.ToolCall toolCall : toolCalls) {
            var toolResult = toolExecutor.execute(toolCall.name(), toolCall.id(), toolCall.arguments());
            todos.countToolResult(toolCall.arguments(), toolResult);
            toolResponses.add(new ToolResponseMessage.ToolResponse(toolCall.id(), toolCall.name(), toolResult.content()));
        }

        return ToolResponseMessage.builder().responses(toolResponses).build();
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

}
