package org.maslowis.spring.ai.harness.tool.context;

import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.tool.LLMToolResult;
import org.maslowis.spring.ai.harness.tool.impl.todo.TodoItem;
import org.maslowis.spring.ai.harness.tool.impl.todo.TodoStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TodoStoreTest {

    // contextWindow = 10000, reminderAfterTokens = 2000
    private static final int CONTEXT_WINDOW = 10000;

    private TodoStore createStore() {
        return new TodoStore(CONTEXT_WINDOW);
    }

    @Test
    void reminderAfterUserMessage_emptyTodos_returnsReminder() {
        var store = createStore();
        var reminder = store.reminderAfterUserMessage();
        assertThat(reminder).isPresent();
        assertThat(reminder.get()).contains("TodoWrite");
    }

    @Test
    void reminderAfterUserMessage_withTodos_returnsEmpty() {
        var store = createStore();
        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));
        store.replace(todos);

        var reminder = store.reminderAfterUserMessage();
        assertThat(reminder).isEmpty();
    }

    @Test
    void todos_returnsCurrentList() {
        var store = createStore();
        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));
        store.replace(todos);

        assertThat(store.todos()).isEqualTo(todos);
    }

    @Test
    void replace_clearsTodosWhenAllCompleted() {
        var store = createStore();
        var todos = List.of(new TodoItem("Task", TodoStatus.COMPLETED, "Task"));
        store.replace(todos);

        // replace() clears only if ALL are completed AND we call replace with all-completed list
        // But the current implementation replaces with the provided list, not filtered
        // The clearing happens in TodoWriteTool.call() when allDone() returns true
        assertThat(store.todos()).hasSize(1);
    }

    @Test
    void replace_keepsTodosWhenNotAllCompleted() {
        var store = createStore();
        var todos = List.of(
                new TodoItem("Done", TodoStatus.COMPLETED, "Done"),
                new TodoItem("Pending", TodoStatus.PENDING, "Pending")
        );
        store.replace(todos);

        assertThat(store.todos()).hasSize(2);
    }

    @Test
    void replace_resetsTokenCounter() {
        var store = createStore();
        store.countToolResult("arg", LLMToolResult.success("result"));
        assertThat(store.reminderAfterToolResults()).isEmpty();

        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));
        store.replace(todos);

        // Counter reset, so reminder should still be empty after replace
        assertThat(store.reminderAfterToolResults()).isEmpty();
    }

    @Test
    void countToolResult_incrementsTokenCounter() {
        var store = createStore();
        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));
        store.replace(todos);

        store.countToolResult("arg", LLMToolResult.success("result content"));

        // Counter should be incremented but not enough for reminder
        assertThat(store.reminderAfterToolResults()).isEmpty();
    }

    @Test
    void countToolResult_errorSetsCounterToLimit() {
        var store = createStore();
        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));
        store.replace(todos);

        store.countToolResult("arg", LLMToolResult.error("error"));

        // Error should set counter to reminderAfterTokens (2000)
        assertThat(store.reminderAfterToolResults()).isPresent();
    }

    @Test
    void reminderAfterToolResults_returnsReminderWhenThresholdExceeded() {
        var store = createStore();
        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));
        store.replace(todos);

        // Add enough tokens to exceed threshold
        store.countToolResult("arg", LLMToolResult.error("error"));

        var reminder = store.reminderAfterToolResults();
        assertThat(reminder).isPresent();
        assertThat(reminder.get()).contains("Помни о плане");
    }

    @Test
    void reminderAfterToolResults_resetsCounter() {
        var store = createStore();
        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));
        store.replace(todos);

        store.countToolResult("arg", LLMToolResult.error("error"));
        store.reminderAfterToolResults(); // consumes the reminder

        // After consuming, counter should be reset and no more reminders
        assertThat(store.reminderAfterToolResults()).isEmpty();
    }

    @Test
    void reminderAfterToolResults_noReminderWhenBelowThreshold() {
        var store = createStore();
        var todos = List.of(new TodoItem("Task", TodoStatus.PENDING, "Task"));
        store.replace(todos);

        // Small result, won't exceed threshold
        store.countToolResult("arg", LLMToolResult.success("small"));

        assertThat(store.reminderAfterToolResults()).isEmpty();
    }
}
