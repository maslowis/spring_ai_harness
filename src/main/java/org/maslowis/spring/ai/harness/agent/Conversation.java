package org.maslowis.spring.ai.harness.agent;

import org.maslowis.spring.ai.harness.context.TokenEstimator;
import org.springframework.ai.chat.messages.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class Conversation {

    private final SystemMessage systemMessage;
    private final List<Message> messages = new ArrayList<>();

    /**
     * How many tokens the model counted on its last response: system prompt, tool descriptions, history, and the response itself.
     */
    private int countedTokens;
    /**
     * How many messages were in the history at that time. Everything that came after has not been counted by the model yet.
     */
    private int countedMessages;

    public Conversation(String systemPrompt) {
        this.systemMessage = new SystemMessage(systemPrompt);
        this.countedTokens = TokenEstimator.estimate(systemPrompt);
    }

    public void addUserMessage(String userMessage) {
        addUserMessage(new UserMessage(userMessage));
    }

    public void addUserMessage(UserMessage userMessage) {
        messages.add(userMessage);
        countedMessages++;
        countedTokens += TokenEstimator.estimate(userMessage);
    }

    public void addAssistantMessage(AssistantMessage assistantMessage) {
        messages.add(assistantMessage);
        countedMessages++;
        countedTokens += TokenEstimator.estimate(assistantMessage);
    }

    public void addSystemReminder(String text) {
        var msg = new UserMessage("<system-reminder>\n" + text + "\n</system-reminder>");
        messages.add(msg);
        countedMessages++;
        countedTokens += TokenEstimator.estimate(msg);
    }

    public void addToolResponseMessage(ToolResponseMessage toolResponseMessage) {
        messages.add(toolResponseMessage);
        countedMessages++;
        countedTokens += TokenEstimator.estimate(toolResponseMessage);
    }

    public List<Message> toPromptMessages() {
        List<Message> promptMessages = new ArrayList<>(messages.size() + 1);
        promptMessages.add(systemMessage);
        promptMessages.addAll(messages);
        return promptMessages;
    }

    public int tokens() {
        return countedTokens + messages.subList(countedMessages, messages.size())
                                       .stream()
                                       .mapToInt(TokenEstimator::estimate)
                                       .sum();
    }


    public void replaceWithSummary(String summary) {
        // Subtract tokens for messages the model has already "seen"
        for (int i = 0; i < countedMessages; i++) {
            countedTokens -= TokenEstimator.estimate(messages.get(i));
        }
        countedMessages = 0;
        messages.clear();
        var summaryMsg = new UserMessage(summary);
        messages.add(summaryMsg);
        countedMessages++;
        countedTokens += TokenEstimator.estimate(summaryMsg);
    }

    public int clearToolResults(Set<String> tools, int keepRecent, String replacement) {
        int freed = 0;
        int seen = 0;
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (!(messages.get(i) instanceof ToolResponseMessage toolResponses)) continue;
            List<ToolResponseMessage.ToolResponse> responses = new ArrayList<>(toolResponses.getResponses());
            for (int j = responses.size() - 1; j >= 0; j--) {
                ToolResponseMessage.ToolResponse response = responses.get(j);
                if (!tools.contains(response.name()) || ++seen <= keepRecent) continue;
                int oldTokens = TokenEstimator.estimate(response.responseData());
                int newTokens = TokenEstimator.estimate(replacement);
                int saved = oldTokens - newTokens;
                if (saved <= 0) continue; // already replaced or shorter than the placeholder
                freed += saved;
                // The model has already counted this response — subtract what we removed from its count.
                if (i < countedMessages) countedTokens -= saved;
                responses.set(j, new ToolResponseMessage.ToolResponse(response.id(), response.name(), replacement));
            }
            messages.set(i, ToolResponseMessage.builder().responses(responses).build());
        }
        return freed;
    }
}
