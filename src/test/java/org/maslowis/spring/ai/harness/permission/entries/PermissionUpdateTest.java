package org.maslowis.spring.ai.harness.permission.entries;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionUpdateTest {

    @Test
    void rule_createsRuleUpdate() {
        var rule = new PermissionRule("Bash", "git status");
        var update = PermissionUpdate.rule(rule, PermissionBehavior.ALLOW, PermissionSource.LOCAL);
        assertThat(update).isInstanceOf(PermissionUpdate.Rule.class);
        var ruleUpdate = (PermissionUpdate.Rule) update;
        assertThat(ruleUpdate.rule()).isEqualTo(rule);
        assertThat(ruleUpdate.behavior()).isEqualTo(PermissionBehavior.ALLOW);
        assertThat(ruleUpdate.destination()).isEqualTo(PermissionSource.LOCAL);
    }

    @Test
    void directory_createsDirectoryUpdate() {
        var update = PermissionUpdate.directory("/home/user/project");
        assertThat(update).isInstanceOf(PermissionUpdate.Directory.class);
        var dirUpdate = (PermissionUpdate.Directory) update;
        assertThat(dirUpdate.path()).isEqualTo("/home/user/project");
        assertThat(dirUpdate.destination()).isEqualTo(PermissionSource.SESSION);
    }
}
