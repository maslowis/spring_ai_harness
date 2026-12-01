package org.maslowis.spring.ai.harness.tool;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class IgnoredFilesTest {

    @Test
    void notContains_returnsTrueForNormalPath() {
        Path root = Path.of("/project");
        Path candidate = root.resolve("src").resolve("Main.java");
        assertThat(IgnoredFiles.notContains(root, candidate)).isTrue();
    }

    @Test
    void notContains_returnsFalseWhenGitInPath() {
        Path root = Path.of("/project");
        Path candidate = root.resolve(".git").resolve("config");
        assertThat(IgnoredFiles.notContains(root, candidate)).isFalse();
    }

    @Test
    void notContains_returnsFalseWhenBuildInNestedPath() {
        Path root = Path.of("/project");
        Path candidate = root.resolve("src").resolve("build").resolve("out.class");
        assertThat(IgnoredFiles.notContains(root, candidate)).isFalse();
    }

    @Test
    void notContains_returnsFalseForNodeModules() {
        Path root = Path.of("/project");
        Path candidate = root.resolve("node_modules").resolve("pkg").resolve("index.js");
        assertThat(IgnoredFiles.notContains(root, candidate)).isFalse();
    }

    @Test
    void notContains_returnsFalseForDeepNestedIgnoredDir() {
        Path root = Path.of("/project");
        Path candidate = root.resolve("a").resolve("b").resolve(".vscode").resolve("c.json");
        assertThat(IgnoredFiles.notContains(root, candidate)).isFalse();
    }

    @Test
    void notContains_returnsTrueForPathNotContainingIgnoredDirs() {
        Path root = Path.of("/project");
        Path candidate = root.resolve("a").resolve("b").resolve("c.txt");
        assertThat(IgnoredFiles.notContains(root, candidate)).isTrue();
    }
}
