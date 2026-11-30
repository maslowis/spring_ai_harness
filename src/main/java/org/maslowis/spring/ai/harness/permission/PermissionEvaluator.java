package org.maslowis.spring.ai.harness.permission;

import lombok.RequiredArgsConstructor;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.context.ToolPermissionContextHolder;
import org.maslowis.spring.ai.harness.permission.entries.*;
import org.maslowis.spring.ai.harness.tool.LLMTool;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class PermissionEvaluator {
    private final ToolPermissionContextHolder contextHolder;

    /**
     * Правило на весь инструмент скрывает его из списка модели; запрет отдельного пути — нет.
     */
    public boolean isAvailable(LLMTool<?> tool, LLMToolContext context) {
        return context.permissions()
                      .wholeToolRule(tool.name(), PermissionBehavior.DENY) == null;
    }

    public void remember(List<PermissionUpdate> suggestions) {
        suggestions.forEach(contextHolder::apply);
    }

    public PermissionMode mode() {
        // HUD получает текущий режим без запуска проверки конкретного вызова.
        return contextHolder.snapshot().mode();
    }

    /**
     * Только подсказка для стартового экрана. Конкретный вызов проверит evaluate.
     */
    public boolean isLocked(LLMTool<?> tool) {
        // Только значок защиты для HUD: это приблизительная подсказка, а не разрешение на выполнение.
        PermissionMode mode = mode();
        return !tool.isReadOnly() && mode != PermissionMode.BYPASS_PERMISSIONS && !(mode == PermissionMode.ACCEPT_EDITS && (tool.name().equals("Edit") || tool.name().equals("Write")));
    }

    public <I> PermissionDecision evaluate(LLMTool<I> tool, I input, LLMToolContext permissionContext) {
        LLMToolPermissionContext settings = permissionContext.permissions();
        PermissionEntry deny = settings.wholeToolRule(tool.name(), PermissionBehavior.DENY);
        if (deny != null) {
            return PermissionDecision.deny("запрещено правилом " + deny.rule());
        }

        PermissionDecision fromTool = tool.checkPermissions(input, permissionContext);
        if (fromTool.behavior() == PermissionBehavior.DENY) {
            return fromTool;
        }

        PermissionEntry ask = settings.wholeToolRule(tool.name(), PermissionBehavior.ASK);
        if (ask != null) {
            return PermissionDecision.askAlways("вопрос по правилу " + ask.rule());
        }

        if (fromTool.askAlways()) {
            return fromTool;
        }

        if (settings.mode() == PermissionMode.BYPASS_PERMISSIONS)
            return PermissionDecision.allow("режим bypassPermissions");

        PermissionEntry allow = settings.wholeToolRule(tool.name(), PermissionBehavior.ALLOW);
        if (allow != null) return PermissionDecision.allow("разрешено правилом " + allow.rule());

        return fromTool;
    }
}
