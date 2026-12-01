package org.maslowis.spring.ai.harness.permission.entries;

/**
 * What will change in settings if the person agrees. This is not a decision to execute the Tool:
 * the check puts options into an ASK decision, the dialog shows them to the person, PermissionGate entrusts saving to PermissionEvaluator.
 * Two kinds of changes — two records, so there are no empty fields here and a switch on them is exhaustive.
 * Session consent is an ordinary rule: Read(//C:/shared/**) for a session is compared the same way as the same rule from YAML.
 * Mode is absent here: it is set by the person in settings and does not change during operation.
 */
public sealed interface PermissionUpdate {
    /**
     * SESSION — memory until the end of the session; LOCAL — a rule in .harness/permissions.local.yaml.
     */
    PermissionSource destination();

    /**
     * Add a rule: e.g. Bash(echo ok) + ALLOW.
     */
    record Rule(PermissionRule rule, PermissionBehavior behavior,
                PermissionSource destination) implements PermissionUpdate {
    }

    /**
     * Add a working directory for the session; this is not ALLOW for any Bash command.
     */
    record Directory(String path) implements PermissionUpdate {
        @Override
        public PermissionSource destination() {
            return PermissionSource.SESSION;
        }
    }

    static PermissionUpdate rule(PermissionRule rule, PermissionBehavior behavior, PermissionSource destination) {
        return new Rule(rule, behavior, destination);
    }

    static PermissionUpdate directory(String path) {
        return new Directory(path);
    }
}