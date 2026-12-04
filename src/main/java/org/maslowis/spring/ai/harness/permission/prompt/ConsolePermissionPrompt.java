package org.maslowis.spring.ai.harness.permission.prompt;

import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.console.Printer;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.permission.entries.PermissionUpdate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Component
@Profile("!test")
public class ConsolePermissionPrompt implements PermissionPrompt {

    @Override
    public Answer ask(String toolName, String target, PermissionDecision decision) {
        String remember = describeAll(decision.suggestions());
        Printer.printQuestion(toolName, target, decision.reason(), remember);
        Answer answer = parse(Printer.readLine());
        return (answer == Answer.ALLOW_ALWAYS && remember == null) ? Answer.DENY : answer;
    }

    private static @Nullable String describeAll(List<PermissionUpdate> suggestions) {
        if (suggestions.isEmpty()) return null;
        return suggestions.stream().map(ConsolePermissionPrompt::describe).collect(Collectors.joining(" + "));
    }

    /**
     * Message for the user: what will change and how long it will last.
     */
    static String describe(PermissionUpdate update) {
        String scope = update.destination() == PermissionSource.SESSION
                       ? "for the session"
                       : "in settings " + update.destination().name().toLowerCase(Locale.ROOT);
        return switch (update) {
            case PermissionUpdate.Directory added -> "working directory " + added.path() + " " + scope;
            case PermissionUpdate.Rule added -> added.behavior() + " " + added.rule() + " " + scope;
        };
    }

    /**
     * Unknown word, empty string, no input and [n] mean denial.
     */
    static PermissionPrompt.Answer parse(@Nullable String line) {
        if (line == null) return PermissionPrompt.Answer.DENY;
        return switch (line.strip().toLowerCase(Locale.ROOT)) {
            case "y", "yes", "д", "да" -> PermissionPrompt.Answer.ALLOW_ONCE;
            case "a", "always", "в", "всегда" -> PermissionPrompt.Answer.ALLOW_ALWAYS;
            default -> PermissionPrompt.Answer.DENY;
        };
    }
}
