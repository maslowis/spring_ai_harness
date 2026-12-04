package org.maslowis.spring.ai.harness.tool.context;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.context.ToolPermissionContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class LLMToolContext {
    private final FileStateCache fileStateCache;
    private final ToolPermissionContextHolder toolPermissionContext;
    private final TodoStore todoStore;

    public LLMToolPermissionContext permissions() {
        return toolPermissionContext.snapshot();
    }
}
