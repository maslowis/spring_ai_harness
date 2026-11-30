package org.maslowis.spring.ai.harness.permission.prompt;

import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.console.Printer;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.permission.entries.PermissionUpdate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Component
@Profile("!test")
public class ConsolePermissionPrompt implements PermissionPrompt {
    private final BufferedReader input;

    public ConsolePermissionPrompt() {
        // Рабочий диалог читает UTF-8 из stdin; второй конструктор позволяет тестам подставить строки.
        this(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)));
    }

    ConsolePermissionPrompt(BufferedReader input) {
        this.input = input;
    }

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
     * Строка для человека: что изменится и надолго ли.
     */
    static String describe(PermissionUpdate update) {
        String scope = update.destination() == PermissionSource.SESSION
                       ? "на сессию"
                       : "в настройках " + update.destination().name().toLowerCase(Locale.ROOT);
        return switch (update) {
            case PermissionUpdate.Directory added -> "рабочий каталог " + added.path() + " " + scope;
            case PermissionUpdate.Rule added -> added.behavior() + " " + added.rule() + " " + scope;
        };
    }

    /**
     * Неизвестное слово, пустая строка, отсутствие ввода и n означают отказ.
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
