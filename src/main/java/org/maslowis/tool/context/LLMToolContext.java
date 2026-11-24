package org.maslowis.tool.context;

import lombok.RequiredArgsConstructor;
import org.maslowis.permission.context.LLMToolPermissionContext;
import org.maslowis.permission.context.ToolPermissionContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class LLMToolContext {
    private final FileStateCache fileStateCache;
    private final ToolPermissionContextHolder toolPermissionContext;

    public FileStateCache fileStateCache() {
        return fileStateCache;
    }

    public LLMToolPermissionContext permissions() {
        return toolPermissionContext.snapshot();
    }
}
