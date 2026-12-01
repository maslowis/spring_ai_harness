package org.maslowis.spring.ai.harness.tool.impl.todo;

import org.springframework.ai.tool.annotation.ToolParam;

public record TodoItem(
        @ToolParam(description = "Imperative form of the task, e.g. \"Run the tests\"")
        String content,

        @ToolParam(description = "Task state. Exactly one task is IN_PROGRESS at a time")
        TodoStatus status,

        @ToolParam(description = "Present continuous form shown while the task runs, e.g. \"Running the tests\"")
        String activeForm) {

    /**
     * What to show a person: a task in progress names itself in the present tense.
     */
    public String label() {
        return status == TodoStatus.IN_PROGRESS ? activeForm : content;
    }
}
