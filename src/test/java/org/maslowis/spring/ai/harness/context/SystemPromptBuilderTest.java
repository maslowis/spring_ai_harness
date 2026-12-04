package org.maslowis.spring.ai.harness.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.agent.AgentProperties;
import org.maslowis.spring.ai.harness.tool.LLMTool;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SystemPromptBuilderTest {

    @Mock
    private LLMToolExecutor toolExecutor;

    @Mock
    private AgentProperties agentProperties;

    private SystemPromptBuilder builder;

    @BeforeEach
    void setUp() {
        when(toolExecutor.tools()).thenReturn(List.of());
        when(agentProperties.personalityEnabled()).thenReturn(false);
        builder = new SystemPromptBuilder(toolExecutor, agentProperties);
    }

    @Test
    void build_containsIdentitySection() {
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("You are Harness");
    }

    @Test
    void build_containsSystemSection() {
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("# System");
    }

    @Test
    void build_containsDoingTasksSection() {
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("# Doing tasks");
    }

    @Test
    void build_containsUsingYourToolsSection() {
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("# Using your tools");
    }

    @Test
    void build_containsToneAndStyleSection() {
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("# Tone and style");
    }

    @Test
    void build_containsResultsGetClearedSection() {
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("# Function result clearing");
    }

    @Test
    void build_includesDynamicContext() {
        var prompt = builder.build(List.of("Custom section"));
        assertThat(prompt).contains("Custom section");
    }

    @Test
    void build_withPersonalityEnabled_includesPersonalitySection() {
        when(agentProperties.personalityEnabled()).thenReturn(true);
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("# Manner of speech");
    }

    @Test
    void build_withTools_includesToolInventory() {
        var tool = mock(LLMTool.class);
        when(tool.name()).thenReturn("Bash");
        when(tool.description()).thenReturn("Executes commands");
        when(toolExecutor.tools()).thenReturn(List.of(tool));

        var prompt = builder.build(List.of());
        assertThat(prompt).contains("Bash");
        assertThat(prompt).contains("Executes commands");
    }

    @Test
    void build_sectionsJoinedWithNewlines() {
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("\n\n");
    }

    @Test
    void build_withoutTaskTool_excludesDelegatingSection() {
        var prompt = builder.build(List.of());
        assertThat(prompt).doesNotContain("Task tool");
        assertThat(prompt).doesNotContain("Subagents are valuable");
    }

    @Test
    void build_withTaskTool_includesDelegatingSection() {
        var taskTool = mock(LLMTool.class);
        when(taskTool.name()).thenReturn("Task");
        when(taskTool.description()).thenReturn("Launches subagents");
        when(toolExecutor.tools()).thenReturn(List.of(taskTool));

        var prompt = builder.build(List.of());
        assertThat(prompt).contains("Task tool");
        assertThat(prompt).contains("Subagents are valuable");
        assertThat(prompt).contains("Explore agent");
    }

    @Test
    void build_personalitySection_hasGenericInstructions() {
        when(agentProperties.personalityEnabled()).thenReturn(true);
        var prompt = builder.build(List.of());
        assertThat(prompt).contains("Respond in the style requested");
        assertThat(prompt).contains("Adapt tone, formality, and vocabulary");
    }
}
