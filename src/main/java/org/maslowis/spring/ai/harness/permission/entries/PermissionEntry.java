package org.maslowis.spring.ai.harness.permission.entries;

public record PermissionEntry(PermissionRule rule, PermissionBehavior behavior, PermissionSource source) {
}
