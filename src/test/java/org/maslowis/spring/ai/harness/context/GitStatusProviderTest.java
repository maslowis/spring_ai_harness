package org.maslowis.spring.ai.harness.context;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.maslowis.spring.ai.harness.agent.AgentProperties;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GitStatusProvider#describe()}.
 * Uses a real temporary Git repository for integration-like testing.
 */
class GitStatusProviderTest {

    @TempDir
    Path tempDir;

    private GitStatusProvider createProvider(Path workspaceRoot) {
        var properties = new AgentProperties(20, workspaceRoot.toString(), false);
        return new GitStatusProvider(properties);
    }

    // ── Non-git directory ───────────────────────────────────────────────

    @Nested
    @DisplayName("Non-git directory")
    class NonGitDirectory {

        @Test
        @DisplayName("returns null when .git directory doesn't exist")
        void noGitDirectory() {
            var workspace = tempDir.resolve("no-git");
            assertThat(Files.exists(workspace)).isFalse();

            var provider = createProvider(workspace);
            assertThat(provider.describe()).isNull();
        }
    }

    // ── Git repository ──────────────────────────────────────────────────

    @Nested
    @DisplayName("Git repository")
    class GitRepository {

        @Test
        @DisplayName("returns null when git command fails")
        void gitCommandFails() throws Exception {
            var workspace = tempDir.resolve("git-repo");
            Files.createDirectories(workspace);
            Files.createDirectories(workspace.resolve(".git"));

            var provider = createProvider(workspace);
            // .git exists but no git command → describe() returns null
            assertThat(provider.describe()).isNull();
        }

        @Test
        @DisplayName("includes branch name when git is available")
        void includesBranchName() throws Exception {
            var workspace = tempDir.resolve("git-repo");
            Files.createDirectories(workspace);

            // Initialize a real git repo
            Process init = new ProcessBuilder("git", "init")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            init.waitFor();

            // Create a file and commit to have a valid repo
            var testFile = workspace.resolve("test.txt");
            Files.writeString(testFile, "hello");

            Process add = new ProcessBuilder("git", "add", "test.txt")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            add.waitFor();

            Process commit = new ProcessBuilder("git", "commit", "-m", "initial")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            commit.waitFor();

            var provider = createProvider(workspace);
            var result = provider.describe();

            assertThat(result).isNotNull();
            assertThat(result).contains("Current branch:");
            assertThat(result).contains("This is the repository state at the start of the conversation");
        }

        @Test
        @DisplayName("includes modified files section")
        void includesModifiedFiles() throws Exception {
            var workspace = tempDir.resolve("git-repo-modified");
            Files.createDirectories(workspace);

            Process init = new ProcessBuilder("git", "init")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            init.waitFor();

            var testFile = workspace.resolve("test.txt");
            Files.writeString(testFile, "hello");

            Process add = new ProcessBuilder("git", "add", "test.txt")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            add.waitFor();

            Process commit = new ProcessBuilder("git", "commit", "-m", "initial")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            commit.waitFor();

            // Modify the file
            Files.writeString(testFile, "modified content");

            var provider = createProvider(workspace);
            var result = provider.describe();

            assertThat(result).isNotNull();
            assertThat(result).contains("Modified files:");
        }

        @Test
        @DisplayName("includes last commits when available")
        void includesLastCommits() throws Exception {
            var workspace = tempDir.resolve("git-repo-commits");
            Files.createDirectories(workspace);

            Process init = new ProcessBuilder("git", "init")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            init.waitFor();

            var testFile = workspace.resolve("test.txt");
            Files.writeString(testFile, "hello");

            Process add = new ProcessBuilder("git", "add", "test.txt")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            add.waitFor();

            Process commit = new ProcessBuilder("git", "commit", "-m", "initial commit")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            commit.waitFor();

            var provider = createProvider(workspace);
            var result = provider.describe();

            assertThat(result).isNotNull();
            assertThat(result).contains("Recent commits:");
            assertThat(result).contains("initial commit");
        }
    }

    // ── truncate ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("truncate() — via MAX_STATUS_CHARS")
    class Truncate {

        @Test
        @DisplayName("status longer than 2000 chars is truncated")
        void longStatusTruncated() throws Exception {
            var workspace = tempDir.resolve("git-repo-truncate");
            Files.createDirectories(workspace);

            Process init = new ProcessBuilder("git", "init")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            init.waitFor();

            // Create and commit an initial file so git has a valid branch
            var initialFile = workspace.resolve("initial.txt");
            Files.writeString(initialFile, "initial");
            Process add = new ProcessBuilder("git", "add", "initial.txt")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            add.waitFor();
            Process commit = new ProcessBuilder("git", "commit", "-m", "initial")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            commit.waitFor();

            // Create many files to generate long git status (>2000 chars)
            for (int i = 0; i < 200; i++) {
                var f = workspace.resolve("file-" + i + ".txt");
                Files.writeString(f, "content".repeat(100));
                Process gitAdd = new ProcessBuilder("git", "add", f.getFileName().toString())
                        .directory(workspace.toFile())
                        .redirectErrorStream(true)
                        .start();
                gitAdd.waitFor();
            }

            var provider = createProvider(workspace);
            var result = provider.describe();

            assertThat(result).isNotNull();
            // The truncated status should contain the cutoff marker
            assertThat(result).contains("lines is cut off");
        }

        @Test
        @DisplayName("no changes shows '(no changes)'")
        void noChanges() throws Exception {
            var workspace = tempDir.resolve("git-repo-clean");
            Files.createDirectories(workspace);

            Process init = new ProcessBuilder("git", "init")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            init.waitFor();

            // Create and commit a file so git has a valid branch
            var testFile = workspace.resolve("test.txt");
            Files.writeString(testFile, "hello");
            Process add = new ProcessBuilder("git", "add", "test.txt")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            add.waitFor();
            Process commit = new ProcessBuilder("git", "commit", "-m", "initial")
                    .directory(workspace.toFile())
                    .redirectErrorStream(true)
                    .start();
            commit.waitFor();

            var provider = createProvider(workspace);
            var result = provider.describe();

            assertThat(result).isNotNull();
            assertThat(result).contains("(no changes)");
        }
    }
}
