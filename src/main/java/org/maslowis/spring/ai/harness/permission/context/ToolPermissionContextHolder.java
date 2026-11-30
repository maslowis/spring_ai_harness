package org.maslowis.spring.ai.harness.permission.context;

import org.maslowis.spring.ai.harness.permission.collector.PermissionLoader;
import org.maslowis.spring.ai.harness.permission.collector.PermissionUpdater;
import org.maslowis.spring.ai.harness.permission.entries.PermissionEntry;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.permission.entries.PermissionUpdate;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

@Component
public class ToolPermissionContextHolder {
    private final PermissionUpdater updater;
    private final WorkspaceGuard guard;
    private volatile LLMToolPermissionContext current;

    @Autowired
    public ToolPermissionContextHolder(PermissionUpdater updater, PermissionLoader loader, WorkspaceGuard guard) {
        this.updater = updater;
        this.guard = guard;
        this.current = loader.load();
    }

    public LLMToolPermissionContext snapshot() {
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
