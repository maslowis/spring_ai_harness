package org.maslowis.spring.ai.harness.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.agent.AgentProperties;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContextManagerTest {

    @Mock
    private GitStatusProvider gitStatusProvider;

    @Mock
    private ProjectMemoryLoader projectMemoryLoader;

    private SystemPromptBuilder systemPromptBuilder;

    @Mock
    private AgentProperties agentProperties;

    private ContextManager contextManager;

    @BeforeEach
    void setUp() {
        when(agentProperties.getWorkspaceRoot()).thenReturn(Path.of("/project"));
        systemPromptBuilder = mock(SystemPromptBuilder.class);
        contextManager = new ContextManager(
                gitStatusProvider,
                projectMemoryLoader,
                systemPromptBuilder,
                agentProperties
        );
    }

    @Test
    void systemPrompt_notCached() {
        when(systemPromptBuilder.build(anyList())).thenReturn("system prompt");

        var first = contextManager.systemPrompt();
        var second = contextManager.systemPrompt();

        assertThat(first).isEqualTo("system prompt");
        assertThat(second).isEqualTo("system prompt");
        // Builder called every time — no caching to keep git status and memory fresh
        verify(systemPromptBuilder, times(2)).build(anyList());
    }

    @Test
    void systemPrompt_includesGitStatus() {
        when(gitStatusProvider.describe()).thenReturn("Branch: main");
        when(projectMemoryLoader.load()).thenReturn(null);

        ArgumentCaptor<List<String>> contextCaptor = ArgumentCaptor.forClass(List.class);
        when(systemPromptBuilder.build(contextCaptor.capture())).thenReturn("prompt");

        contextManager.systemPrompt();

        var context = contextCaptor.getValue();
        assertThat(context).anyMatch(s -> s.contains("Branch: main"));
    }

    @Test
    void systemPrompt_includesProjectMemory() {
        when(projectMemoryLoader.load()).thenReturn("Project notes");

        ArgumentCaptor<List<String>> contextCaptor = ArgumentCaptor.forClass(List.class);
        when(systemPromptBuilder.build(contextCaptor.capture())).thenReturn("prompt");

        contextManager.systemPrompt();

        var context = contextCaptor.getValue();
        assertThat(context).anyMatch(s -> s.contains("Project notes"));
    }

    @Test
    void systemPrompt_skipsGitStatusWhenNull() {
        when(gitStatusProvider.describe()).thenReturn(null);
        when(projectMemoryLoader.load()).thenReturn(null);

        ArgumentCaptor<List<String>> contextCaptor = ArgumentCaptor.forClass(List.class);
        when(systemPromptBuilder.build(contextCaptor.capture())).thenReturn("prompt");

        contextManager.systemPrompt();

        var context = contextCaptor.getValue();
        assertThat(context).noneMatch(s -> s.contains("Branch:"));
    }

    @Test
    void systemPrompt_skipsMemoryWhenNull() {
        when(gitStatusProvider.describe()).thenReturn("Branch: main");
        when(projectMemoryLoader.load()).thenReturn(null);

        ArgumentCaptor<List<String>> contextCaptor = ArgumentCaptor.forClass(List.class);
        when(systemPromptBuilder.build(contextCaptor.capture())).thenReturn("prompt");

        contextManager.systemPrompt();

        var context = contextCaptor.getValue();
        assertThat(context).noneMatch(s -> s.contains("HARNESS.md"));
    }

    @Test
    void systemPrompt_includesEnvironmentInfo() {
        when(gitStatusProvider.describe()).thenReturn(null);
        when(projectMemoryLoader.load()).thenReturn(null);

        ArgumentCaptor<List<String>> contextCaptor = ArgumentCaptor.forClass(List.class);
        when(systemPromptBuilder.build(contextCaptor.capture())).thenReturn("prompt");

        contextManager.systemPrompt();

        var context = contextCaptor.getValue();
        assertThat(context).anyMatch(s -> s.contains("Working directory"));
    }
}
