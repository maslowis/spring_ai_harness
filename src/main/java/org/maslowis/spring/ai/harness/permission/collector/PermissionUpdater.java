package org.maslowis.spring.ai.harness.permission.collector;

import org.maslowis.spring.ai.harness.permission.PermissionProperties;
import org.maslowis.spring.ai.harness.permission.entries.PermissionEntry;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class PermissionUpdater extends PermissionCollector {

    @Autowired
    public PermissionUpdater(PermissionProperties properties, WorkspaceGuard guard) {
        // В рабочем приложении используем стандартные пути; тесты могут передать свои через второй конструктор.
        super(properties, guard, Map.of(PermissionSource.LOCAL, guard.root().resolve(".harness/permissions.local.yaml")));
    }

    public void saveLocalRule(PermissionEntry entry) {
        Path file = files.get(PermissionSource.LOCAL);
        if (file == null) throw new IllegalStateException("не указан файл локальных разрешений");
        Map<String, Object> settings = read(file);
        String key = entry.behavior().name().toLowerCase(Locale.ROOT);
        List<String> rules = new ArrayList<>(strings(settings.get(key)));
        String rule = entry.rule().toString();
        if (rules.contains(rule)) return;
        rules.add(rule);
        settings.put(key, rules);

        // Записываем рядом и заменяем файл после успешной записи.
        try {
            Files.createDirectories(file.getParent());
            Path temporary = Files.createTempFile(file.getParent(), "permissions-", ".yaml");
            try {
                Files.writeString(temporary, new Yaml().dump(settings));
                try {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw new IllegalStateException("не сохранить настройки " + file, e);
        }
    }

}
