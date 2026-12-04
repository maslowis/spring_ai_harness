package org.maslowis.spring.ai.harness.agent;

import org.maslowis.spring.ai.harness.tool.LLMTool;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.maslowis.spring.ai.harness.tool.SubAgentTool;
import org.maslowis.spring.ai.harness.tool.ToolExecutorConfiguration;
import org.maslowis.spring.ai.harness.tool.context.FileStateCache;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.maslowis.spring.ai.harness.tool.context.TodoStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class SubAgentFactory {
    private static final String SUBAGENT_PROMPT = """
                                                  You are a code search specialist working inside a repository. You explore
                                                  and report; you do not change anything.
                                                  You can search and read files. You have no way to edit files, run commands
                                                  or launch other agents — do not plan around abilities you do not have.
                                                  How to work:
                                                  - Use Glob to find files by name, Grep to search their contents
                                                  - Read a file only when you actually need what is inside it
                                                  - Prefer several targeted searches over reading everything
                                                  Your report is the only thing the caller will ever see. They cannot read your
                                                  history and cannot ask follow-up questions. So: answer the question that was
                                                  asked, in full, with concrete file paths and names. State plainly what you
                                                  could not find. Do not describe how you searched.""";


    private final Agent.AgentBuilder agentBuilder;
    private final LLMToolExecutor.LLMToolExecutorBuilder executorBuilder;
    private final LLMToolContext mainContext;
    private final Map<String, LLMTool<?>> allowedForSubAgent;
    private final int contextWindow;

    @Autowired
    public SubAgentFactory(Agent.AgentBuilder agentBuilder,
                           LLMToolExecutor.LLMToolExecutorBuilder executorBuilder,
                           LLMToolContext mainContext,
                           List<SubAgentTool<?>> tools,
                           @Value("${spring.ai.ollama.chat.num-ctx}") int contextWindow) {
        this.agentBuilder = agentBuilder;
        this.executorBuilder = executorBuilder;
        this.mainContext = mainContext;
        this.contextWindow = contextWindow;
        this.allowedForSubAgent = ToolExecutorConfiguration.toMap(tools);
    }

    public Agent create() {
        var todoStore = new TodoStore(contextWindow);
        var subAgentToolContext = new LLMToolContext(new FileStateCache(), mainContext.toolPermissionContext(), todoStore);
        return agentBuilder.toolExecutor(executorBuilder.toolContext(subAgentToolContext)
                                                        .tools(allowedForSubAgent)
                                                        .build())
                           .conversation(new Conversation(SUBAGENT_PROMPT))
                           .todoStore(todoStore)
                           .subAgent(true)
                           .agentId(UUID.randomUUID().toString())
                           .build();
    }
}
