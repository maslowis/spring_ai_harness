package org.maslowis.spring.ai.harness.agent;

import org.maslowis.spring.ai.harness.context.Compactor;
import org.maslowis.spring.ai.harness.context.ContextManager;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.maslowis.spring.ai.harness.tool.SpringToolCallbackAdapter;
import org.maslowis.spring.ai.harness.tool.context.TodoStore;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

@Configuration
public class AgentConfiguration {

    @Bean("commonAgentBuilder")
    @Scope("prototype")
    public Agent.AgentBuilder agentBuilder(ChatModel chatModel,
                                           ApplicationEventPublisher eventPublisher,
                                           AgentProperties agentProperties,
                                           Compactor compactor) {
        return Agent.builder()
                    .chatModel(chatModel)
                    .eventPublisher(eventPublisher)
                    .properties(agentProperties)
                    .compactor(compactor);
    }

    @Bean("mainLLMAgent")
    public Agent agent(Agent.AgentBuilder agentBuilder,
                       LLMToolExecutor toolExecutor,
                       SpringToolCallbackAdapter toolCallbackAdapter,
                       ContextManager contextManager,
                       TodoStore todoStore) {
        return agentBuilder.agentId("mainLLMAgent")
                           .subAgent(false)
                           .conversation(new Conversation(contextManager.systemPrompt()))
                           .toolExecutor(toolExecutor)
                           .toolCallbackAdapter(toolCallbackAdapter)
                           .contextManager(contextManager)
                           .todoStore(todoStore)
                           .build();
    }
}