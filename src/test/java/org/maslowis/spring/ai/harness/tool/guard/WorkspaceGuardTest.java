package org.maslowis.spring.ai.harness.tool.guard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.maslowis.spring.ai.harness.agent.AgentProperties;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkspaceGuardTest {

    @TempDir
    Path tempDir;

    @TempDir
    Path outsideDir;

    @Mock
    private AgentProperties agentProperties;

    private Path root;
    private WorkspaceGuard guard;

    @BeforeEach
    void setUp() {
        root = tempDir.toAbsolutePath().normalize();
        when(agentProperties.workspaceRoot()).thenReturn(root.toString());
        guard = new WorkspaceGuard(agentProperties);
    }

    // ---------- root() ----------

    @Test
    void root_isAbsoluteAndNormalized() {
        assertThat(guard.root())
                .isEqualTo(root)
                .isAbsolute()
                .isNormalized();
    }

    // ---------- resolve() ----------

    @Test
    void resolve_rejectsNull() {
        assertThatThrownBy(() -> guard.resolve(null))
                .isInstanceOf(WorkspaceViolationException.class)
                .hasMessageContaining("Path is empty");
    }

    @Test
    void resolve_rejectsBlankString() {
        assertThatThrownBy(() -> guard.resolve("   "))
                .isInstanceOf(WorkspaceViolationException.class)
                .hasMessageContaining("Path is empty");
    }

    @Test
    void resolve_rejectsEmptyString() {
        assertThatThrownBy(() -> guard.resolve(""))
                .isInstanceOf(WorkspaceViolationException.class)
                .hasMessageContaining("Path is empty");
    }

    @Test
    void resolve_expandsTilde() {
        String home = System.getProperty("user.home");
        Path resolved = guard.resolve("~/some/path");
        assertThat(resolved).isEqualTo(Path.of(home).resolve("some/path").normalize());
    }

    @Test
    void resolve_relativePathResolvesAgainstRoot() throws IOException {
        Path file = root.resolve("notes.txt");
        Files.writeString(file, "hello");
        assertThat(guard.resolve("notes.txt")).isEqualTo(file);
    }

    @Test
    void resolve_relativePathWithDotDotNormalizesButDoesNotReject() {
        // resolve() больше не проверяет границы workspace — только нормализует
        Path resolved = guard.resolve("../outsideDir/file.txt");
        assertThat(resolved).isEqualTo(tempDir.resolve("../outsideDir/file.txt").normalize());
    }

    @Test
    void resolve_absolutePathUsedAsIs() {
        Path absolute = outsideDir.resolve("file.txt");
        assertThat(guard.resolve(absolute.toString())).isEqualTo(absolute);
    }

    @Test
    void resolve_normalizesRedundantSegments() {
        Path expected = root.resolve("dir").resolve("file.txt");
        assertThat(guard.resolve("./dir/./sub/../file.txt")).isEqualTo(expected);
    }

    @Test
    void resolve_allowsNotYetExistingPath() {
        assertThat(guard.resolve("will-be-created.txt"))
                .isEqualTo(root.resolve("will-be-created.txt"));
    }

    // ---------- realPath() ----------

    @Test
    void realPath_returnsSamePathWhenNoSymlink() throws IOException {
        Path file = root.resolve("real.txt");
        Files.writeString(file, "data");
        assertThat(guard.realPath(file)).isEqualTo(file);
    }

    @Test
    void realPath_resolvesSymlinkToRealTarget() throws IOException {
        Path target = root.resolve("real.txt");
        Files.writeString(target, "data");
        Path link = root.resolve("link.txt");
        assumeSymlinkSupported(link, target);
        assertThat(guard.realPath(link)).isEqualTo(target);
    }

    @Test
    void realPath_resolvesSymlinkChain() throws IOException {
        Path target = root.resolve("real.txt");
        Files.writeString(target, "data");
        Path link1 = root.resolve("link1.txt");
        Path link2 = root.resolve("link2.txt");
        assumeSymlinkSupported(link1, target);
        assumeSymlinkSupported(link2, link1);
        assertThat(guard.realPath(link2)).isEqualTo(target);
    }

    @Test
    void realPath_throwsWhenSymlinkTargetDoesNotExist() throws IOException {
        Path brokenLink = root.resolve("broken-link.txt");
        Path brokenTarget = root.resolve("nonexistent-target.txt");
        assumeSymlinkSupported(brokenLink, brokenTarget);
        assertThatThrownBy(() -> guard.realPath(brokenLink))
                .isInstanceOf(WorkspaceViolationException.class);
    }

    // ---------- pathsForCheck() ----------

    @Test
    void pathsForCheck_returnsSinglePathWhenNoSymlink() throws IOException {
        Path file = root.resolve("real.txt");
        Files.writeString(file, "data");
        assertThat(guard.pathsForCheck(file)).containsExactly(file);
    }

    @Test
    void pathsForCheck_returnsPathAndRealWhenSymlink() throws IOException {
        Path target = root.resolve("real.txt");
        Files.writeString(target, "data");
        Path link = root.resolve("link.txt");
        assumeSymlinkSupported(link, target);
        assertThat(guard.pathsForCheck(link)).containsExactly(link, target);
    }

    // ---------- relativize() ----------

    @Test
    void relativize_returnsEmptyStringForRoot() {
        assertThat(guard.relativize(root)).isEmpty();
    }

    @Test
    void relativize_returnsRelativePathWithForwardSlashes() {
        Path nested = root.resolve("src").resolve("main").resolve("File.java");
        assertThat(guard.relativize(nested)).isEqualTo("src/main/File.java");
    }

    @Test
    void relativize_returnsPathAsIsWhenDifferentRoot() {
        // относительный путь: getRoot() == null, а у root — "/", условие срабатывает
        Path relative = Path.of("a").resolve("b.txt");
        assertThat(guard.relativize(relative)).isEqualTo("a/b.txt");
    }

    // ---------- helpers ----------

    private void assumeSymlinkSupported(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "Symlinks are not supported: " + e);
        }
    }
}
