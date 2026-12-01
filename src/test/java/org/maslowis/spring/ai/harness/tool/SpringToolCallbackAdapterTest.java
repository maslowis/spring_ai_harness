package org.maslowis.spring.ai.harness.tool;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link SpringToolCallbackAdapter}.
 */
class SpringToolCallbackAdapterTest {

    @Test
    @DisplayName("toolCallbacks() returns one callback per tool")
    void toolCallbacksCount() {
        var executor = mock(LLMToolExecutor.class);
        var tool1 = new DummyTool("tool1", "desc1", String.class, "{}");
        var tool2 = new DummyTool("tool2", "desc2", String.class, "{}");
        when(executor.tools()).thenReturn(List.of(tool1, tool2));

        var adapter = new SpringToolCallbackAdapter(executor);
        var callbacks = adapter.toolCallbacks();

        assertThat(callbacks).hasSize(2);
    }

    @Test
    @DisplayName("callback has correct tool definition")
    void callbackDefinition() {
        var executor = mock(LLMToolExecutor.class);
        var tool = new DummyTool("my-tool", "my description", String.class, "{\"type\":\"object\"}");
        when(executor.tools()).thenReturn(List.of(tool));

        var adapter = new SpringToolCallbackAdapter(executor);
        var callbacks = adapter.toolCallbacks();

        assertThat(callbacks).hasSize(1);
        var callback = callbacks.get(0);
        assertThat(callback.getToolDefinition().name()).isEqualTo("my-tool");
        assertThat(callback.getToolDefinition().description()).isEqualTo("my description");
        assertThat(callback.getToolDefinition().inputSchema()).isNotNull();
    }

    @Test
    @DisplayName("callback call() delegates to toolExecutor and returns success content")
    void callbackCallDelegates() {
        var executor = mock(LLMToolExecutor.class);
        var tool = new DummyTool("tool", "desc", String.class, "{}");
        when(executor.tools()).thenReturn(List.of(tool));
        when(executor.execute("tool", "spring-ai", "{}"))
                .thenReturn(LLMToolResult.success("hello from tool"));

        var adapter = new SpringToolCallbackAdapter(executor);
        var callbacks = adapter.toolCallbacks();

        var callback = callbacks.get(0);
        var result = callback.call("{}");

        assertThat(result).isEqualTo("hello from tool");
        verify(executor).execute("tool", "spring-ai", "{}");
    }

    @Test
    @DisplayName("callback call() returns JSON error on tool failure")
    void callbackCallReturnsErrorAsJson() {
        var executor = mock(LLMToolExecutor.class);
        var tool = new DummyTool("tool", "desc", String.class, "{}");
        when(executor.tools()).thenReturn(List.of(tool));
        when(executor.execute("tool", "spring-ai", "{}"))
                .thenReturn(LLMToolResult.error("something went wrong"));

        var adapter = new SpringToolCallbackAdapter(executor);
        var callbacks = adapter.toolCallbacks();

        var callback = callbacks.get(0);
        var result = callback.call("{}");

        assertThat(result).contains("\"error\"");
        assertThat(result).contains("something went wrong");
    }

    @Test
    @DisplayName("empty tools list → empty callbacks list")
    void emptyTools() {
        var executor = mock(LLMToolExecutor.class);
        when(executor.tools()).thenReturn(List.of());

        var adapter = new SpringToolCallbackAdapter(executor);
        assertThat(adapter.toolCallbacks()).isEmpty();
    }

    // ── Dummy tool for testing ──────────────────────────────────────────

    private static class DummyTool implements LLMTool<String> {
        private final String name;
        private final String description;
        private final Class<String> inputType;
        private final String schema;

        DummyTool(String name, String description, Class<String> inputType, String schema) {
            this.name = name;
            this.description = description;
            this.inputType = inputType;
            this.schema = schema;
        }

        @Override
        public String name() { return name; }

        @Override
        public String description() { return description; }

        @Override
        public Class<String> inputType() { return inputType; }

        @Override
        public String inputSchema() { return schema; }

        @Override
        public String printInput(String input) { return input; }

        @Override
        public LLMToolResult call(String input) {
            return LLMToolResult.success("ok");
        }

        @Override
        public boolean isReadOnly() { return false; }

        @Override
        public PermissionDecision checkPermissions(String input, LLMToolContext context) {
            return PermissionDecision.allow("test");
        }
    }
}
