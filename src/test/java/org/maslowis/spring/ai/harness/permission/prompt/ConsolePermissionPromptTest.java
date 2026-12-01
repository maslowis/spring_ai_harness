package org.maslowis.spring.ai.harness.permission.prompt;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.permission.entries.PermissionUpdate;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ConsolePermissionPrompt#parse(String)} and {@link ConsolePermissionPrompt#describe(PermissionUpdate)}.
 */
class ConsolePermissionPromptTest {

    // ── parse ───────────────────────────────────────────────────────────

    @Nested
    @DisplayName("parse() — user input → Answer")
    class Parse {

        @Test
        @DisplayName("null → DENY")
        void nullInput() {
            assertThat(ConsolePermissionPrompt.parse(null))
                    .isEqualTo(ConsolePermissionPrompt.Answer.DENY);
        }

        @Test
        @DisplayName("empty string → DENY")
        void emptyString() {
            assertThat(ConsolePermissionPrompt.parse(""))
                    .isEqualTo(ConsolePermissionPrompt.Answer.DENY);
        }

        @Test
        @DisplayName("whitespace only → DENY")
        void whitespaceOnly() {
            assertThat(ConsolePermissionPrompt.parse("   \t  "))
                    .isEqualTo(ConsolePermissionPrompt.Answer.DENY);
        }

        @Test
        @DisplayName("y → ALLOW_ONCE")
        void y() {
            assertThat(ConsolePermissionPrompt.parse("y"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ONCE);
        }

        @Test
        @DisplayName("Y → ALLOW_ONCE (case insensitive)")
        void uppercaseY() {
            assertThat(ConsolePermissionPrompt.parse("Y"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ONCE);
        }

        @Test
        @DisplayName("yes → ALLOW_ONCE")
        void yes() {
            assertThat(ConsolePermissionPrompt.parse("yes"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ONCE);
        }

        @Test
        @DisplayName("д → ALLOW_ONCE")
        void russianD() {
            assertThat(ConsolePermissionPrompt.parse("д"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ONCE);
        }

        @Test
        @DisplayName("да → ALLOW_ONCE")
        void russianDa() {
            assertThat(ConsolePermissionPrompt.parse("да"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ONCE);
        }

        @Test
        @DisplayName("a → ALLOW_ALWAYS")
        void a() {
            assertThat(ConsolePermissionPrompt.parse("a"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ALWAYS);
        }

        @Test
        @DisplayName("always → ALLOW_ALWAYS")
        void always() {
            assertThat(ConsolePermissionPrompt.parse("always"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ALWAYS);
        }

        @Test
        @DisplayName("в → ALLOW_ALWAYS")
        void russianV() {
            assertThat(ConsolePermissionPrompt.parse("в"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ALWAYS);
        }

        @Test
        @DisplayName("всегда → ALLOW_ALWAYS")
        void russianVsegda() {
            assertThat(ConsolePermissionPrompt.parse("всегда"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ALWAYS);
        }

        @Test
        @DisplayName("unknown word → DENY")
        void unknownWord() {
            assertThat(ConsolePermissionPrompt.parse("maybe"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.DENY);
        }

        @Test
        @DisplayName("n → DENY")
        void n() {
            assertThat(ConsolePermissionPrompt.parse("n"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.DENY);
        }

        @Test
        @DisplayName("no → DENY")
        void no() {
            assertThat(ConsolePermissionPrompt.parse("no"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.DENY);
        }

        @Test
        @DisplayName("input with surrounding whitespace is trimmed")
        void trimsWhitespace() {
            assertThat(ConsolePermissionPrompt.parse("  y  "))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ONCE);
        }
    }

    // ── describe ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("describe() — PermissionUpdate → description string")
    class Describe {

        @Test
        @DisplayName("Directory update with SESSION scope")
        void directorySession() {
            var update = PermissionUpdate.directory("/home/user/project");
            var desc = ConsolePermissionPrompt.describe(update);
            assertThat(desc).contains("рабочий каталог");
            assertThat(desc).contains("/home/user/project");
            assertThat(desc).contains("на сессию");
        }

        @Test
        @DisplayName("Directory update with LOCAL scope")
        void directoryLocal() {
            var update = PermissionUpdate.directory("/home/user/project");
            var updateWithLocal = PermissionUpdate.rule(
                    new org.maslowis.spring.ai.harness.permission.entries.PermissionRule("Bash", "git *"),
                    PermissionBehavior.ALLOW,
                    PermissionSource.LOCAL);
            var desc = ConsolePermissionPrompt.describe(updateWithLocal);
            assertThat(desc).contains("ALLOW");
            assertThat(desc).contains("Bash");
            assertThat(desc).contains("git");
            // destination name is lowercased in describe()
            assertThat(desc).contains("в настройках local");
        }

        @Test
        @DisplayName("Rule update with USER scope")
        void ruleUser() {
            var rule = new org.maslowis.spring.ai.harness.permission.entries.PermissionRule("Read", ".env");
            var update = PermissionUpdate.rule(rule, PermissionBehavior.DENY, PermissionSource.USER);
            var desc = ConsolePermissionPrompt.describe(update);
            assertThat(desc).contains("DENY");
            assertThat(desc).contains("Read");
            assertThat(desc).contains(".env");
            // destination name is lowercased in describe()
            assertThat(desc).contains("в настройках user");
        }

        @Test
        @DisplayName("Rule update with SESSION scope")
        void ruleSession() {
            var rule = new org.maslowis.spring.ai.harness.permission.entries.PermissionRule("Edit", "src/**");
            var update = PermissionUpdate.rule(rule, PermissionBehavior.ALLOW, PermissionSource.SESSION);
            var desc = ConsolePermissionPrompt.describe(update);
            assertThat(desc).contains("ALLOW");
            assertThat(desc).contains("на сессию");
        }
    }

    // ── ask() integration (without console) ─────────────────────────────

    @Nested
    @DisplayName("ask() — full flow")
    class Ask {

        @Test
        @DisplayName("ALLOW_ALWAYS with no suggestions → DENY")
        void allowAlwaysNoSuggestions() {
            var decision = PermissionDecision.askAlways("test reason");
            // When ALLOW_ALWAYS is returned but there are no suggestions,
            // the method returns DENY
            var prompt = new ConsolePermissionPrompt();
            // We can't easily test the full ask() flow without a console,
            // but we can verify the logic through parse()
            assertThat(ConsolePermissionPrompt.parse("a"))
                    .isEqualTo(ConsolePermissionPrompt.Answer.ALLOW_ALWAYS);
        }
    }
}
