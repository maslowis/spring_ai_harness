package org.maslowis.spring.ai.harness.tool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.permission.PermissionService;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LLMToolExecutorTest {

    private record TestInput(String value) {}

    private final LLMTool<TestInput> readTool = mock();
    private final LLMTool<TestInput> editTool = mock();
    private final ApplicationEventPublisher eventPublisher = mock();
    private final LLMToolContext toolContext = mock();
    private final PermissionService permissionService = mock();

    private LLMToolExecutor executor;

    @BeforeEach
    void setUp() throws Exception {
        when(readTool.name()).thenReturn("Read");
        when(readTool.description()).thenReturn("Reads a file");
        when(readTool.inputType()).thenReturn(TestInput.class);
        when(readTool.isReadOnly()).thenReturn(true);
        when(readTool.inputSchema()).thenReturn("{}");
        when(readTool.checkPermissions(any(), any())).thenReturn(PermissionDecision.allow("allow"));
        when(readTool.printInput(any())).thenReturn("test input");

        when(editTool.name()).thenReturn("Edit");
        when(editTool.description()).thenReturn("Edits a file");
        when(editTool.inputType()).thenReturn(TestInput.class);
        when(editTool.isReadOnly()).thenReturn(false);
        when(editTool.inputSchema()).thenReturn("{}");
        when(editTool.checkPermissions(any(), any())).thenReturn(PermissionDecision.allow("allow"));
        when(editTool.printInput(any())).thenReturn("test input");

        when(permissionService.authorize(any(), any(), any())).thenReturn(PermissionDecision.allow("allow"));

        executor = new LLMToolExecutor(
                List.of(readTool, editTool),
                eventPublisher,
                toolContext,
                permissionService
        );
    }

    @Test
    void tools_returnsCopiedList() {
        var tools = executor.tools();
        assertThat(tools).hasSize(2);
        assertThat(tools).extracting(LLMTool::name).containsExactly("Read", "Edit");
    }

    @Test
    void execute_unknownTool_returnsError() {
        var result = executor.execute("Bash", "id-1", "{}");
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("Unknown tool");
    }

    @Test
    void execute_successfulCall_returnsSuccess() throws Exception {
        when(readTool.call(new TestInput("test"))).thenReturn(LLMToolResult.success("file content"));

        var result = executor.execute("Read", "call-1", "{\"value\":\"test\"}");

        assertThat(result.error()).isFalse();
        assertThat(result.content()).isEqualTo("file content");
        verify(readTool).call(new TestInput("test"));
    }

    @Test
    void execute_toolReturnsError_propagatesError() throws Exception {
        when(readTool.call(new TestInput("test"))).thenReturn(LLMToolResult.error("file not found"));

        var result = executor.execute("Read", "call-1", "{\"value\":\"test\"}");

        assertThat(result.error()).isTrue();
        assertThat(result.content()).isEqualTo("file not found");
    }

    @Test
    void execute_permissionDenied_returnsError() throws Exception {
        when(permissionService.authorize(any(), any(), any()))
                .thenReturn(PermissionDecision.deny("denied by rule"));

        var result = executor.execute("Read", "call-1", "{\"value\":\"test\"}");

        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("denied");
    }

    @Test
    void execute_publishesToolCallStatEvent() throws Exception {
        when(readTool.call(new TestInput("test"))).thenReturn(LLMToolResult.success("ok"));

        executor.execute("Read", "call-1", "{\"value\":\"test\"}");

        verify(eventPublisher).publishEvent(any(AgentEvent.ToolCallStat.class));
    }

    @Test
    void execute_publishesToolCallEndEvent() throws Exception {
        when(readTool.call(new TestInput("test"))).thenReturn(LLMToolResult.success("ok"));

        executor.execute("Read", "call-1", "{\"value\":\"test\"}");

        verify(eventPublisher).publishEvent(any(AgentEvent.ToolCallEnd.class));
    }

    @Test
    void execute_invalidJson_returnsError() throws Exception {
        var result = executor.execute("Read", "call-1", "invalid json");
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("Unable to parse arguments");
    }

    @Test
    void execute_duplicateToolName_throws() {
        LLMTool<TestInput> duplicate = mock();
        when(duplicate.name()).thenReturn("Read");
        when(duplicate.inputType()).thenReturn(TestInput.class);
        when(duplicate.isReadOnly()).thenReturn(true);
        when(duplicate.inputSchema()).thenReturn("{}");
        when(duplicate.checkPermissions(any(), any())).thenReturn(PermissionDecision.allow("allow"));
        when(duplicate.printInput(any())).thenReturn("test");

        assertThatThrownBy(() -> new LLMToolExecutor(
                        List.of(readTool, duplicate),
                        eventPublisher,
                        toolContext,
                        permissionService
                ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("duplicates");
    }
}
