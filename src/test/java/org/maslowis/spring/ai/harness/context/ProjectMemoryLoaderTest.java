package org.maslowis.spring.ai.harness.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.maslowis.spring.ai.harness.agent.AgentProperties;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectMemoryLoaderTest {

    @TempDir
    Path tempDir;

    @Mock
    private AgentProperties properties;

    private ProjectMemoryLoader loader;

    @BeforeEach
    void setUp() {
        when(properties.getWorkspaceRoot()).thenReturn(tempDir);
        loader = new ProjectMemoryLoader(properties);
    }

    @Test
    void load_nonExistentFile_returnsNull() {
        assertThat(loader.load()).isNull();
    }

    @Test
    void load_emptyFile_returnsNull() throws IOException {
        var file = tempDir.resolve("HARNESS.md");
        Files.writeString(file, "");

        assertThat(loader.load()).isNull();
    }

    @Test
    void load_fileWithContent_returnsContent() throws IOException {
        var file = tempDir.resolve("HARNESS.md");
        Files.writeString(file, "Some notes");

        assertThat(loader.load()).isEqualTo("Some notes");
    }

    @Test
    void load_longFile_truncatesAtMaxChars() throws IOException {
        var file = tempDir.resolve("HARNESS.md");
        var longContent = "x".repeat(ProjectMemoryLoader.MAX_CHARS + 100);
        Files.writeString(file, longContent);

        var result = loader.load();
        assertThat(result).startsWith("x".repeat(ProjectMemoryLoader.MAX_CHARS));
        assertThat(result).contains("... (lines is cut off)");
    }

    @Test
    void load_fileNotInRoot_returnsNull() throws IOException {
        var file = tempDir.resolve("other.md");
        Files.writeString(file, "content");
        when(properties.getWorkspaceRoot()).thenReturn(tempDir.resolve("sub"));

        assertThat(loader.load()).isNull();
    }
}
