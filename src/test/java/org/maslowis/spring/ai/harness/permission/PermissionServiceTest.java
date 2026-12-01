package org.maslowis.spring.ai.harness.permission;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.event.AgentEvent;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.permission.prompt.PermissionPrompt;
import org.maslowis.spring.ai.harness.tool.LLMTool;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PermissionServiceTest {

    private final PermissionEvaluator permissionEvaluator = mock();
    private final PermissionPrompt permissionPrompt = mock();
    private final ApplicationEventPublisher eventPublisher = mock();

    private PermissionService service;

    @BeforeEach
    void setUp() {
        service = new PermissionService(permissionEvaluator, permissionPrompt, eventPublisher);
    }

    @Test
    void authorize_allowDecision_returnsAllow() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var decision = PermissionDecision.allow("allow");

        when(permissionEvaluator.evaluate(any(), any(), any())).thenReturn(decision);

        var result = service.authorize(tool, input, context);

        assertThat(result.behavior()).isEqualTo(PermissionBehavior.ALLOW);
        verify(permissionPrompt, never()).ask(any(), any(), any());
    }

    @Test
    void authorize_denyDecision_returnsDeny() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var decision = PermissionDecision.deny("deny");

        when(permissionEvaluator.evaluate(any(), any(), any())).thenReturn(decision);

        var result = service.authorize(tool, input, context);

        assertThat(result.behavior()).isEqualTo(PermissionBehavior.DENY);
    }

    @Test
    void authorize_askDecision_promptsUser() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var decision = PermissionDecision.ask("ask");

        when(permissionEvaluator.evaluate(any(), any(), any())).thenReturn(decision);
        when(permissionPrompt.ask(any(), any(), any())).thenReturn(PermissionPrompt.Answer.ALLOW_ONCE);

        var result = service.authorize(tool, input, context);

        assertThat(result.behavior()).isEqualTo(PermissionBehavior.ALLOW);
        verify(permissionPrompt).ask(any(), any(), any());
    }

    @Test
    void authorize_askDecision_userDenies_returnsDeny() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var decision = PermissionDecision.ask("ask");

        when(permissionEvaluator.evaluate(any(), any(), any())).thenReturn(decision);
        when(permissionPrompt.ask(any(), any(), any())).thenReturn(PermissionPrompt.Answer.DENY);

        var result = service.authorize(tool, input, context);

        assertThat(result.behavior()).isEqualTo(PermissionBehavior.DENY);
    }

    @Test
    void authorize_askDecision_publishesPermissionRequestedEvent() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var decision = PermissionDecision.ask("ask");

        when(permissionEvaluator.evaluate(any(), any(), any())).thenReturn(decision);
        when(permissionPrompt.ask(any(), any(), any())).thenReturn(PermissionPrompt.Answer.ALLOW_ONCE);

        service.authorize(tool, input, context);

        verify(eventPublisher).publishEvent(any(AgentEvent.PermissionRequested.class));
    }

    @Test
    void authorize_askDecision_publishesPermissionResolvedEvent() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var decision = PermissionDecision.ask("ask");

        when(permissionEvaluator.evaluate(any(), any(), any())).thenReturn(decision);
        when(permissionPrompt.ask(any(), any(), any())).thenReturn(PermissionPrompt.Answer.ALLOW_ONCE);

        service.authorize(tool, input, context);

        verify(eventPublisher).publishEvent(any(AgentEvent.PermissionResolved.class));
    }

    @Test
    void authorize_allowAlways_remembersRule() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var decision = PermissionDecision.ask("ask")
                .withSuggestions(List.of(
                        org.maslowis.spring.ai.harness.permission.entries.PermissionUpdate.rule(
                                new org.maslowis.spring.ai.harness.permission.entries.PermissionRule("Bash", "git status"),
                                PermissionBehavior.ALLOW,
                                org.maslowis.spring.ai.harness.permission.entries.PermissionSource.LOCAL
                        )
                ));

        when(permissionEvaluator.evaluate(any(), any(), any())).thenReturn(decision);
        when(permissionPrompt.ask(any(), any(), any())).thenReturn(PermissionPrompt.Answer.ALLOW_ALWAYS);

        service.authorize(tool, input, context);

        verify(permissionEvaluator).remember(any());
    }

    @Test
    void isAvailable_delegatesToEvaluator() {
        var tool = mock(LLMTool.class);
        var context = mock(LLMToolContext.class);

        service.isAvailable(tool, context);

        verify(permissionEvaluator).isAvailable(tool, context);
    }
}
