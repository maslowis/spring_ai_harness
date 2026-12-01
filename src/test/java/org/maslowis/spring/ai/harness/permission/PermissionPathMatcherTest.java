package org.maslowis.spring.ai.harness.permission;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionPathMatcherTest {

    private final Path root = Path.of("/project");

    @Test
    void matches_simpleGlob() {
        assertThat(PermissionPathMatcher.matches(root, root.resolve("src"), "src")).isTrue();
        assertThat(PermissionPathMatcher.matches(root, root.resolve("lib"), "src")).isFalse();
    }

    @Test
    void matches_globWithStar() {
        assertThat(PermissionPathMatcher.matches(root, root.resolve("src/Main.java"), "src/*.java")).isTrue();
        assertThat(PermissionPathMatcher.matches(root, root.resolve("src/main/Main.java"), "src/*.java")).isFalse();
    }

    @Test
    void matches_doubleStarPrefix() {
        assertThat(PermissionPathMatcher.matches(root, root.resolve("src/Main.java"), "**/*.java")).isTrue();
        assertThat(PermissionPathMatcher.matches(root, root.resolve("a/b/c.java"), "**/*.java")).isTrue();
    }

    @Test
    void matches_globWithTrailingSlash() {
        // src/** matches anything inside src, not src itself
        assertThat(PermissionPathMatcher.matches(root, root.resolve("src").resolve("Main.java"), "src/**")).isTrue();
        assertThat(PermissionPathMatcher.matches(root, root.resolve("lib"), "src/**")).isFalse();
    }

    @Test
    void matches_questionMark() {
        assertThat(PermissionPathMatcher.matches(root, root.resolve("a.java"), "?.java")).isTrue();
        assertThat(PermissionPathMatcher.matches(root, root.resolve("ab.java"), "?.java")).isFalse();
    }
}
