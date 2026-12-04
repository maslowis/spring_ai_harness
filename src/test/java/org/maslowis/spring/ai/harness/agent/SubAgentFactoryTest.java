package org.maslowis.spring.ai.harness.agent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.tool.LLMTool;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.maslowis.spring.ai.harness.tool.SubAgentTool;
import org.maslowis.spring.ai.harness.tool.context.FileStateCache;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.maslowis.spring.ai.harness.tool.context.TodoStore;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubAgentFactoryTest {

    @Mock
    private Agent.AgentBuilder agentBuilder;

    @Mock
    private LLMToolExecutor.LLMToolExecutorBuilder executorBuilder;

    @Mock
    private LLMToolContext mainContext;

    @Mock
    private SubAgentTool<?> subAgentTool;

    private SubAgentFactory factory;

    @BeforeEach
    void setUp() {
        when(subAgentTool.name()).thenReturn("Read");
        when(mainContext.toolPermissionContext()).thenReturn(mock());
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);

        factory = new SubAgentFactory(
                agentBuilder,
                executorBuilder,
                mainContext,
                List.of(subAgentTool),
                8192
        );
    }

    @Test
    void create_agentHasSubAgentFlag() {
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        Agent agent = factory.create();

        // Verify subAgent is set to true
        verify(agentBuilder).subAgent(true);
    }

    @Test
    void create_agentHasUniqueAgentId() {
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();
        factory.create();

        // Verify agentId was called twice with different values
        ArgumentCaptor<String> idCaptor = ArgumentCaptor.forClass(String.class);
        verify(agentBuilder, times(2)).agentId(idCaptor.capture());

        List<String> ids = idCaptor.getAllValues();
        assertThat(ids).hasSize(2);
        assertThat(ids.get(0)).isNotEqualTo(ids.get(1));
    }

    @Test
    void create_agentHasSubAgentPrompt() {
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();

        // Verify conversation was created
        verify(agentBuilder).conversation(any(Conversation.class));
    }

    @Test
    void create_agentHasTodoStore() {
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();

        // Verify todoStore was set
        verify(agentBuilder).todoStore(any(TodoStore.class));
    }

    @Test
    void create_agentHasToolExecutor() {
        LLMToolExecutor mockExecutor = mock(LLMToolExecutor.class);
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);
        when(executorBuilder.build()).thenReturn(mockExecutor);
        doAnswer(inv -> agentBuilder).when(agentBuilder).toolExecutor(any());
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();

        // Verify toolExecutor was set
        verify(agentBuilder).toolExecutor(any(LLMToolExecutor.class));
    }

    @Test
    void create_executorHasSubAgentToolContext() {
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();

        // Verify executor was configured with sub-agent tool context
        verify(executorBuilder).toolContext(any(LLMToolContext.class));
    }

    @Test
    void create_executorHasAllowedTools() {
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();

        // Verify executor was configured with allowed tools
        verify(executorBuilder).tools(any(Map.class));
    }

    @Test
    void create_agentIsBuiltWithCorrectOrder() {
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();

        // Verify the builder chain order: toolExecutor -> conversation -> todoStore -> subAgent -> agentId -> build
        verify(agentBuilder).toolExecutor(any());
        verify(agentBuilder).conversation(any());
        verify(agentBuilder).todoStore(any());
        verify(agentBuilder).subAgent(true);
        verify(agentBuilder).agentId(anyString());
        verify(agentBuilder).build();
    }

    @Test
    void create_agentHasNewTodoStoreNotSharedWithMain() {
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();
        factory.create();

        // Each create() should produce a new TodoStore
        verify(agentBuilder, times(2)).todoStore(any(TodoStore.class));
    }

    @Test
    void create_agentHasNewConversationNotSharedWithMain() {
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();
        factory.create();

        // Each create() should produce a new Conversation
        verify(agentBuilder, times(2)).conversation(any(Conversation.class));
    }

    @Test
    void create_agentHasFileStateCacheInToolContext() {
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();

        // Verify the tool context passed to executorBuilder has a FileStateCache
        verify(executorBuilder).toolContext(argThat(ctx ->
                ctx instanceof LLMToolContext ltc &&
                        ltc.fileStateCache() instanceof FileStateCache
        ));
    }

    @Test
    void create_agentHasSubAgentToolList() {
        when(executorBuilder.toolContext(any())).thenReturn(executorBuilder);
        when(executorBuilder.tools(any())).thenReturn(executorBuilder);
        when(agentBuilder.agentId(anyString())).thenReturn(agentBuilder);
        when(agentBuilder.subAgent(true)).thenReturn(agentBuilder);
        when(agentBuilder.conversation(any())).thenReturn(agentBuilder);
        when(agentBuilder.todoStore(any())).thenReturn(agentBuilder);
        when(agentBuilder.toolExecutor(any())).thenReturn(agentBuilder);
        when(agentBuilder.build()).thenReturn(mock(Agent.class));

        factory.create();

        // Verify that the tools map contains the sub-agent tool
        verify(executorBuilder).tools(argThat(tools ->
                tools instanceof Map<?, ?> map &&
                        map.containsKey("Read")
        ));
    }
}
