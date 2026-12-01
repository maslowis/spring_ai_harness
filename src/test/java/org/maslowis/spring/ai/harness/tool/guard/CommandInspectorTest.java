package org.maslowis.spring.ai.harness.tool.guard;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CommandInspector#check(String, LLMToolPermissionContext)}.
 */
class CommandInspectorTest {

    private static final LLMToolPermissionContext EMPTY = LLMToolPermissionContext.empty();

    // ── Null / blank input ──────────────────────────────────────────────

    @Nested
    @DisplayName("Null and blank input")
    class NullAndBlankInput {

        @Test
        @DisplayName("null command → deny")
        void nullCommand() {
            assertThat(CommandInspector.check(null, EMPTY))
                    .isNotNull()
                    .matches(d -> d.behavior() == PermissionBehavior.DENY);
        }

        @Test
        @DisplayName("blank command → deny")
        void blankCommand() {
            assertThat(CommandInspector.check("   ", EMPTY))
                    .isNotNull()
                    .matches(d -> d.behavior() == PermissionBehavior.DENY);
        }
    }

    // ── READ_ONLY commands ──────────────────────────────────────────────

    @Nested
    @DisplayName("READ_ONLY commands")
    class ReadOnlyCommands {

        @Test
        @DisplayName("pwd is allowed")
        void pwd() {
            assertThat(CommandInspector.check("pwd", EMPTY))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("ls is allowed")
        void ls() {
            assertThat(CommandInspector.check("ls", EMPTY))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("git status --short is allowed")
        void gitStatusShort() {
            assertThat(CommandInspector.check("git status --short", EMPTY))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("git diff is allowed")
        void gitDiff() {
            assertThat(CommandInspector.check("git diff", EMPTY))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("unknown command → ask")
        void unknownCommand() {
            PermissionDecision decision = CommandInspector.check("echo hello", EMPTY);
            assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(decision.suggestions()).isNotEmpty();
        }
    }

    // ── DANGEROUS commands ──────────────────────────────────────────────

    @Nested
    @DisplayName("DANGEROUS commands")
    class DangerousCommands {

        @Test
        @DisplayName("rm -rf → askAlways")
        void rmRf() {
            PermissionDecision d = CommandInspector.check("rm -rf /tmp", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("git reset --hard → askAlways")
        void gitResetHard() {
            PermissionDecision d = CommandInspector.check("git reset --hard HEAD", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("kill -9 → askAlways")
        void kill9() {
            PermissionDecision d = CommandInspector.check("kill -9 1234", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("drop table → askAlways")
        void dropTable() {
            PermissionDecision d = CommandInspector.check("drop table users", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }
    }

    // ── UNPARSED_SYNTAX ─────────────────────────────────────────────────

    @Nested
    @DisplayName("Unparsed shell syntax")
    class UnparsedSyntax {

        @Test
        @DisplayName("pipe character → askAlways")
        void pipe() {
            PermissionDecision d = CommandInspector.check("ls | grep foo", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("semicolon → askAlways")
        void semicolon() {
            PermissionDecision d = CommandInspector.check("ls; rm -rf /", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("backtick → askAlways")
        void backtick() {
            PermissionDecision d = CommandInspector.check("echo `whoami`", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("dollar-paren → askAlways")
        void dollarParen() {
            PermissionDecision d = CommandInspector.check("echo $(date)", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("redirect → askAlways")
        void redirect() {
            PermissionDecision d = CommandInspector.check("echo hello > file.txt", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }
    }

    // ── Rule-based decisions ────────────────────────────────────────────

    @Nested
    @DisplayName("Rule-based decisions")
    class RuleBasedDecisions {

        private static LLMToolPermissionContext withRules(
                PermissionBehavior behavior, String... patterns) {
            var entries = List.of(
                    new org.maslowis.spring.ai.harness.permission.entries.PermissionEntry(
                            new org.maslowis.spring.ai.harness.permission.entries.PermissionRule("Bash", patterns[0]),
                            behavior,
                            org.maslowis.spring.ai.harness.permission.entries.PermissionSource.APPLICATION)
            );
            return new LLMToolPermissionContext(PermissionMode.DEFAULT, entries, List.of());
        }

        @Test
        @DisplayName("exact ALLOW rule → allow")
        void exactAllowRule() {
            var ctx = withRules(PermissionBehavior.ALLOW, "git status");
            assertThat(CommandInspector.check("git status", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("prefix pattern with * matches")
        void prefixPatternWithStar() {
            var ctx = withRules(PermissionBehavior.ALLOW, "git status*");
            assertThat(CommandInspector.check("git status --short", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("DENY rule overrides ALLOW")
        void denyOverridesAllow() {
            var entries = List.of(
                    new org.maslowis.spring.ai.harness.permission.entries.PermissionEntry(
                            new org.maslowis.spring.ai.harness.permission.entries.PermissionRule("Bash", "git status*"),
                            PermissionBehavior.ALLOW,
                            org.maslowis.spring.ai.harness.permission.entries.PermissionSource.APPLICATION),
                    new org.maslowis.spring.ai.harness.permission.entries.PermissionEntry(
                            new org.maslowis.spring.ai.harness.permission.entries.PermissionRule("Bash", "git status --short"),
                            PermissionBehavior.DENY,
                            org.maslowis.spring.ai.harness.permission.entries.PermissionSource.APPLICATION)
            );
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, entries, List.of());
            assertThat(CommandInspector.check("git status --short", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.DENY);
        }

        @Test
        @DisplayName("ASK rule → askAlways")
        void askRule() {
            var ctx = withRules(PermissionBehavior.ASK, "rm *");
            PermissionDecision d = CommandInspector.check("rm file.txt", ctx);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("wildcard * in command prevents remembering")
        void wildcardPreventsRemembering() {
            var decision = CommandInspector.check("ls *", EMPTY);
            assertThat(decision.suggestions()).isEmpty();
        }
    }

    // ── Command chains (&&) ─────────────────────────────────────────────

    @Nested
    @DisplayName("Command chains (&&)")
    class CommandChains {

        @Test
        @DisplayName("chain with dangerous command → askAlways")
        void chainWithDangerous() {
            // rm -rf is dangerous, so the chain returns askAlways for that part
            PermissionDecision d = CommandInspector.check("pwd && rm -rf /", LLMToolPermissionContext.empty());
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("all parts allowed → allow")
        void allPartsAllowed() {
            var ctx = LLMToolPermissionContext.empty();
            assertThat(CommandInspector.check("pwd && ls", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("chain with deny rule → deny")
        void chainWithDenyRule() {
            var entries = List.of(
                    new org.maslowis.spring.ai.harness.permission.entries.PermissionEntry(
                            new org.maslowis.spring.ai.harness.permission.entries.PermissionRule("Bash", "rm *"),
                            PermissionBehavior.DENY,
                            org.maslowis.spring.ai.harness.permission.entries.PermissionSource.APPLICATION)
            );
            var ctx = new LLMToolPermissionContext(PermissionMode.DEFAULT, entries, List.of());
            assertThat(CommandInspector.check("pwd && rm file.txt", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.DENY);
        }
    }
}
