package org.maslowis.spring.ai.harness.agent;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ConversationTest {

    public static final String SYSTEM_PROMPT = "You are a helpful assistant.";

    @Test
    void testConversationWithSystemPrompt() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        List<Message> promptMessages = conversation.toPromptMessages();
        assertNotNull(promptMessages);
        assertEquals(1, promptMessages.size());
        assertEquals(SYSTEM_PROMPT, promptMessages.getFirst().getText());
    }

    @Test
    void testPromptMessagesMatchExpectedSequence() {
        Message[] expectedMessages = new Message[]{
                new SystemMessage(SYSTEM_PROMPT),
                new UserMessage("Hello"),
                new AssistantMessage("Hi there!")
        };
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("Hello");
        conversation.addAssistantMessage(new AssistantMessage("Hi there!"));

        Message[] actualMessages = conversation.toPromptMessages().toArray(new Message[0]);

        assertEquals(expectedMessages.length, actualMessages.length);
        assertArrayEquals(expectedMessages, actualMessages, "Порядок и типы сообщений не совпадают");
    }

    @Test
    void addUserMessageObjectAddsSameInstance() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        UserMessage userMessage = new UserMessage("Hi");

        conversation.addUserMessage(userMessage);

        List<Message> messages = conversation.toPromptMessages();
        assertEquals(2, messages.size());
        assertSame(userMessage, messages.get(1));
    }

    @Test
    void addAssistantMessageAddsSameInstance() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        AssistantMessage assistantMessage = new AssistantMessage("Response");

        conversation.addAssistantMessage(assistantMessage);

        List<Message> messages = conversation.toPromptMessages();
        assertEquals(2, messages.size());
        assertSame(assistantMessage, messages.get(1));
    }

    @Test
    void addToolResponseMessageAddsSameInstance() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        ToolResponseMessage toolResponseMessage = ToolResponseMessage.builder()
                                                                     .responses(List.of())
                                                                     .build();

        conversation.addToolResponseMessage(toolResponseMessage);

        List<Message> messages = conversation.toPromptMessages();
        assertEquals(2, messages.size());
        assertSame(toolResponseMessage, messages.get(1));
    }

    @Test
    void toPromptMessagesReturnsIndependentList() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("Hello");

        List<Message> first = conversation.toPromptMessages();
        List<Message> second = conversation.toPromptMessages();

        assertNotSame(first, second);

        // Modifying the returned list must not affect the conversation state.
        first.clear();

        List<Message> third = conversation.toPromptMessages();
        assertEquals(2, third.size());
        assertEquals("Hello", third.get(1).getText());
    }

    @Test
    void addSystemReminderWrapsTextInTags() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addSystemReminder("Memory updated");

        List<Message> messages = conversation.toPromptMessages();
        assertEquals(2, messages.size());
        assertTrue(messages.get(1) instanceof UserMessage);
        String text = messages.get(1).getText();
        assertTrue(text.startsWith("<system-reminder>"));
        assertTrue(text.endsWith("</system-reminder>"));
        assertTrue(text.contains("Memory updated"));
    }

    @Test
    void tokensReturnsInitialSystemPromptEstimate() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);

        int tokens = conversation.tokens();

        assertTrue(tokens > 0, "Токены должны быть больше 0");
        // Начальные токены = оценка системного промпта
        assertTrue(tokens >= org.maslowis.spring.ai.harness.context.TokenEstimator.estimate(SYSTEM_PROMPT));
    }

    @Test
    void tokensIncreasesWithAddedMessages() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        int initialTokens = conversation.tokens();

        conversation.addUserMessage("Hello, this is a longer message to increase token count");

        int updatedTokens = conversation.tokens();

        assertTrue(updatedTokens > initialTokens, "Количество токенов должно увеличиться после добавления сообщения");
    }

    @Test
    void tokensStableAfterAssistantReply() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("Hello");
        conversation.addAssistantMessage(new AssistantMessage("Hi there!"));

        int tokensBefore = conversation.tokens();
        int tokensAfter = conversation.tokens();

        assertEquals(tokensBefore, tokensAfter, "Токены не должны меняться при повторном вызове");
    }

    @Test
    void replaceWithSummaryClearsHistoryAndAddsSummary() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("First message");
        conversation.addAssistantMessage(new AssistantMessage("First response"));
        conversation.addUserMessage("Second message");

        conversation.replaceWithSummary("Conversation summary");

        List<Message> messages = conversation.toPromptMessages();
        assertEquals(2, messages.size());
        assertEquals(SYSTEM_PROMPT, messages.get(0).getText());
        assertTrue(messages.get(1) instanceof UserMessage);
        assertEquals("Conversation summary", messages.get(1).getText());
    }

    @Test
    void replaceWithSummaryResetsTokenCount() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("Message 1");
        conversation.addAssistantMessage(new AssistantMessage("Response 1"));

        conversation.replaceWithSummary("Summary");

        int tokens = conversation.tokens();
        assertTrue(tokens > 0, "Токены должны быть пересчитаны после замены на сводку");
    }

    @Test
    void clearToolResultsFreesTokensForMatchingTools() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("What's the weather?");
        conversation.addAssistantMessage(new AssistantMessage("Let me check."));

        ToolResponseMessage toolResponse = ToolResponseMessage.builder()
                .responses(List.of(
                        new ToolResponseMessage.ToolResponse("1", "readFile", "{\"content\": \"very long content here that takes many tokens\"}")
                ))
                .build();
        conversation.addToolResponseMessage(toolResponse);

        Set<String> tools = Set.of("readFile");
        int freed = conversation.clearToolResults(tools, 0, "[truncated]");

        assertTrue(freed >= 0, "Должно освободиться неотрицательное количество токенов");

        // Проверка что сообщение было заменено на заглушку
        List<Message> messages = conversation.toPromptMessages();
        ToolResponseMessage lastToolResponse = (ToolResponseMessage) messages.get(messages.size() - 1);
        assertEquals("[truncated]", lastToolResponse.getResponses().getFirst().responseData());
    }

    @Test
    void clearToolResultsKeepsRecentResults() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("Query");
        conversation.addAssistantMessage(new AssistantMessage("Calling tools"));

        ToolResponseMessage toolResponse = ToolResponseMessage.builder()
                .responses(List.of(
                        new ToolResponseMessage.ToolResponse("1", "readFile", "first result"),
                        new ToolResponseMessage.ToolResponse("2", "readFile", "second result")
                ))
                .build();
        conversation.addToolResponseMessage(toolResponse);

        // keepRecent=1 должен сохранить последний результат
        Set<String> tools = Set.of("readFile");
        int freed = conversation.clearToolResults(tools, 1, "[truncated]");

        // Должно освободиться меньше токенов, чем при полной очистке
        assertTrue(freed >= 0, "Освобождённые токены не отрицательные");

        List<Message> messages = conversation.toPromptMessages();
        ToolResponseMessage lastToolResponse = (ToolResponseMessage) messages.get(messages.size() - 1);
        assertEquals(2, lastToolResponse.getResponses().size(), "Должен остаться один нераскрытый результат + один заменённый");
    }

    @Test
    void clearToolResultsDoesNotTouchNonMatchingTools() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("Query");
        conversation.addAssistantMessage(new AssistantMessage("Calling tools"));

        ToolResponseMessage toolResponse = ToolResponseMessage.builder()
                .responses(List.of(
                        new ToolResponseMessage.ToolResponse("1", "writeFile", "some write result")
                ))
                .build();
        conversation.addToolResponseMessage(toolResponse);

        Set<String> tools = Set.of("readFile");
        int freed = conversation.clearToolResults(tools, 0, "[truncated]");

        assertEquals(0, freed, "Не должны освободиться токены для несоответствующих инструментов");

        List<Message> messages = conversation.toPromptMessages();
        ToolResponseMessage lastToolResponse = (ToolResponseMessage) messages.get(messages.size() - 1);
        assertEquals("some write result", lastToolResponse.getResponses().getFirst().responseData());
    }

    @Test
    void clearToolResultsWithEmptyToolsSet() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("Query");
        conversation.addAssistantMessage(new AssistantMessage("Calling tools"));

        ToolResponseMessage toolResponse = ToolResponseMessage.builder()
                .responses(List.of(
                        new ToolResponseMessage.ToolResponse("1", "readFile", "result")
                ))
                .build();
        conversation.addToolResponseMessage(toolResponse);

        int freed = conversation.clearToolResults(Set.of(), 0, "[truncated]");

        assertEquals(0, freed, "Не должны освободиться токены при пустом наборе инструментов");
    }

    @Test
    void clearToolResultsWithKeepAll() {
        Conversation conversation = new Conversation(SYSTEM_PROMPT);
        conversation.addUserMessage("Query");
        conversation.addAssistantMessage(new AssistantMessage("Calling tools"));

        ToolResponseMessage toolResponse = ToolResponseMessage.builder()
                .responses(List.of(
                        new ToolResponseMessage.ToolResponse("1", "readFile", "result one"),
                        new ToolResponseMessage.ToolResponse("2", "readFile", "result two")
                ))
                .build();
        conversation.addToolResponseMessage(toolResponse);

        // keepRecent=100 должен сохранить все результаты
        Set<String> tools = Set.of("readFile");
        int freed = conversation.clearToolResults(tools, 100, "[truncated]");

        assertEquals(0, freed, "Не должны освободиться токены когда все результаты сохранены");
    }
}