package org.maslowis.spring.ai.harness.permission.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.permission.collector.PermissionLoader;
import org.maslowis.spring.ai.harness.permission.collector.PermissionUpdater;
import org.maslowis.spring.ai.harness.permission.entries.*;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ToolPermissionContextHolderTest {

    @Mock
    private PermissionUpdater updater;

    @Mock
    private PermissionLoader loader;

    @Mock
    private WorkspaceGuard guard;

    private ToolPermissionContextHolder holder;

    @BeforeEach
    void setUp() {
        var initialContext = new LLMToolPermissionContext(
                PermissionMode.DEFAULT,
                List.of(),
                List.of()
        );
        when(loader.load()).thenReturn(initialContext);
        holder = new ToolPermissionContextHolder(updater, loader, guard);
    }

    @Test
    void snapshot_returnsCurrentContext() {
        var snapshot = holder.snapshot();
        assertThat(snapshot.mode()).isEqualTo(PermissionMode.DEFAULT);
    }

    @Test
    void apply_directory_addsWorkingDirectory() {
        var directory = Path.of("/new/dir");
        when(guard.resolve("/new/dir")).thenReturn(directory);

        holder.apply(PermissionUpdate.directory("/new/dir"));

        var snapshot = holder.snapshot();
        assertThat(snapshot.additionalWorkingDirectories()).contains(directory);
    }

    @Test
    void apply_rule_addsRuleToLocal() {
        var rule = new PermissionRule("Bash", "git status");
        var update = PermissionUpdate.rule(rule, PermissionBehavior.ALLOW, PermissionSource.LOCAL);

        holder.apply(update);

        var snapshot = holder.snapshot();
        assertThat(snapshot.ruleEntries())
                .anyMatch(e -> e.rule().equals(rule) && e.behavior() == PermissionBehavior.ALLOW);
    }

    @Test
    void apply_rule_savesToLocalFile() {
        var rule = new PermissionRule("Bash", "git status");
        var update = PermissionUpdate.rule(rule, PermissionBehavior.ALLOW, PermissionSource.LOCAL);

        holder.apply(update);

        verify(updater).saveLocalRule(any(PermissionEntry.class));
    }

    @Test
    void apply_multipleDirectories_accumulates() {
        when(guard.resolve("/dir1")).thenReturn(Path.of("/dir1"));
        when(guard.resolve("/dir2")).thenReturn(Path.of("/dir2"));
        
        holder.apply(PermissionUpdate.directory("/dir1"));
        holder.apply(PermissionUpdate.directory("/dir2"));

        var snapshot = holder.snapshot();
        assertThat(snapshot.additionalWorkingDirectories()).hasSize(2);
    }
}
