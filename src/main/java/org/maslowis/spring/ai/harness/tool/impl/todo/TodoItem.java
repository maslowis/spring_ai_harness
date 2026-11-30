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
     * Что показать человеку: задача в работе называет себя в настоящем времени.
     */
    public String label() {
        return status == TodoStatus.IN_PROGRESS ? activeForm : content;
    }
}
