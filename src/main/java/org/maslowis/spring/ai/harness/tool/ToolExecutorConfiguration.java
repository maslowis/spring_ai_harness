package org.maslowis.spring.ai.harness.tool;

import org.jspecify.annotations.NonNull;
import org.maslowis.spring.ai.harness.permission.PermissionService;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
public class ToolExecutorConfiguration {

    @Bean
    @Scope("prototype")
    public LLMToolExecutor.LLMToolExecutorBuilder builder(ApplicationEventPublisher eventPublisher,
                                                          PermissionService permissionService) {
        return LLMToolExecutor.builder()
                              .eventPublisher(eventPublisher)
                              .permissionService(permissionService);
    }

    @Bean("mainToolExecutor")
    public LLMToolExecutor toolExecutor(LLMToolExecutor.LLMToolExecutorBuilder builder,
                                        LLMToolContext toolContext,
                                        List<LLMTool<?>> tools) {
        final Map<String, LLMTool<?>> toolsMap = toMap(tools);
        return builder.toolContext(toolContext).tools(toolsMap).build();
    }

    public static @NonNull Map<String, LLMTool<?>> toMap(List<? extends LLMTool<?>> tools) {
        final Map<String, LLMTool<?>> toolsMap = new LinkedHashMap<>();
        for (LLMTool<?> tool : tools) {
            var existed = toolsMap.put(tool.name(), tool);
            if (existed != null) {
                throw new IllegalStateException("Tool %s has a duplicates: %s - %s"
                                                        .formatted(tool.name(), existed.getClass(), tool.getClass()));
            }
        }
        return toolsMap;
    }
}
