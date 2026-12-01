package org.maslowis.spring.ai.harness.permission.context;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.permission.entries.PermissionEntry;
import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;
import org.maslowis.spring.ai.harness.permission.entries.PermissionRule;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link LLMToolPermissionContext}.
 */
class LLMToolPermissionContextTest {

    // ── empty() ─────────────────────────────────────────────────────────

    @Nested
    @DisplayName("empty()")
    class Empty {

        @Test
        @DisplayName("returns context with DEFAULT mode")
        void defaultMode() {
            var ctx = LLMToolPermissionContext.empty();
            assertThat(ctx.mode()).isEqualTo(PermissionMode.DEFAULT);
            assertThat(ctx.ruleEntries()).isEmpty();
            assertThat(ctx.additionalWorkingDirectories()).isEmpty();
        }
    }

    // ── Constructor — immutable copies ──────────────────────────────────

    @Nested
    @DisplayName("Constructor creates immutable copies")
    class Constructor {

        @Test
        @DisplayName("ruleEntries is unmodifiable copy")
        void ruleEntriesImmutable() {
            var original = new ArrayList<>(List.of(
                    new PermissionEntry(new PermissionRule("Bash", "git *"), PermissionBehavior.ALLOW, PermissionSource.APPLICATION)));
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, original, List.of());
            original.add(new PermissionEntry(new PermissionRule("Bash", "ls"), PermissionBehavior.DENY, PermissionSource.APPLICATION));
            // ctx should not see the new element
            assertThat(ctx.ruleEntries()).hasSize(1);
        }

        @Test
        @DisplayName("additionalWorkingDirectories is unmodifiable copy")
        void directoriesImmutable() {
            var dirs = new ArrayList<>(List.of(Path.of("/tmp")));
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(), dirs);
            dirs.add(Path.of("/var"));
            assertThat(ctx.additionalWorkingDirectories()).hasSize(1);
        }
    }

    // ── wholeToolRule ───────────────────────────────────────────────────

    @Nested
    @DisplayName("wholeToolRule()")
    class WholeToolRule {

        @Test
        @DisplayName("returns rule when tool matches and no pattern")
        void exactMatch() {
            var noPatternRule = new PermissionEntry(
                    new PermissionRule("Bash", null),
                    PermissionBehavior.ALLOW,
                    PermissionSource.APPLICATION);
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(noPatternRule), List.of());

            assertThat(ctx.wholeToolRule("Bash", PermissionBehavior.ALLOW))
                    .isSameAs(noPatternRule);
        }

        @Test
        @DisplayName("returns null when no rule for behavior")
        void noRuleForBehavior() {
            var allowRule = new PermissionEntry(
                    new PermissionRule("Bash", null),
                    PermissionBehavior.ALLOW,
                    PermissionSource.APPLICATION);
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(allowRule), List.of());

            assertThat(ctx.wholeToolRule("Bash", PermissionBehavior.DENY))
                    .isNull();
        }

        @Test
        @DisplayName("returns null when rule has pattern (not whole-tool)")
        void ruleHasPattern() {
            var patternRule = new PermissionEntry(
                    new PermissionRule("Bash", "git *"),
                    PermissionBehavior.ALLOW,
                    PermissionSource.APPLICATION);
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(patternRule), List.of());

            assertThat(ctx.wholeToolRule("Bash", PermissionBehavior.ALLOW))
                    .isNull();
        }

        @Test
        @DisplayName("returns null when rule applies to different tool")
        void wrongTool() {
            var bashRule = new PermissionEntry(
                    new PermissionRule("Bash", null),
                    PermissionBehavior.ALLOW,
                    PermissionSource.APPLICATION);
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(bashRule), List.of());

            assertThat(ctx.wholeToolRule("Edit", PermissionBehavior.ALLOW))
                    .isNull();
        }

        @Test
        @DisplayName("returns first matching rule among multiple")
        void firstMatchWins() {
            var denyRule = new PermissionEntry(
                    new PermissionRule("Bash", null),
                    PermissionBehavior.DENY,
                    PermissionSource.APPLICATION);
            var allowRule = new PermissionEntry(
                    new PermissionRule("Bash", null),
                    PermissionBehavior.ALLOW,
                    PermissionSource.APPLICATION);
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(denyRule, allowRule), List.of());

            assertThat(ctx.wholeToolRule("Bash", PermissionBehavior.DENY))
                    .isSameAs(denyRule);
            assertThat(ctx.wholeToolRule("Bash", PermissionBehavior.ALLOW))
                    .isSameAs(allowRule);
        }

        @Test
        @DisplayName("tool name match is case-insensitive via appliesTo")
        void caseInsensitive() {
            var bashRule = new PermissionEntry(
                    new PermissionRule("Bash", null),
                    PermissionBehavior.ALLOW,
                    PermissionSource.APPLICATION);
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(bashRule), List.of());

            // appliesTo is case-insensitive, so "bash" matches "Bash"
            assertThat(ctx.wholeToolRule("bash", PermissionBehavior.ALLOW))
                    .isSameAs(bashRule);
        }
    }
}
