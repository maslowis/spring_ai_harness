package org.maslowis.spring.ai.harness.tool;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ToolExecutorConfigurationTest {

    @Test
    void toMap_emptyList_returnsEmptyMap() {
        Map<String, LLMTool<?>> result = ToolExecutorConfiguration.toMap(List.of());

        assertThat(result).isEmpty();
    }

    @Test
    void toMap_singleTool_returnsMapWithOneEntry() {
        LLMTool<?> tool = mockTool("Read");

        Map<String, LLMTool<?>> result = ToolExecutorConfiguration.toMap(List.of(tool));

        assertThat(result).hasSize(1);
        assertThat(result).containsEntry("Read", tool);
    }

    @Test
    void toMap_multipleTools_returnsMapWithAllEntries() {
        LLMTool<?> readTool = mockTool("Read");
        LLMTool<?> editTool = mockTool("Edit");
        LLMTool<?> bashTool = mockTool("Bash");

        Map<String, LLMTool<?>> result = ToolExecutorConfiguration.toMap(List.of(readTool, editTool, bashTool));

        assertThat(result).hasSize(3);
        assertThat(result).containsEntry("Read", readTool);
        assertThat(result).containsEntry("Edit", editTool);
        assertThat(result).containsEntry("Bash", bashTool);
    }

    @Test
    void toMap_duplicateToolName_throwsIllegalStateException() {
        LLMTool<?> readTool1 = mockTool("Read");
        LLMTool<?> readTool2 = mockTool("Read");

        assertThatThrownBy(() -> ToolExecutorConfiguration.toMap(List.of(readTool1, readTool2)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("duplicates")
                .hasMessageContaining("Read");
    }

    @Test
    void toMap_preservesInsertionOrder() {
        LLMTool<?> readTool = mockTool("Read");
        LLMTool<?> editTool = mockTool("Edit");
        LLMTool<?> bashTool = mockTool("Bash");

        Map<String, LLMTool<?>> result = ToolExecutorConfiguration.toMap(List.of(readTool, editTool, bashTool));

        // LinkedHashMap preserves insertion order
        assertThat(result.keySet()).containsExactly("Read", "Edit", "Bash");
    }

    private LLMTool<?> mockTool(String name) {
        LLMTool<?> tool = org.mockito.Mockito.mock(LLMTool.class);
        org.mockito.Mockito.when(tool.name()).thenReturn(name);
        return tool;
    }
}
