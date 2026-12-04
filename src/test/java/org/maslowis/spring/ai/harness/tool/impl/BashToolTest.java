package org.maslowis.spring.ai.harness.tool.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class BashToolTest {

    @TempDir
    Path tempDir;

    @Mock
    private WorkspaceGuard workspaceGuard;

    private BashTool tool;

    @BeforeEach
    void setUp() {
        lenient().when(workspaceGuard.root()).thenReturn(tempDir.toAbsolutePath().normalize());
        tool = new BashTool(workspaceGuard);
    }

    @Test
    void name_isBash() {
        assertThat(tool.name()).isEqualTo("Bash");
    }

    @Test
    void isReadOnly_returnsFalse() {
        assertThat(tool.isReadOnly()).isFalse();
    }

    @Test
    void inputType_returnsInputRecord() {
        assertThat(tool.inputType()).isEqualTo(BashTool.Input.class);
    }

    @Test
    void call_emptyCommand_returnsError() {
        var result = tool.call(new BashTool.Input(null, null, null));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("Command is empty");
    }

    @Test
    void call_blankCommand_returnsError() {
        var result = tool.call(new BashTool.Input("   ", null, null));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("Command is empty");
    }

    @Test
    void call_timeoutOutOfRange_returnsError() {
        var result = tool.call(new BashTool.Input("echo test", null, 0));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("Timeout should be 1 - 600");
    }

    @Test
    void call_timeoutTooHigh_returnsError() {
        var result = tool.call(new BashTool.Input("echo test", null, 601));
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("Timeout should be 1 - 600");
    }

    @Test
    void call_successfulCommand_returnsOutput() throws IOException {
        var result = tool.call(new BashTool.Input("echo hello", null, null));
        assertThat(result.error()).isFalse();
        assertThat(result.content()).contains("hello");
    }

    @Test
    void call_commandWithNonZeroExitCode_returnsOutput() throws IOException {
        // shell command that exits with 1
        var result = tool.call(new BashTool.Input("exit 1", null, null));
        assertThat(result.error()).isFalse();
        assertThat(result.content()).contains("Exit code: 1");
    }

    @Test
    void call_timeoutExceeded_returnsError() {
        // Use a very short timeout with a command that takes time
        var result = tool.call(new BashTool.Input("sleep 2", null, 1));
        // On Linux, sleep 2 with timeout 1 should fail
        assertThat(result.error()).isTrue();
        assertThat(result.content()).contains("did not fit into");
    }

    @Test
    void call_outputTruncated_returnsHint() throws IOException {
        // Generate more than MAX_OUTPUT_CHARS (8000)
        var longCommand = "python3 -c \"print('x' * 10000)\"";
        var result = tool.call(new BashTool.Input(longCommand, null, null));
        // Output should be truncated
        if (result.error()) {
            // If python3 is not available, skip this test
            assertThat(result.content()).contains("не удалось запустить");
        } else {
            assertThat(result.content().length()).isLessThanOrEqualTo(BashTool.MAX_OUTPUT_CHARS + 100);
        }
    }

    @Test
    void call_emptyOutput_returnsHint() throws IOException {
        var result = tool.call(new BashTool.Input("true", null, null));
        assertThat(result.error()).isFalse();
        assertThat(result.content()).contains("(output is empty)");
    }
}
