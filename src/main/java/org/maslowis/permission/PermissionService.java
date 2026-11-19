package org.maslowis.permission;

import lombok.RequiredArgsConstructor;
import org.maslowis.event.AgentEvent;
import org.maslowis.permission.entries.PermissionBehavior;
import org.maslowis.permission.entries.PermissionDecision;
import org.maslowis.permission.prompt.PermissionPrompt;
import org.maslowis.tool.LLMTool;
import org.maslowis.tool.context.LLMToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class PermissionService {

    private final PermissionEvaluator permissionEvaluator;
    private final PermissionPrompt permissionPrompt;
    private final ApplicationEventPublisher eventPublisher;

    public <I> PermissionDecision authorize(LLMTool<I> tool, I input, LLMToolContext context) {
        PermissionDecision decision = permissionEvaluator.evaluate(tool, input, context);
        if (decision.behavior() != PermissionBehavior.ASK) return decision;

        String target = tool.printInput(input);
        eventPublisher.publishEvent(new AgentEvent.PermissionRequested(tool.name(), target, decision.reason()));
        PermissionPrompt.Answer answer = permissionPrompt.ask(tool.name(), target, decision);
        boolean granted = answer != PermissionPrompt.Answer.DENY;
        if (answer == PermissionPrompt.Answer.ALLOW_ALWAYS) {
            permissionEvaluator.remember(decision.suggestions());
        }
        eventPublisher.publishEvent(new AgentEvent.PermissionResolved(tool.name(), granted));
        // Сам Tool.call выполнит реестр, не Gate.
        return granted ? PermissionDecision.allow("пользователь разрешил вызов") : PermissionDecision.deny("пользователь отказал в выполнении. Предложи другой способ");
    }

    /**
     * Реестр не предлагает модели Tool, который целиком запрещён. Запрет отдельного аргумента Tool не скрывает.
     */
    public boolean isAvailable(LLMTool<?> tool, LLMToolContext context) {
        return permissionEvaluator.isAvailable(tool, context);
    }

}
