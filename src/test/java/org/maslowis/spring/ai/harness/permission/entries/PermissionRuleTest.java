package org.maslowis.spring.ai.harness.permission.entries;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionRuleTest {

    @Test
    void parse_noParentheses_returnsToolNameOnly() {
        var rule = PermissionRule.parse("Bash");
        assertThat(rule.toolName()).isEqualTo("Bash");
        assertThat(rule.argumentPattern()).isNull();
    }

    @Test
    void parse_withParentheses_returnsToolAndPattern() {
        var rule = PermissionRule.parse("Edit(src/**)");
        assertThat(rule.toolName()).isEqualTo("Edit");
        assertThat(rule.argumentPattern()).isEqualTo("src/**");
    }

    @Test
    void parse_withSpaces_stripsThem() {
        var rule = PermissionRule.parse("  Read( *.md ) ");
        assertThat(rule.toolName()).isEqualTo("Read");
        assertThat(rule.argumentPattern()).isEqualTo("*.md");
    }

    @Test
    void parse_emptyParentheses_returnsNullPattern() {
        var rule = PermissionRule.parse("Bash()");
        assertThat(rule.toolName()).isEqualTo("Bash");
        assertThat(rule.argumentPattern()).isNull();
    }

    @Test
    void parse_unmatchedParentheses_throws() {
        assertThatThrownBy(() -> PermissionRule.parse("Bash(git push"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("не закрыта скобка");
    }

    @Test
    void parse_emptyString_throws() {
        assertThatThrownBy(() -> PermissionRule.parse(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("не указан инструмент");
    }

    @Test
    void parse_onlyParentheses_throws() {
        assertThatThrownBy(() -> PermissionRule.parse("()"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("не указан инструмент");
    }

    @Test
    void appliesTo_caseInsensitive() {
        var rule = new PermissionRule("Edit", null);
        assertThat(rule.appliesTo("edit")).isTrue();
        assertThat(rule.appliesTo("EDIT")).isTrue();
        assertThat(rule.appliesTo("Bash")).isFalse();
    }

    @Test
    void toString_noPattern() {
        var rule = new PermissionRule("Bash", null);
        assertThat(rule.toString()).isEqualTo("Bash");
    }

    @Test
    void toString_withPattern() {
        var rule = new PermissionRule("Edit", "src/**");
        assertThat(rule.toString()).isEqualTo("Edit(src/**)");
    }
}
