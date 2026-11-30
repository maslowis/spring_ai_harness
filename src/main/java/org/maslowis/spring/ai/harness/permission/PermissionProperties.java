package org.maslowis.spring.ai.harness.permission;

import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

@ConfigurationProperties("harness.permission")
public record PermissionProperties( // Режим по умолчанию, если application.yaml не задал свой.
                                    @DefaultValue("DEFAULT") PermissionMode mode,
                                    // Строки разрешающих правил: например Bash(git status).
                                    @DefaultValue({}) List<String> allow,
                                    // Запреты: например Read(.env). Они сильнее разрешений любого источника.
                                    @DefaultValue({}) List<String> deny,
                                    // Явные обязательные вопросы: например Edit(src/security/**).
                                    @DefaultValue({}) List<String> ask,
                                    // Дополнительные рабочие каталоги; это не ALLOW для всех Bash-команд.
                                    @DefaultValue({}) List<String> additionalDirectories) {
}
