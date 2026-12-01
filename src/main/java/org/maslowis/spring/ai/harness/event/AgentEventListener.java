package org.maslowis.spring.ai.harness.event;

import org.maslowis.spring.ai.harness.agent.ContentUtils;
import org.maslowis.spring.ai.harness.console.Printer;
import org.maslowis.spring.ai.harness.context.TokenEstimator;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.boot.ansi.AnsiColor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

@Component
public class AgentEventListener {

    @EventListener(AgentEvent.Request.class)
    public void onAgentRequest(AgentEvent.Request event) {
        Printer.printFirstLine("REQUEST:", event.userMessage(), AnsiColor.BLUE);
    }

    @EventListener(AgentEvent.CallChatModel.class)
    public void onCallChatModel(AgentEvent.CallChatModel event) {
        Printer.printFirstLine("CALL MODEL:", "", AnsiColor.BLUE);
        var sysPrompt = event.prompt()
                             .stream()
                             .filter(m -> m.getMessageType() == MessageType.SYSTEM)
                             .map(m -> "%s".formatted(m.getText()))
                             .collect(Collectors.joining("\n"));
        var chatHistory = event.prompt()
                               .stream()
                               .filter(m -> m.getMessageType() != MessageType.SYSTEM)
                               .map(Printer::extractText)
                               .toList();
        var tokens = TokenEstimator.estimate(sysPrompt + String.join("\n", chatHistory));

        Printer.printSecondLine("TURN: %d".formatted(event.turn()),
                                "TOKEN: ~%d\nSYSTEM_PROMPT:\n%sCHAT_HISTORY:\n%s".formatted(tokens, sysPrompt, chatHistory.stream()
                                                                                                                          .map(ContentUtils::preview)
                                                                                                                          .collect(Collectors.joining("\n"))),
                                AnsiColor.WHITE);
    }

    @EventListener(AgentEvent.Answer.class)
    public void onAgentAnswer(AgentEvent.Answer event) {
        Printer.printFirstLine("LLM:", event.assistantMessage(), AnsiColor.MAGENTA);
    }

    @EventListener(AgentEvent.RoundSuccess.class)
    public void onAgentRoundEnd(AgentEvent.RoundSuccess event) {
        Printer.printFirstLine("ROUND: finished", "%d turns in %d ms\n".formatted(event.turns(), event.duration().toMillis()), AnsiColor.GREEN);
    }

    @EventListener(AgentEvent.RoundLimitReached.class)
    public void onAgentRoundFailed(AgentEvent.RoundLimitReached event) {
        Printer.printFirstLine("ROUND: failed",
                               "reached max turns %d in %d ms".formatted(event.maxTurns(), event.duration().toMillis()),
                               AnsiColor.RED);

    }

    @EventListener(AgentEvent.ToolCallStat.class)
    public void onAgentToolCallStat(AgentEvent.ToolCallStat event) {
        Printer.printSecondLine("TOOL: %s".formatted(event.toolName()), "call_id: %s\ninput: %s".formatted(event.callId(), event.input()), AnsiColor.CYAN);
    }

    @EventListener(AgentEvent.ToolCallEnd.class)
    public void onAgentToolCallEnd(AgentEvent.ToolCallEnd event) {
        Printer.printSecondLine("TOOL: %s".formatted(event.toolName()),
                                "call_id: %s\nout: %s\nin %d ms".formatted(event.callId(), event.preview(), event.duration().toMillis()),
                                event.error() ? AnsiColor.RED : AnsiColor.YELLOW);

    }

    /**
     * PermissionGate sent a question event. HUD shows the message; the answer is read from the console.
     */
    @EventListener
    public void onPermissionRequested(AgentEvent.PermissionRequested event) {
        Printer.showPermissionRequested(event.toolName(), event.target(), event.reason());
    }

    /**
     * PermissionGate sent a resolution: on consent HUD shows ARMED, on refusal — a refusal message.
     */
    @EventListener
    public void onPermissionResolved(AgentEvent.PermissionResolved event) {
        Printer.showPermissionResolved(event.toolName(), event.granted());
    }

    @EventListener
    public void onTodosUpdated(AgentEvent.TodosUpdated event) {
        Printer.showTodos(event.todos());
    }

    @EventListener
    public void onContextChanged(AgentEvent.ContextCompressed event) {
        Printer.printFirstLine("CONTEXT", "Compressed: %s\n".formatted(event.reason()), AnsiColor.YELLOW);
    }
}
