package org.maslowis.spring.ai.harness.tool.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceViolationException;
import org.maslowis.spring.ai.harness.tool.context.LLMToolContext;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WriteToolTest {

    @TempDir
    Path tempDir;

    @Mock
    private WorkspaceGuard workspaceGuard;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private LLMToolContext context;

    private WriteTool tool;

    @BeforeEach
    void setUp() {
        tool = new WriteTool(workspaceGuard, context);

        lenient().when(workspaceGuard.resolve(anyString())).thenAnswer(inv ->
                tempDir.resolve((String) inv.getArgument(0)).normalize());
        lenient().when(context.fileStateCache().whyFileNotEditable(any())).thenReturn(null);
    }

    @Test
    void name_isWrite() {
        assertThat(tool.name()).isEqualTo("Write");
    }

    @Test
    void isReadOnly_returnsFalse() {
        assertThat(tool.isReadOnly()).isFalse();
    }

    @Test
    void inputType_returnsInputRecord() {
        assertThat(tool.inputType()).isEqualTo(WriteTool.Input.class);
    }

    @Test
    void call_nullInput_returnsError() {
        var result = tool.call(null);
        assertThat(result.error()).isTrue();
        assertThat(result.content()).isEqualTo("File path is empty");
    }

    @Test
    void call_blankPath_returnsError() {
        var result = tool.call(new WriteTool.Input("   ", "content"));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).isEqualTo("File path is empty");
    }

    @Test
    void call_nullContent_returnsError() {
        var result = tool.call(new WriteTool.Input("file.txt", null));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).isEqualTo("File content is null");
    }

    @Test
    void call_workspaceViolation_returnsError() {
        when(workspaceGuard.resolve("bad")).thenThrow(new WorkspaceViolationException("outside"));

        var result = tool.call(new WriteTool.Input("bad", "content"));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("Path parse error");
    }

    @Test
    void call_pathIsDirectory_returnsError() throws IOException {
        var dir = tempDir.resolve("folder");
        Files.createDirectory(dir);

        var result = tool.call(new WriteTool.Input("folder", "content"));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("it is folder");
    }

    @Test
    void call_fileNotEditable_returnsReason() throws IOException {
        var file = tempDir.resolve("locked.txt");
        Files.writeString(file, "old");
        when(context.fileStateCache().whyFileNotEditable(file))
                .thenReturn("File was not read");

        var result = tool.call(new WriteTool.Input("locked.txt", "new"));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).isEqualTo("File was not read");
        assertThat(Files.readString(file)).isEqualTo("old");
        verify(context.fileStateCache(), never()).save(any());
    }

    @Test
    void call_createsNewFile() throws IOException {
        var result = tool.call(new WriteTool.Input("new.txt", "hello"));
        assertThat(result.error()).isFalse();
        assertThat(result.content()).contains("saved");
        assertThat(Files.readString(tempDir.resolve("new.txt"))).isEqualTo("hello");
        verify(context.fileStateCache()).save(any());
    }

    @Test
    void call_overwritesExistingFile() throws IOException {
        var file = tempDir.resolve("existing.txt");
        Files.writeString(file, "old");

        var result = tool.call(new WriteTool.Input("existing.txt", "new"));
        assertThat(result.error()).isFalse();
        assertThat(Files.readString(file)).isEqualTo("new");
        verify(context.fileStateCache()).save(any());
    }

    @Test
    void call_reportsLineCount() throws IOException {
        var content = "line1\nline2\nline3\n";
        var result = tool.call(new WriteTool.Input("lines.txt", content));
        assertThat(result.error()).isFalse();
        assertThat(result.content()).contains("3");
    }

}

