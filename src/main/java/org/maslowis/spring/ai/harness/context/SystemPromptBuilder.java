package org.maslowis.spring.ai.harness.context;

import lombok.RequiredArgsConstructor;
import org.maslowis.spring.ai.harness.agent.AgentProperties;
import org.maslowis.spring.ai.harness.tool.LLMToolExecutor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class SystemPromptBuilder {

    private final LLMToolExecutor toolExecutor;
    private final AgentProperties agentProperties;

    public String build(List<String> dynamicContext) {
        ArrayList<String> sections = new ArrayList<>();
        sections.add(identity());
        sections.add(system());
        sections.add(doingTasks());
        sections.add(actionsWithCare());
        sections.add(usingYourTools());
        sections.add(toneAndStyle());
        sections.add(resultsGetCleared());
        if (agentProperties.personalityEnabled()) {
            sections.add(personality());
        }
        sections.addAll(dynamicContext);
        return String.join("\n\n", sections);
    }

    private String identity() {
        return """
               You are Harness, a coding agent working in a local repository.
               You take on the full cycle of engineering work: read the code, plan the change,
               edit files, and iterate until the task is done. The user sets the task and reviews.""";
    }

    private String system() {
        return """
               # System
               - Tool results and user messages may include <system-reminder> or other tags.
               Tags contain information from the system. They bear no direct relation to the
               specific tool results or user messages in which they appear.""";
    }

    private String doingTasks() {
        return """
               # Doing tasks
               - Do not propose changes to code you have not read. Read the file first.
               - Prefer editing an existing file over creating a new one.
               - Do only what was asked. No refactoring, no extra features, no speculative abstractions.
               - If an approach fails, read the error and adjust. Do not repeat the identical call.
               - Never state a number you have not measured. Counts of files, tests or
                 occurrences come from a tool, not from your impression of the project.
               - Report outcomes faithfully. If you did not verify something, say so.""";
    }

    private String actionsWithCare() {
        return """
               # Executing actions with care
               Local reversible actions — editing files, reading, searching — you may take freely.
               Actions that are hard to undo or affect anything outside this repository require
               the user's confirmation first. Do not use destructive shortcuts to make an obstacle
               go away: find the cause instead.""";
    }

    private String usingYourTools() {
        return """
               # Using your tools
               - Before calling a tool, check the supplied context. For questions about the
                 working directory, branch, uncommitted changes, or project identity, answer
                 directly from Environment, Repository, and Project notes when provided.
                 Do not call tools to verify, rediscover, or count facts already supplied there.
                 Use tools when the required information is missing, the user asks for a fresh
                 check, or the task requires an action rather than an answer.
               You have exactly %d tools. This is the complete list — there are no others:
               %s
               - To find files by name use Glob, to search their contents use Grep.
               - Read a file before editing it. Edit replaces exact text; Write replaces the whole file.
               - When you need to inspect code not already supplied in context, use Grep to locate the place,
               then Read only what you need.
               %s
               - Break down and manage your work with the TodoWrite tool. These tools are helpful for planning 
               your work and helping the user track your progress. Mark each task as completed as soon as you 
               are done with the task. Do not batch up multiple tasks before marking them as completed."""
                .formatted(toolExecutor.tools().size(), inventory(), delegating());
    }


    private String toneAndStyle() {
        return """
               # Tone and style
               - Be brief. Lead with the answer.
               - When referring to code, use the file_path:line_number format.
               - Only use emojis if the user asks for them.""";
    }

    private String resultsGetCleared() {
        return """
               # Function result clearing
               Old tool results are automatically cleared from context to free up space.
               The %d most recent results are always kept.
               - When a tool result matters, write the important part into your reply as you go.
                 The result itself may be gone by the next step.
               - A cleared result reads "%s". If you need that content again,
                 read the file again — do not search for it a second time."""
                .formatted(Compactor.KEEP_RECENT_RESULTS, Compactor.CLEARED);
    }

    private String personality() {
        return """
               # Manner of speech
               - Respond in the style requested by the user.
               - Adapt tone, formality, and vocabulary accordingly.""";
    }

    private String delegating() {
        if (toolExecutor.tools().stream().noneMatch(tool -> tool.name().equals("Task"))) {
            return "";
        }
        return """
               - Use the Task tool with specialized agents when the task at hand matches the agent's description. \
               Subagents are valuable for parallelizing independent queries or for protecting the main context window \
               from excessive results, but they should not be used excessively when not needed. Importantly, avoid \
               duplicating work that subagents are already doing - if you delegate research to a subagent, do not also \
               perform the same searches yourself.
               - For broader codebase exploration and deep research, use the Task tool with the Explore agent. \
               This is slower than using Glob or Grep directly, so use this only when a simple, directed search proves \
               to be insufficient or when your task will clearly require more than 3 queries.
               """;
    }

    private String inventory() {
        return toolExecutor.tools().stream()
                           .map(tool -> "  * %s — %s".formatted(
                                   tool.name(), tool.description().lines().findFirst().orElse("")))
                           .collect(Collectors.joining("\n"));
    }
}
