package org.maslowis.spring.ai.harness.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.maslowis.spring.ai.harness.agent.Conversation;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.context.ApplicationEventPublisher;

import java.util.NoSuchElementException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompactorTest {

    @Mock
    private ChatModel chatModel;

    @Mock
    private ApplicationEventPublisher publisher;

    @Mock
    private Conversation conversation;

    private Compactor compactor;

    @BeforeEach
    void setUp() {
        // contextWindow = 10000, threshold = 4000
        compactor = new Compactor(chatModel, publisher, 10000);
    }

    @Test
    void constants_areCorrect() {
        assertThat(Compactor.KEEP_RECENT_RESULTS).isEqualTo(5);
        assertThat(Compactor.CLEARED).isEqualTo("[Old tool result content cleared]");
        assertThat(Compactor.AUTOCOMPACT_PERCENT).isEqualTo(40);
    }

    @Test
    void autocompact_belowThreshold_doesNothing() {
        when(conversation.tokens()).thenReturn(1000);

        compactor.autocompact(conversation);

        verifyNoInteractions(chatModel);
    }

    @Test
    void autocompact_aboveThreshold_callsChatModel() {
        when(conversation.tokens()).thenReturn(5000);
        when(conversation.toPromptMessages()).thenReturn(List.of(new UserMessage("hello")));

        AssistantMessage assistantMessage = mock();
        when(assistantMessage.getText()).thenReturn("summary");
        Generation generation = mock();
        when(generation.getOutput()).thenReturn(assistantMessage);
        ChatResponse response = mock();
        when(response.getResult()).thenReturn(generation);
        when(chatModel.call(any(Prompt.class))).thenReturn(response);

        compactor.autocompact(conversation);

        verify(chatModel).call(any(Prompt.class));
        verify(conversation).replaceWithSummary(anyString());
        verify(publisher).publishEvent(any(AgentEvent.ContextCompressed.class));
    }

    @Test
    void autocompact_nullResult_throws() {
        when(conversation.tokens()).thenReturn(5000);
        when(conversation.toPromptMessages()).thenReturn(List.of(new UserMessage("hello")));

        ChatResponse response = mock();
        when(response.getResult()).thenReturn(null);
        when(chatModel.call(any(Prompt.class))).thenReturn(response);

        assertThatThrownBy(() -> compactor.autocompact(conversation))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void microcompact_noToolResults_doesNothing() {
        when(conversation.clearToolResults(any(), anyInt(), anyString())).thenReturn(0);

        compactor.microcompact(conversation);

        verify(conversation).clearToolResults(any(), anyInt(), anyString());
        verify(publisher, never()).publishEvent(any());
    }

    @Test
    void microcompact_withToolResults_publishesEvent() {
        when(conversation.clearToolResults(any(), anyInt(), anyString())).thenReturn(100);

        compactor.microcompact(conversation);

        verify(conversation).clearToolResults(any(), anyInt(), anyString());
        verify(publisher).publishEvent(any(AgentEvent.ContextCompressed.class));
    }
}
