package org.maslowis.spring.ai.harness.tool.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.tool.LLMToolResult;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.maslowis.spring.ai.harness.tool.context.TodoStore;
import org.maslowis.spring.ai.harness.tool.impl.todo.TodoItem;
import org.maslowis.spring.ai.harness.tool.impl.todo.TodoStatus;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TodoWriteToolTest {

    private final ApplicationEventPublisher eventPublisher = mock();
    private final LLMToolContext toolContext = mock();
    private final TodoStore todoStore = mock();

    private TodoWriteTool tool;

    @BeforeEach
    void setUp() {
        when(toolContext.todos()).thenReturn(todoStore);
        tool = new TodoWriteTool(eventPublisher, toolContext);
    }

    @Test
    void name_isTodoWrite() {
        assertThat(tool.name()).isEqualTo("TodoWrite");
    }

    @Test
    void description_mentionsKeyRules() {
        assertThat(tool.description()).contains("Create and manage");
        assertThat(tool.description()).contains("IN_PROGRESS");
        assertThat(tool.description()).contains("COMPLETED");
    }

    @Test
    void inputType_returnsInputRecord() {
        assertThat(tool.inputType()).isEqualTo(TodoWriteTool.Input.class);
    }

    @Test
    void isReadOnly_returnsTrue() {
        assertThat(tool.isReadOnly()).isTrue();
    }

    @Test
    void call_nullInput_returnsError() {
        var result = tool.call(null);
        assertThat(result.error()).isTrue();
        assertThat(result.content()).isEqualTo("task list is empty");
    }

    @Test
    void call_emptyTodos_returnsSuccess() {
        var result = tool.call(new TodoWriteTool.Input(List.of()));
        assertThat(result.error()).isFalse();
        verify(toolContext).todos();
    }

    @Test
    void call_validTodos_returnsSuccess() {
        var todos = List.of(new TodoItem("Run tests", TodoStatus.IN_PROGRESS, "Running tests"));

        var result = tool.call(new TodoWriteTool.Input(todos));

        assertThat(result.error()).isFalse();
        assertThat(result.content()).contains("modified successfully");
        verify(todoStore).replace(todos);
        verify(eventPublisher).publishEvent(any(AgentEvent.TodosUpdated.class));
    }

    @Test
    void call_allCompleted_clearsTodos() {
        var todos = List.of(new TodoItem("Done", TodoStatus.COMPLETED, "Done"));

        var result = tool.call(new TodoWriteTool.Input(todos));

        assertThat(result.error()).isFalse();
        verify(todoStore).replace(List.of());
    }

    @Test
    void call_itemWithNullContent_returnsError() {
        var todos = List.of(new TodoItem(null, TodoStatus.PENDING, "form"));
        var result = tool.call(new TodoWriteTool.Input(todos));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("пустое поле content");
    }

    @Test
    void call_itemWithBlankContent_returnsError() {
        var todos = List.of(new TodoItem("  ", TodoStatus.PENDING, "form"));
        var result = tool.call(new TodoWriteTool.Input(todos));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("пустое поле content");
    }

    @Test
    void call_itemWithNullStatus_returnsError() {
        var todos = List.of(new TodoItem("Task", null, "form"));
        var result = tool.call(new TodoWriteTool.Input(todos));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("не указан status");
    }

    @Test
    void call_itemWithNullContentInList_returnsError() {
        var todos = List.of(new TodoItem(null, TodoStatus.PENDING, "form"));
        var result = tool.call(new TodoWriteTool.Input(todos));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("пустое поле content");
    }

    @Test
    void call_publishesTodosUpdatedEvent() {
        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));

        tool.call(new TodoWriteTool.Input(todos));

        verify(eventPublisher).publishEvent(new AgentEvent.TodosUpdated(List.copyOf(todos)));
    }

    @Test
    void checkPermissions_returnsAllow() {
        var input = new TodoWriteTool.Input(List.of());
        var decision = tool.checkPermissions(input, toolContext);
        assertThat(decision.behavior()).isEqualTo(org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior.ALLOW);
    }
}
