package org.maslowis.tool.context;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.maslowis.permission.context.LLMToolPermissionContext;
import org.maslowis.permission.context.ToolPermissionContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
@Getter
@Accessors(fluent = true)
public class LLMToolContext {
    private final FileStateCache fileStateCache;
    private final ToolPermissionContextHolder toolPermissionContext;

    public LLMToolPermissionContext permissions() {
        return toolPermissionContext.snapshot();
    }
}
