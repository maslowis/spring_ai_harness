package org.maslowis.spring.ai.harness.permission;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.context.ToolPermissionContextHolder;
import org.maslowis.spring.ai.harness.permission.entries.*;
import org.maslowis.spring.ai.harness.tool.LLMTool;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PermissionEvaluatorTest {

    private final ToolPermissionContextHolder contextHolder = mock();
    private PermissionEvaluator evaluator;

    @BeforeEach
    void setUp() {
        evaluator = new PermissionEvaluator(contextHolder);
    }

    @Test
    void isAvailable_returnsTrueWhenNoDenyRule() {
        var tool = mock(LLMTool.class);
        var context = mock(LLMToolContext.class);
        var permissions = mock(LLMToolPermissionContext.class);
        when(context.permissions()).thenReturn(permissions);
        when(permissions.wholeToolRule(anyString(), any())).thenReturn(null);

        assertThat(evaluator.isAvailable(tool, context)).isTrue();
    }

    @Test
    void isAvailable_returnsFalseWhenDenyRuleExists() {
        var tool = mock(LLMTool.class);
        when(tool.name()).thenReturn("TestTool");
        var context = mock(LLMToolContext.class);
        var permissions = mock(LLMToolPermissionContext.class);
        var rule = mock(PermissionEntry.class);
        when(context.permissions()).thenReturn(permissions);
        when(permissions.wholeToolRule("TestTool", PermissionBehavior.DENY)).thenReturn(rule);

        assertThat(evaluator.isAvailable(tool, context)).isFalse();
    }

    @Test
    void mode_delegatesToContextHolder() {
        when(contextHolder.snapshot()).thenReturn(mock(LLMToolPermissionContext.class));

        evaluator.mode();

        verify(contextHolder).snapshot();
    }

    @Test
    void evaluate_withDenyRule_returnsDeny() {
        var tool = mock(LLMTool.class);
        when(tool.name()).thenReturn("TestTool");
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var permissions = mock(LLMToolPermissionContext.class);
        var denyEntry = mock(PermissionEntry.class);

        when(context.permissions()).thenReturn(permissions);
        when(permissions.wholeToolRule("TestTool", PermissionBehavior.DENY)).thenReturn(denyEntry);
        when(tool.checkPermissions(input, context)).thenReturn(PermissionDecision.allow("allow"));

        var decision = evaluator.evaluate(tool, input, context);

        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.DENY);
        assertThat(decision.reason()).contains("запрещено правилом");
    }

    @Test
    void evaluate_toolDeny_returnsDeny() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var toolDecision = PermissionDecision.deny("tool denied");

        when(context.permissions()).thenReturn(mock(LLMToolPermissionContext.class));
        when(tool.checkPermissions(input, context)).thenReturn(toolDecision);

        var decision = evaluator.evaluate(tool, input, context);

        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.DENY);
        assertThat(decision.reason()).isEqualTo("tool denied");
    }

    @Test
    void evaluate_withAskRule_returnsAskAlways() {
        var tool = mock(LLMTool.class);
        when(tool.name()).thenReturn("TestTool");
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var permissions = mock(LLMToolPermissionContext.class);
        var askEntry = mock(PermissionEntry.class);

        when(context.permissions()).thenReturn(permissions);
        when(permissions.wholeToolRule("TestTool", PermissionBehavior.ASK)).thenReturn(askEntry);
        when(tool.checkPermissions(input, context)).thenReturn(PermissionDecision.allow("allow"));

        var decision = evaluator.evaluate(tool, input, context);

        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ASK);
        assertThat(decision.askAlways()).isTrue();
    }

    @Test
    void evaluate_bypassMode_returnsAllow() {
        var tool = mock(LLMTool.class);
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var permissions = mock(LLMToolPermissionContext.class);

        when(context.permissions()).thenReturn(permissions);
        when(permissions.mode()).thenReturn(PermissionMode.BYPASS_PERMISSIONS);
        when(tool.checkPermissions(input, context)).thenReturn(PermissionDecision.allow("allow"));

        var decision = evaluator.evaluate(tool, input, context);

        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ALLOW);
        assertThat(decision.reason()).isEqualTo("режим bypassPermissions");
    }

    @Test
    void evaluate_withAllowRule_returnsAllow() {
        var tool = mock(LLMTool.class);
        when(tool.name()).thenReturn("TestTool");
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var permissions = mock(LLMToolPermissionContext.class);
        var allowEntry = mock(PermissionEntry.class);

        when(context.permissions()).thenReturn(permissions);
        when(permissions.wholeToolRule("TestTool", PermissionBehavior.ALLOW)).thenReturn(allowEntry);
        when(tool.checkPermissions(input, context)).thenReturn(PermissionDecision.allow("allow"));

        var decision = evaluator.evaluate(tool, input, context);

        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ALLOW);
        assertThat(decision.reason()).contains("разрешено правилом");
    }

    @Test
    void evaluate_delegatesToToolWhenNoRules() {
        var tool = mock(LLMTool.class);
        when(tool.name()).thenReturn("TestTool");
        var input = new Object();
        var context = mock(LLMToolContext.class);
        var permissions = mock(LLMToolPermissionContext.class);
        var toolDecision = PermissionDecision.ask("ask from tool");

        when(context.permissions()).thenReturn(permissions);
        when(permissions.wholeToolRule("TestTool", PermissionBehavior.DENY)).thenReturn(null);
        when(permissions.wholeToolRule("TestTool", PermissionBehavior.ASK)).thenReturn(null);
        when(permissions.mode()).thenReturn(PermissionMode.DEFAULT);
        when(permissions.wholeToolRule("TestTool", PermissionBehavior.ALLOW)).thenReturn(null);
        when(tool.checkPermissions(input, context)).thenReturn(toolDecision);

        var decision = evaluator.evaluate(tool, input, context);

        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ASK);
        assertThat(decision.reason()).isEqualTo("ask from tool");
    }

    @Test
    void remember_delegatesToContextHolder() {
        var updates = List.of(
                PermissionUpdate.rule(new PermissionRule("Bash", "git status"), PermissionBehavior.ALLOW, PermissionSource.LOCAL)
        );

        evaluator.remember(updates);

        verify(contextHolder).apply(any(PermissionUpdate.Rule.class));
    }
}
