package org.maslowis.spring.ai.harness.permission.context;

import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.permission.entries.PermissionEntry;
import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;

import java.nio.file.Path;
import java.util.List;

public record LLMToolPermissionContext(PermissionMode mode,
                                       List<PermissionEntry> ruleEntries,
                                       List<Path> additionalWorkingDirectories) {
    public LLMToolPermissionContext {
        // Список правил этого снимка нельзя менять; новый набор публикуем новым контекстом.
        ruleEntries = List.copyOf(ruleEntries);
        // Так же фиксируем рабочие каталоги, чтобы читатель не увидел их изменение посреди проверки.
        additionalWorkingDirectories = List.copyOf(additionalWorkingDirectories);
    }

    public static LLMToolPermissionContext empty() {
        // Пустой контекст удобен тестам; рабочее приложение начинает с приказов из OrdersCollector.
        return new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(), List.of());
    }

    /**
     * Правило без шаблона на весь инструмент: Bash, но не Bash(git *). null — такого нет.
     * Одно место для проверки вызова и для решения, показывать ли Tool модели.
     */
    public @Nullable PermissionEntry wholeToolRule(String toolName, PermissionBehavior behavior) {
        for (PermissionEntry ruleEntry : ruleEntries) {
            if (ruleEntry.behavior() == behavior && ruleEntry.rule().argumentPattern() == null && ruleEntry.rule().appliesTo(toolName)) {
                return ruleEntry;
            }
        }
        return null;
    }

}
