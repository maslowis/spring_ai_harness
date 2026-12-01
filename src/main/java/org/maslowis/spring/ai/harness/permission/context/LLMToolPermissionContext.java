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
        // The rule list of this snapshot cannot be modified; publish a new set with a new context.
        ruleEntries = List.copyOf(ruleEntries);
        // Similarly freeze working directories so readers cannot see them change mid-check.
        additionalWorkingDirectories = List.copyOf(additionalWorkingDirectories);
    }

    public static LLMToolPermissionContext empty() {
        // An empty context is convenient for tests; a production app starts with orders from OrdersCollector.
        return new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(), List.of());
    }

    /**
     * A rule without a pattern for the whole tool: Bash, but not Bash(git *). null means none.
     * Single place for call checking and for deciding whether to show the Tool to the model.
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
