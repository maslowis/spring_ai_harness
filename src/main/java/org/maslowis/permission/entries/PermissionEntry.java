package org.maslowis.permission.entries;

public record PermissionEntry(PermissionRule rule, PermissionBehavior behavior, PermissionSource source) {
}
