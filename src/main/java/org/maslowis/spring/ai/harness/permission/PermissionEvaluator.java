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
     * A rule for the whole tool hides it from the model's list; a ban on a specific path does not.
     */
    public boolean isAvailable(LLMTool<?> tool, LLMToolContext context) {
        return context.permissions()
                      .wholeToolRule(tool.name(), PermissionBehavior.DENY) == null;
    }

    public void remember(List<PermissionUpdate> suggestions) {
        suggestions.forEach(contextHolder::apply);
    }

    public PermissionMode mode() {
        // HUD gets the current mode without running a check for a specific call.
        return contextHolder.snapshot().mode();
    }

    /**
     * Only a hint for the startup screen. A specific call will be checked by evaluate.
     */
    public boolean isLocked(LLMTool<?> tool) {
        // Only a protection icon for HUD: this is an approximate hint, not a permission to execute.
        PermissionMode mode = mode();
        return !tool.isReadOnly() && mode != PermissionMode.BYPASS_PERMISSIONS && !(mode == PermissionMode.ACCEPT_EDITS && (tool.name().equals("Edit") || tool.name().equals("Write")));
    }

    public <I> PermissionDecision evaluate(LLMTool<I> tool, I input, LLMToolContext permissionContext) {
        LLMToolPermissionContext settings = permissionContext.permissions();
        PermissionEntry deny = settings.wholeToolRule(tool.name(), PermissionBehavior.DENY);
        if (deny != null) {
            return PermissionDecision.deny("denied by rule " + deny.rule());
        }

        PermissionDecision fromTool = tool.checkPermissions(input, permissionContext);
        if (fromTool.behavior() == PermissionBehavior.DENY) {
            return fromTool;
        }

        PermissionEntry ask = settings.wholeToolRule(tool.name(), PermissionBehavior.ASK);
        if (ask != null) {
            return PermissionDecision.askAlways("question by rule " + ask.rule());
        }

        if (fromTool.askAlways()) {
            return fromTool;
        }

        if (settings.mode() == PermissionMode.BYPASS_PERMISSIONS)
            return PermissionDecision.allow("bypassPermissions mode");

        PermissionEntry allow = settings.wholeToolRule(tool.name(), PermissionBehavior.ALLOW);
        if (allow != null) return PermissionDecision.allow("allowed by rule " + allow.rule());

        return fromTool;
    }
}
