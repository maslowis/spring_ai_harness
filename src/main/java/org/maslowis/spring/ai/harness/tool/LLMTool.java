package org.maslowis.spring.ai.harness.tool;

import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;

public interface LLMTool<I> {
    String name();

    String description();

    Class<I> inputType();

    LLMToolResult call(I input);

    boolean isReadOnly();

    String printInput(I input);

    String inputSchema();

    PermissionDecision checkPermissions(I input, LLMToolContext context);
}
