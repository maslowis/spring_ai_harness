package org.maslowis.spring.ai.harness.permission.collector;

import org.maslowis.spring.ai.harness.permission.PermissionProperties;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.entries.*;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class PermissionLoader extends PermissionCollector {

    @Autowired
    public PermissionLoader(PermissionProperties properties, WorkspaceGuard guard) {
        // В рабочем приложении используем стандартные пути; тесты могут передать свои через второй конструктор.
        super(properties, guard, Map.of(
                PermissionSource.USER, Path.of(System.getProperty("user.home"), ".harness", "permissions.yaml"),
                PermissionSource.PROJECT, guard.root().resolve(".harness/permissions.yaml"),
                PermissionSource.LOCAL, guard.root().resolve(".harness/permissions.local.yaml")));
    }

    public LLMToolPermissionContext load() {
        ArrayList<PermissionEntry> rules = new ArrayList<>();
        ArrayList<Path> directories = new ArrayList<>();
        addRules(rules, properties.allow(), PermissionBehavior.ALLOW, PermissionSource.APPLICATION);
        addRules(rules, properties.deny(), PermissionBehavior.DENY, PermissionSource.APPLICATION);
        addRules(rules, properties.ask(), PermissionBehavior.ASK, PermissionSource.APPLICATION);

        properties.additionalDirectories().forEach(path -> directories.add(guard.resolve(path)));

        PermissionMode mode = properties.mode();

        for (PermissionSource source : List.of(PermissionSource.USER, PermissionSource.PROJECT, PermissionSource.LOCAL)) {
            Path file = files.get(source);
            // В тестах карта может содержать не все источники; отсутствующий источник пропускаем.
            if (file == null) continue;
            // Читаем один YAML. Если файла нет, получим пустую карту и сохраним прежний режим.
            Map<String, Object> settings = read(file);
            // Списки allow/ask/deny добавляем к уже собранным правилам; не заменяем и не сортируем по узости шаблона.
            for (PermissionBehavior behavior : PermissionBehavior.values())
                addRules(rules, strings(settings.get(behavior.name().toLowerCase(Locale.ROOT))), behavior, source);
            // Дополнительные рабочие каталоги тоже собираем из всех источников.
            for (String directory : strings(settings.get("additional-directories")))
                directories.add(guard.resolve(directory));
            // Только явно заданный mode заменяет предыдущий; файл с одними правилами режим не меняет.
            if (settings.get("mode") != null) mode = PermissionMode.valueOf(settings.get("mode").toString());
        }


        return new LLMToolPermissionContext(mode, rules, directories);

    }

    private static void addRules(List<PermissionEntry> out, List<String> values, PermissionBehavior behavior, PermissionSource source) {
        // Разбираем Tool(pattern), сохраняем тип и источник.
        for (String line : values) {
            out.add(new PermissionEntry(PermissionRule.parse(line), behavior, source));
        }
    }
}
