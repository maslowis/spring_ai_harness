package org.maslowis.permission.context;

import lombok.RequiredArgsConstructor;
import org.maslowis.permission.collector.PermissionLoader;
import org.maslowis.permission.collector.PermissionUpdater;
import org.maslowis.permission.entries.PermissionEntry;
import org.maslowis.permission.entries.PermissionSource;
import org.maslowis.permission.entries.PermissionUpdate;
import org.maslowis.tool.guard.WorkspaceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class ToolPermissionContextHolder {
    private final PermissionUpdater updater;
    private final PermissionLoader loader;
    private final WorkspaceGuard guard;
    private LLMToolPermissionContext current;

    public synchronized LLMToolPermissionContext snapshot() {
        if (current == null) {
            current = loader.load();
        }
        return current;
    }

    public synchronized void apply(PermissionUpdate update) {
        switch (update) {
            case PermissionUpdate.Directory added -> {
                var directories = new ArrayList<>(current.additionalWorkingDirectories());
                directories.add(guard.resolve(added.path()));
                current = new LLMToolPermissionContext(current.mode(), current.ruleEntries(), directories);
            }
            case PermissionUpdate.Rule added -> {
                if (added.destination() != PermissionSource.SESSION && added.destination() != PermissionSource.LOCAL) {
                    throw new IllegalArgumentException("на диск сохраняем только правило в local");
                }
                var entry = new PermissionEntry(added.rule(), added.behavior(), added.destination());
                // Сначала файл: сбой записи не должен опубликовать постоянное согласие.
                if (added.destination() == PermissionSource.LOCAL) updater.saveLocalRule(entry);
                if (current.ruleEntries().contains(entry)) return;
                var rules = new ArrayList<>(current.ruleEntries());
                rules.add(entry);
                current = new LLMToolPermissionContext(current.mode(), rules, current.additionalWorkingDirectories());
            }
        }
    }
}
