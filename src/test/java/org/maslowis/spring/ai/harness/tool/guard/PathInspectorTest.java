package org.maslowis.spring.ai.harness.tool.guard;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;
import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link PathInspector#checkRead(WorkspaceGuard, String, LLMToolPermissionContext)}
 * and {@link PathInspector#checkWrite(WorkspaceGuard, String, LLMToolPermissionContext)}.
 */
class PathInspectorTest {

    private static final LLMToolPermissionContext EMPTY = LLMToolPermissionContext.empty();

    private WorkspaceGuard makeGuard(Path root) {
        WorkspaceGuard guard = mock(WorkspaceGuard.class);
        when(guard.root()).thenReturn(root);
        when(guard.resolve(anyString())).thenAnswer(inv -> {
            String p = inv.getArgument(0);
            return root.resolve(p).normalize();
        });
        when(guard.pathsForCheck(any(Path.class))).thenAnswer(inv -> {
            Path p = inv.getArgument(0);
            return List.of(p);
        });
        when(guard.realPath(any(Path.class))).thenAnswer(inv -> inv.getArgument(0));
        return guard;
    }

    private static LLMToolPermissionContext withRules(
            String tool, String pattern, PermissionBehavior behavior) {
        var entry = new org.maslowis.spring.ai.harness.permission.entries.PermissionEntry(
                new org.maslowis.spring.ai.harness.permission.entries.PermissionRule(tool, pattern),
                behavior,
                PermissionSource.APPLICATION);
        return new LLMToolPermissionContext(PermissionMode.DEFAULT, List.of(entry), List.of());
    }

    private static LLMToolPermissionContext withMode(PermissionMode mode) {
        return new LLMToolPermissionContext(mode, List.of(), List.of());
    }

    // Note: check() does NOT validate null/blank at the start — it delegates
    // to guard.resolve() which handles the path. Null/blank checks are done
    // at the tool level (ReadTool, WriteTool), not in PathInspector.

    // ── Network paths ───────────────────────────────────────────────────

    @Nested
    @DisplayName("Network paths")
    class NetworkPaths {

        @Test
        @DisplayName("UNC path \\\\server → askAlways")
        void uncBackslash() {
            var guard = makeGuard(Path.of("/tmp"));
            PermissionDecision d = PathInspector.checkRead(guard, "\\\\server\\share", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("UNC path //server → askAlways")
        void uncForwardSlash() {
            var guard = makeGuard(Path.of("/tmp"));
            PermissionDecision d = PathInspector.checkRead(guard, "//server/share", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }
    }

    // ── DENY / ASK rules ────────────────────────────────────────────────

    @Nested
    @DisplayName("DENY and ASK rules")
    class DenyAskRules {

        @Test
        @DisplayName("DENY rule → deny")
        void denyRule() {
            var ctx = withRules("Read", ".env", PermissionBehavior.DENY);
            var guard = makeGuard(Path.of("/tmp"));
            assertThat(PathInspector.checkRead(guard, ".env", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.DENY);
        }

        @Test
        @DisplayName("DENY rule follows symlinks")
        void denyFollowsSymlinks() {
            var ctx = withRules("Read", ".env", PermissionBehavior.DENY);
            var guard = mock(WorkspaceGuard.class);
            var realPath = Path.of("/tmp/.env");
            when(guard.root()).thenReturn(Path.of("/tmp"));
            when(guard.resolve(".env")).thenReturn(Path.of("/tmp/link/.env"));
            when(guard.pathsForCheck(Path.of("/tmp/link/.env")))
                    .thenReturn(List.of(Path.of("/tmp/link/.env"), realPath));
            when(guard.realPath(any())).thenAnswer(inv -> inv.getArgument(0));

            assertThat(PathInspector.checkRead(guard, ".env", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.DENY);
        }

        @Test
        @DisplayName("ASK rule → askAlways")
        void askRule() {
            var ctx = withRules("Edit", "src/secret/**", PermissionBehavior.ASK);
            var guard = makeGuard(Path.of("/tmp"));
            PermissionDecision d = PathInspector.checkWrite(guard, "src/secret/keys.txt", ctx);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }
    }

    // ── PROTECTED files and directories ─────────────────────────────────

    @Nested
    @DisplayName("Protected files and directories")
    class ProtectedPaths {

        @Test
        @DisplayName("writing .git/config → askAlways")
        void protectedGitConfig() {
            var guard = makeGuard(Path.of("/tmp"));
            PermissionDecision d = PathInspector.checkWrite(guard, ".git/config", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("writing .bashrc → askAlways")
        void protectedBashrc() {
            var guard = makeGuard(Path.of("/tmp"));
            PermissionDecision d = PathInspector.checkWrite(guard, ".bashrc", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("writing .envrc → askAlways")
        void protectedEnvrc() {
            var guard = makeGuard(Path.of("/tmp"));
            PermissionDecision d = PathInspector.checkWrite(guard, ".envrc", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("writing .idea/ → askAlways")
        void protectedIdeaDir() {
            var guard = makeGuard(Path.of("/tmp"));
            PermissionDecision d = PathInspector.checkWrite(guard, ".idea/misc.xml", EMPTY);
            assertThat(d.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(d.askAlways()).isTrue();
        }

        @Test
        @DisplayName("reading .git/config is not protected")
        void readProtectedIsNotProtected() {
            var guard = makeGuard(Path.of("/tmp"));
            var decision = PathInspector.checkRead(guard, ".git/config", EMPTY);
            // Read does NOT trigger isProtected — only write does
            assertThat(decision.behavior()).isNotEqualTo(PermissionBehavior.ASK);
        }
    }

    // ── ACCEPT_EDITS mode ───────────────────────────────────────────────

    @Nested
    @DisplayName("ACCEPT_EDITS mode")
    class AcceptEditsMode {

        @Test
        @DisplayName("write inside working dirs with ACCEPT_EDITS → allow")
        void acceptEditsWrite() {
            var ctx = withMode(PermissionMode.ACCEPT_EDITS);
            var guard = makeGuard(Path.of("/tmp"));
            assertThat(PathInspector.checkWrite(guard, "src/Main.java", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("write outside working dirs still asks")
        void acceptEditsOutsideStillAsks() {
            var ctx = withMode(PermissionMode.ACCEPT_EDITS);
            var guard = makeGuard(Path.of("/project"));
            var decision = PathInspector.checkWrite(guard, "/other/path/file.txt", ctx);
            // outside working dirs → ask (not allow)
            assertThat(decision.behavior()).isNotEqualTo(PermissionBehavior.ALLOW);
        }
    }

    // ── ALLOW rules ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("ALLOW rules")
    class AllowRules {

        @Test
        @DisplayName("ALLOW rule for Read → allow")
        void allowReadRule() {
            var ctx = withRules("Read", "src/**", PermissionBehavior.ALLOW);
            var guard = makeGuard(Path.of("/tmp"));
            assertThat(PathInspector.checkRead(guard, "src/Main.java", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("ALLOW rule for Edit → allow")
        void allowEditRule() {
            var ctx = withRules("Edit", "src/**", PermissionBehavior.ALLOW);
            var guard = makeGuard(Path.of("/tmp"));
            assertThat(PathInspector.checkWrite(guard, "src/Main.java", ctx))
                    .matches(d -> d.behavior() == PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("ALLOW does not follow symlinks")
        void allowDoesNotFollowSymlinks() {
            var ctx = withRules("Read", "link/**", PermissionBehavior.ALLOW);
            var guard = mock(WorkspaceGuard.class);
            when(guard.root()).thenReturn(Path.of("/tmp"));
            when(guard.resolve("link/file.txt")).thenReturn(Path.of("/tmp/link/file.txt"));
            when(guard.pathsForCheck(Path.of("/tmp/link/file.txt")))
                    .thenReturn(List.of(Path.of("/tmp/link/file.txt"), Path.of("/tmp/real/file.txt")));
            when(guard.realPath(any())).thenAnswer(inv -> inv.getArgument(0));

            // ALLOW checks only the direct path, not the symlink target
            var decision = PathInspector.checkRead(guard, "link/file.txt", ctx);
            // The pattern "link/**" matches "/tmp/link/file.txt" but the root is "/tmp"
            // so PermissionPathMatcher.matches(Path.of("/tmp"), Path.of("/tmp/link/file.txt"), "link/**")
            // should match
            assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ALLOW);
        }
    }

    // ── Default behavior ────────────────────────────────────────────────

    @Nested
    @DisplayName("Default behavior")
    class DefaultBehavior {

        @Test
        @DisplayName("read inside working dir → allow (default mode)")
        void readInsideWorkingDir() {
            var guard = makeGuard(Path.of("/tmp"));
            var decision = PathInspector.checkRead(guard, "src/Main.java", EMPTY);
            // In DEFAULT mode, read inside working dirs is allowed
            assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ALLOW);
        }

        @Test
        @DisplayName("write outside working dir → ask with path suggestion")
        void writeOutsideWorkingDir() {
            var guard = makeGuard(Path.of("/tmp"));
            var decision = PathInspector.checkWrite(guard, "/other/project/file.txt", EMPTY);
            assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(decision.suggestions()).isNotEmpty();
        }
    }
}
