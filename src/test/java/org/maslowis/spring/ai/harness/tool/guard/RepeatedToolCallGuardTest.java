package org.maslowis.spring.ai.harness.tool.guard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.maslowis.spring.ai.harness.tool.LLMToolResult;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class RepeatedToolCallGuardTest {

    private LLMToolExecutor toolExecutor;
    private ApplicationEventPublisher eventPublisher;
    private RepeatedToolCallGuard guard;

    @BeforeEach
    void setUp() {
        toolExecutor = mock(LLMToolExecutor.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        guard = new RepeatedToolCallGuard();
    }

    @Test
    void execute_firstCall_executesTool() throws Exception {
        doReturn(LLMToolResult.success("content"))
                .when(toolExecutor)
                .execute(anyString(), anyString(), anyString());

        AssistantMessage.ToolCall toolCall = createToolCall("Read", "{}");
        LLMToolResult result = guard.execute(toolExecutor, toolCall, eventPublisher);

        assertThat(result.error()).isFalse();
        assertThat(result.content()).isEqualTo("content");
        verify(toolExecutor).execute(anyString(), anyString(), anyString());
        verifyNoMoreInteractions(toolExecutor);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void execute_secondCall_executesTool() throws Exception {
        doReturn(LLMToolResult.success("content"))
                .when(toolExecutor)
                .execute(anyString(), anyString(), anyString());

        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        LLMToolResult result = guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        assertThat(result.error()).isFalse();
        assertThat(result.content()).isEqualTo("content");
        verify(toolExecutor, times(2)).execute(anyString(), anyString(), anyString());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void execute_thirdCall_executesTool() throws Exception {
        doReturn(LLMToolResult.success("content"))
                .when(toolExecutor)
                .execute(anyString(), anyString(), anyString());

        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        LLMToolResult result = guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        assertThat(result.error()).isFalse();
        assertThat(result.content()).isEqualTo("content");
        verify(toolExecutor, times(3)).execute(anyString(), anyString(), anyString());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void execute_fourthCall_blocked() throws Exception {
        doReturn(LLMToolResult.success("content"))
                .when(toolExecutor)
                .execute(anyString(), anyString(), anyString());

        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        LLMToolResult result = guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("blocked");
        assertThat(result.content()).contains("Read");
        // Should not execute the tool again
        verify(toolExecutor, times(3)).execute(anyString(), anyString(), anyString());
        // Should publish event
        verify(eventPublisher).publishEvent(argThat((Object event) ->
                event instanceof AgentEvent.RepeatedCallBlocked blocked &&
                        blocked.name().equals("Read") &&
                        blocked.callCount() == 4
        ));
    }

    @Test
    void execute_differentArguments_allows() throws Exception {
        doReturn(LLMToolResult.success("content1"))
                .when(toolExecutor)
                .execute(anyString(), anyString(), anyString());

        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        // Different arguments should allow execution
        LLMToolResult result = guard.execute(
                toolExecutor,
                createToolCall("Read", "{\"path\":\"/other\"}"),
                eventPublisher
        );

        assertThat(result.error()).isFalse();
        assertThat(result.content()).isEqualTo("content1");
        verify(toolExecutor, times(4)).execute(anyString(), anyString(), anyString());
    }

    @Test
    void execute_differentToolName_allows() throws Exception {
        doReturn(LLMToolResult.success("content1"))
                .when(toolExecutor)
                .execute(anyString(), anyString(), anyString());

        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        // Different tool name should allow execution
        LLMToolResult result = guard.execute(
                toolExecutor,
                createToolCall("Bash", "ls"),
                eventPublisher
        );

        assertThat(result.error()).isFalse();
        assertThat(result.content()).isEqualTo("content1");
        verify(toolExecutor, times(4)).execute(anyString(), anyString(), anyString());
    }

    @Test
    void blocked_returnsTrueAfterLimit() throws Exception {
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        assertThat(guard.blocked()).isFalse();

        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        assertThat(guard.blocked()).isTrue();
    }

    @Test
    void execute_publishesRepeatedCallBlockedEvent() throws Exception {
        when(toolExecutor.execute("Read", "id-1", "{}"))
                .thenReturn(LLMToolResult.success("content"));

        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);
        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        guard.execute(toolExecutor, createToolCall("Read", "{}"), eventPublisher);

        verify(eventPublisher).publishEvent(argThat((Object event) ->
                event instanceof AgentEvent.RepeatedCallBlocked
        ));
    }

    private AssistantMessage.ToolCall createToolCall(String name, String arguments) {
        return new AssistantMessage.ToolCall(
                "call-" + name + arguments.hashCode(),
                "function",
                name,
                arguments
        );
    }
}
