package org.maslowis.tool;

import org.maslowis.permission.entries.PermissionDecision;
import org.maslowis.tool.context.LLMToolContext;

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
