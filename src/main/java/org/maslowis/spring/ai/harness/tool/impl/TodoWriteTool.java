package org.maslowis.spring.ai.harness.tool.impl;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.tool.LLMToolBase;
import org.maslowis.spring.ai.harness.tool.LLMToolResult;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.maslowis.spring.ai.harness.tool.impl.todo.TodoItem;
import org.maslowis.spring.ai.harness.tool.impl.todo.TodoStatus;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class TodoWriteTool extends LLMToolBase<TodoWriteTool.Input> {

    private final ApplicationEventPublisher eventPublisher;
    private final LLMToolContext context;

    @Override
    public String name() {
        return "TodoWrite";
    }

    @Override
    public String description() {
        return """
               Create and manage a structured task list for the current session.
               Use it to track progress on multi-step work and to keep the plan visible.
               ## When to use
               - The task takes three or more distinct steps
               - The user gave several things to do at once (numbered or comma-separated)
               - You are starting a step — mark it IN_PROGRESS BEFORE the work, not after
               - You finished a step — mark it COMPLETED immediately, do not batch
               ## When not to use
               - A single straightforward action
               - A purely conversational or informational request
               ## Task states
               - PENDING: not started
               - IN_PROGRESS: being worked on right now. EXACTLY ONE at a time
               - COMPLETED: fully finished
               Only mark a step COMPLETED when it is really done. If you hit an error,
               leave it IN_PROGRESS and add a task for what blocks you.
               ## Rules
               - Send the whole list every time. It replaces the previous one
               - Every item needs both content ("Run the tests") and activeForm ("Running the tests")
               ## Example
               User: Add a dark mode toggle. Run the tests when you are done.
               Assistant: *calls TodoWrite before touching anything:*
                 1. [IN_PROGRESS] Add the toggle component — "Adding the toggle component"
                 2. [PENDING] Wire it to the theme store — "Wiring it to the theme store"
                 3. [PENDING] Run the tests — "Running the tests"
               *then does step 1 and calls TodoWrite again: step 1 COMPLETED, step 2 IN_PROGRESS.*""";
    }

    @Override
    public Class<Input> inputType() {
        return Input.class;
    }

    @Override
    public LLMToolResult call(Input input) {
        if (input == null) return LLMToolResult.error("task list is empty");
        String problem = findProblem(input.todos());
        if (problem != null) return LLMToolResult.error(problem);
        context.todos().replace(allDone(input.todos()) ? List.of() : input.todos());
        eventPublisher.publishEvent(new AgentEvent.TodosUpdated(List.copyOf(input.todos())));
        return LLMToolResult.success("""
                                     Todos have been modified successfully. \
                                     Ensure that you continue to use the todo list to track your progress. \
                                     Please proceed with the current tasks if applicable""");
    }

    @Override
    public boolean isReadOnly() {
        return true;
    }

    @Override
    public PermissionDecision checkPermissions(Input input, LLMToolContext context) {
        return PermissionDecision.allow("todo list save in memory");
    }

    private boolean allDone(List<TodoItem> todos) {
        return todos.stream().allMatch(item -> item.status() == TodoStatus.COMPLETED);
    }

    private @Nullable String findProblem(@Nullable List<TodoItem> todos) {
        if (todos == null) return "task list not passed";
        for (TodoItem item : todos) {
            if (item == null || item.content() == null || item.content().isBlank()) {
                return "task has empty content field";
            }
            if (item.status() == null) {
                return "status not specified for task '%s'".formatted(item.content());
            }
            if (item.activeForm() == null || item.activeForm().isBlank()) {
                return "task '%s' has empty activeForm field".formatted(item.content());
            }
        }
        return null;
    }

    public record Input(@ToolParam(description = "The updated todo list, in full")
                        List<TodoItem> todos) {
    }
}
