package org.maslowis.spring.ai.harness.permission.collector;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for protected static methods of {@link PermissionCollector} via reflection.
 */
class PermissionCollectorTest {

    private static final Method STRINGS_METHOD;
    private static final Method READ_METHOD;

    static {
        try {
            STRINGS_METHOD = PermissionCollector.class.getDeclaredMethod("strings", Object.class);
            STRINGS_METHOD.setAccessible(true);
            READ_METHOD = PermissionCollector.class.getDeclaredMethod("read", Path.class);
            READ_METHOD.setAccessible(true);
        } catch (NoSuchMethodException e) {
            throw new RuntimeException("Failed to access PermissionCollector methods", e);
        }
    }

    @TempDir
    Path tempDir;

    // ── strings() ───────────────────────────────────────────────────────

    @Nested
    @DisplayName("strings()")
    class Strings {

        @Test
        @DisplayName("null → empty list")
        void nullValue() throws Exception {
            assertThat((List<String>) STRINGS_METHOD.invoke(null, (Object) null)).isEmpty();
        }

        @Test
        @DisplayName("empty list → empty list")
        void emptyList() throws Exception {
            assertThat((List<String>) STRINGS_METHOD.invoke(null, List.of())).isEmpty();
        }

        @Test
        @DisplayName("list of objects → list of strings")
        void objectList() throws Exception {
            var input = List.of("allow", "deny", "ask");
            assertThat((List<String>) STRINGS_METHOD.invoke(null, input))
                    .containsExactly("allow", "deny", "ask");
        }

        @Test
        @DisplayName("non-list value → IllegalArgumentException")
        void nonListValue() throws Exception {
            assertThatThrownBy(() -> STRINGS_METHOD.invoke(null, "just a string"))
                    .isInstanceOf(Exception.class)
                    .satisfies(t -> {
                        var cause = t.getCause();
                        assertThat(cause).isInstanceOf(IllegalArgumentException.class);
                        assertThat(cause.getMessage()).contains("ожидался список правил");
                    });
        }

        @Test
        @DisplayName("integer value → IllegalArgumentException")
        void integerValue() throws Exception {
            assertThatThrownBy(() -> STRINGS_METHOD.invoke(null, 42))
                    .isInstanceOf(Exception.class)
                    .satisfies(t -> {
                        var cause = t.getCause();
                        assertThat(cause).isInstanceOf(IllegalArgumentException.class);
                        assertThat(cause.getMessage()).contains("ожидался список правил");
                    });
        }
    }

    // ── read() ──────────────────────────────────────────────────────────

    @Nested
    @DisplayName("read()")
    class Read {

        @Test
        @DisplayName("non-existent file → empty map")
        void nonExistentFile() throws Exception {
            var result = (Map<String, Object>) READ_METHOD.invoke(null, Path.of("/non/existent/file.yaml"));
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("empty file → empty map")
        void emptyFile() throws IOException, Exception {
            var file = tempDir.resolve("empty.yaml");
            Files.writeString(file, "");
            var result = (Map<String, Object>) READ_METHOD.invoke(null, file);
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("valid YAML map → parsed map")
        void validYamlMap() throws IOException, Exception {
            var yaml = """
                    allow:
                      - Bash(git *)
                      - Read(src/**)
                    deny:
                      - Read(.env)
                    mode: DEFAULT
                    """;
            var file = tempDir.resolve("valid.yaml");
            Files.writeString(file, yaml);
            var result = (Map<String, Object>) READ_METHOD.invoke(null, file);

            assertThat(result).isNotEmpty();
            assertThat(result).containsKey("allow");
            assertThat(result).containsKey("deny");
            assertThat(result).containsKey("mode");

            var allow = result.get("allow");
            assertThat(allow).isInstanceOf(List.class);
            @SuppressWarnings("unchecked")
            var allowList = (List<String>) allow;
            assertThat(allowList).contains("Bash(git *)", "Read(src/**)");
        }

        @Test
        @DisplayName("YAML with single string → IllegalArgumentException")
        void yamlStringNotMap() throws IOException, Exception {
            var file = tempDir.resolve("string.yaml");
            Files.writeString(file, "just a string\n");
            assertThatThrownBy(() -> READ_METHOD.invoke(null, file))
                    .isInstanceOf(Exception.class)
                    .satisfies(t -> {
                        var cause = t.getCause();
                        assertThat(cause).isInstanceOf(IllegalArgumentException.class);
                        assertThat(cause.getMessage()).contains("настройки должны быть YAML-объектом");
                    });
        }

        @Test
        @DisplayName("YAML with list → IllegalArgumentException")
        void yamlListNotMap() throws IOException, Exception {
            var file = tempDir.resolve("list.yaml");
            Files.writeString(file, "- item1\n- item2\n");
            assertThatThrownBy(() -> READ_METHOD.invoke(null, file))
                    .isInstanceOf(Exception.class)
                    .satisfies(t -> {
                        var cause = t.getCause();
                        assertThat(cause).isInstanceOf(IllegalArgumentException.class);
                        assertThat(cause.getMessage()).contains("настройки должны быть YAML-объектом");
                    });
        }

        @Test
        @DisplayName("YAML with nested structures preserves them")
        void nestedYaml() throws IOException, Exception {
            var yaml = """
                    allow:
                      - Bash(git *)
                    additional-directories:
                      - /opt/project
                    """;
            var file = tempDir.resolve("nested.yaml");
            Files.writeString(file, yaml);
            var result = (Map<String, Object>) READ_METHOD.invoke(null, file);

            assertThat(result).containsKey("additional-directories");
            var dirs = result.get("additional-directories");
            assertThat(dirs).isInstanceOf(List.class);
            @SuppressWarnings("unchecked")
            var dirsList = (List<String>) dirs;
            assertThat(dirsList).contains("/opt/project");
        }
    }
}
