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
     * Сколько токенов насчитала модель, когда отвечала последний раз: системный промпт, описания инструментов, история и сам ответ.
     */
    private int countedTokens;
    /**
     * Сколько сообщений было тогда в истории. Всё, что пришло после, модель ещё не считала.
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
    }

    public void addAssistantMessage(AssistantMessage assistantMessage) {
        messages.add(assistantMessage);
    }

    public void addSystemReminder(String text) {
        messages.add(new UserMessage("<system-reminder>\n" + text + "\n</system-reminder>"));
    }

    public void addToolResponseMessage(ToolResponseMessage toolResponseMessage) {
        messages.add(toolResponseMessage);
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


    public void replaceWithSummary(String summery) {
        countedTokens -= messages.subList(0, countedMessages).stream().mapToInt(TokenEstimator::estimate).sum();
        countedMessages = 0;
        messages.clear();
        messages.add(new UserMessage(summery));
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
                int saved = TokenEstimator.estimate(response.responseData()) - TokenEstimator.estimate(replacement);
                if (saved <= 0) continue; // уже стёрт или короче заглушки
                freed += saved;
                // Модель этот ответ уже считала — вычитаем из её счёта то, что стёрли.
                if (i < countedMessages) countedTokens -= saved;
                responses.set(j, new ToolResponseMessage.ToolResponse(response.id(), response.name(), replacement));
            }
            messages.set(i, ToolResponseMessage.builder().responses(responses).build());
        }
        return freed;
    }
}
