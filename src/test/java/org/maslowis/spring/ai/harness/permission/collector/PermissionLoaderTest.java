package org.maslowis.spring.ai.harness.permission.collector;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.maslowis.spring.ai.harness.permission.PermissionProperties;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.permission.entries.PermissionEntry;
import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;

import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PermissionLoaderTest {

    @TempDir
    Path tempDir;

    private PermissionLoader createLoader(Map<PermissionSource, Path> files) throws Exception {
        PermissionProperties properties = mock(PermissionProperties.class);
        when(properties.mode()).thenReturn(PermissionMode.DEFAULT);
        when(properties.allow()).thenReturn(List.of("Read(src/main)"));
        when(properties.deny()).thenReturn(List.of("Read(.env)"));
        when(properties.ask()).thenReturn(List.of("Edit(config/**)"));
        when(properties.additionalDirectories()).thenReturn(List.of("lib"));

        WorkspaceGuard guard = mock(WorkspaceGuard.class);
        when(guard.root()).thenReturn(tempDir);
        when(guard.resolve("lib")).thenReturn(tempDir.resolve("lib"));

        Constructor<PermissionLoader> ctor = PermissionLoader.class.getDeclaredConstructor(
                PermissionProperties.class, WorkspaceGuard.class);
        ctor.setAccessible(true);
        PermissionLoader loader = ctor.newInstance(properties, guard);

        // Map.copyOf не принимает null — устанавливаем LinkedHashMap напрямую
        Map<PermissionSource, Path> filesCopy = new LinkedHashMap<>(files);
        java.lang.reflect.Field filesField = PermissionCollector.class.getDeclaredField("files");
        filesField.setAccessible(true);
        filesField.set(loader, filesCopy);

        return loader;
    }

    private Map<PermissionSource, Path> nullFiles() {
        Map<PermissionSource, Path> map = new LinkedHashMap<>();
        map.put(PermissionSource.USER, null);
        map.put(PermissionSource.PROJECT, null);
        map.put(PermissionSource.LOCAL, null);
        return map;
    }

    private Map<PermissionSource, Path> filesWith(PermissionSource source, Path path) {
        Map<PermissionSource, Path> map = new LinkedHashMap<>();
        map.put(PermissionSource.USER, null);
        map.put(PermissionSource.PROJECT, null);
        map.put(PermissionSource.LOCAL, null);
        map.put(source, path);
        return map;
    }

    @Nested
    @DisplayName("load() - application.yaml rules")
    class ApplicationRules {

        @Test
        @DisplayName("loads allow, deny, ask rules from application properties")
        void loadsApplicationRules() throws Exception {
            PermissionLoader loader = createLoader(nullFiles());

            LLMToolPermissionContext context = loader.load();

            assertThat(context.mode()).isEqualTo(PermissionMode.DEFAULT);
            List<PermissionEntry> rules = context.ruleEntries();
            assertThat(rules).hasSize(3);

            assertThat(rules.get(0).behavior()).isEqualTo(PermissionBehavior.ALLOW);
            assertThat(rules.get(0).source()).isEqualTo(PermissionSource.APPLICATION);
            assertThat(rules.get(0).rule().toolName()).isEqualTo("Read");

            assertThat(rules.get(1).behavior()).isEqualTo(PermissionBehavior.DENY);
            assertThat(rules.get(1).source()).isEqualTo(PermissionSource.APPLICATION);

            assertThat(rules.get(2).behavior()).isEqualTo(PermissionBehavior.ASK);
            assertThat(rules.get(2).source()).isEqualTo(PermissionSource.APPLICATION);
        }

        @Test
        @DisplayName("empty application rules produces no rules from application")
        void emptyApplicationRules() throws Exception {
            PermissionProperties properties = mock(PermissionProperties.class);
            when(properties.mode()).thenReturn(PermissionMode.DEFAULT);
            when(properties.allow()).thenReturn(List.of());
            when(properties.deny()).thenReturn(List.of());
            when(properties.ask()).thenReturn(List.of());
            when(properties.additionalDirectories()).thenReturn(List.of());

            WorkspaceGuard guard = mock(WorkspaceGuard.class);
            when(guard.root()).thenReturn(tempDir);

            Constructor<PermissionLoader> ctor = PermissionLoader.class.getDeclaredConstructor(
                    PermissionProperties.class, WorkspaceGuard.class);
            ctor.setAccessible(true);
            PermissionLoader loader = ctor.newInstance(properties, guard);

            java.lang.reflect.Field filesField = PermissionCollector.class.getDeclaredField("files");
            filesField.setAccessible(true);
            filesField.set(loader, nullFiles());

            LLMToolPermissionContext context = loader.load();

            assertThat(context.ruleEntries()).isEmpty();
            assertThat(context.mode()).isEqualTo(PermissionMode.DEFAULT);
        }
    }

    @Nested
    @DisplayName("load() - YAML file sources")
    class YamlSources {

        @Test
        @DisplayName("loads rules from user permissions.yaml")
        void loadsUserRules() throws Exception {
            Path userFile = tempDir.resolve(".harness/permissions.yaml");
            Files.createDirectories(userFile.getParent());
            Files.writeString(userFile, "allow:\n  - Bash(git status)\ndeny:\n  - Bash(rm -rf)\n");

            PermissionLoader loader = createLoader(filesWith(PermissionSource.USER, userFile));

            LLMToolPermissionContext context = loader.load();

            List<PermissionEntry> rules = context.ruleEntries();
            // 3 from application + 2 from user = 5
            assertThat(rules).hasSize(5);

            List<PermissionEntry> userRules = rules.stream()
                    .filter(r -> r.source() == PermissionSource.USER)
                    .toList();
            assertThat(userRules).hasSize(2);
            assertThat(userRules.get(0).behavior()).isEqualTo(PermissionBehavior.ALLOW);
            assertThat(userRules.get(1).behavior()).isEqualTo(PermissionBehavior.DENY);
        }

        @Test
        @DisplayName("loads rules from project permissions.yaml")
        void loadsProjectRules() throws Exception {
            Path projectFile = tempDir.resolve(".harness/permissions.yaml");
            Files.createDirectories(projectFile.getParent());
            Files.writeString(projectFile, "ask:\n  - Edit(project/**)\n");

            PermissionLoader loader = createLoader(filesWith(PermissionSource.PROJECT, projectFile));

            LLMToolPermissionContext context = loader.load();

            List<PermissionEntry> projectRules = context.ruleEntries().stream()
                    .filter(r -> r.source() == PermissionSource.PROJECT)
                    .toList();
            assertThat(projectRules).hasSize(1);
            assertThat(projectRules.get(0).behavior()).isEqualTo(PermissionBehavior.ASK);
        }

        @Test
        @DisplayName("skips null source files")
        void skipsNullFiles() throws Exception {
            PermissionLoader loader = createLoader(nullFiles());

            LLMToolPermissionContext context = loader.load();

            assertThat(context.ruleEntries().stream()
                    .anyMatch(r -> r.source() == PermissionSource.USER))
                    .isFalse();
            assertThat(context.ruleEntries().stream()
                    .anyMatch(r -> r.source() == PermissionSource.PROJECT))
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("load() - mode override")
    class ModeOverride {

        @Test
        @DisplayName("YAML mode overrides application default")
        void modeOverride() throws Exception {
            Path projectFile = tempDir.resolve(".harness/permissions.yaml");
            Files.createDirectories(projectFile.getParent());
            Files.writeString(projectFile, "mode: ACCEPT_EDITS\nallow:\n  - Edit(src/**)\n");

            PermissionLoader loader = createLoader(filesWith(PermissionSource.PROJECT, projectFile));

            LLMToolPermissionContext context = loader.load();

            assertThat(context.mode()).isEqualTo(PermissionMode.ACCEPT_EDITS);
        }

        @Test
        @DisplayName("YAML without mode keeps application default")
        void keepsDefaultMode() throws Exception {
            Path userFile = tempDir.resolve(".harness/permissions.yaml");
            Files.createDirectories(userFile.getParent());
            Files.writeString(userFile, "allow:\n  - Read(**)\n");

            PermissionLoader loader = createLoader(filesWith(PermissionSource.USER, userFile));

            LLMToolPermissionContext context = loader.load();

            assertThat(context.mode()).isEqualTo(PermissionMode.DEFAULT);
        }

        @Test
        @DisplayName("rules without mode do not change mode")
        void rulesOnlyNoModeChange() throws Exception {
            Path localFile = tempDir.resolve(".harness/permissions.local.yaml");
            Files.createDirectories(localFile.getParent());
            Files.writeString(localFile, "deny:\n  - Bash(rm -rf)\nask:\n  - Edit(config/**)\n");

            PermissionLoader loader = createLoader(filesWith(PermissionSource.LOCAL, localFile));

            LLMToolPermissionContext context = loader.load();

            assertThat(context.mode()).isEqualTo(PermissionMode.DEFAULT);
            assertThat(context.ruleEntries().stream()
                    .filter(r -> r.source() == PermissionSource.LOCAL))
                    .hasSize(2);
        }
    }

    @Nested
    @DisplayName("load() - additional directories")
    class AdditionalDirectories {

        @Test
        @DisplayName("collects directories from application properties")
        void applicationDirectories() throws Exception {
            PermissionLoader loader = createLoader(nullFiles());

            LLMToolPermissionContext context = loader.load();

            assertThat(context.additionalWorkingDirectories()).hasSize(1);
            assertThat(context.additionalWorkingDirectories().getFirst()).isEqualTo(tempDir.resolve("lib"));
        }

        @Test
        @DisplayName("collects directories from YAML sources")
        void yamlDirectories() throws Exception {
            Path userFile = tempDir.resolve(".harness/permissions.yaml");
            Files.createDirectories(userFile.getParent());
            Files.writeString(userFile, "allow:\n  - Bash(git *)\nadditional-directories:\n  - /opt/project\n");

            WorkspaceGuard guard = mock(WorkspaceGuard.class);
            when(guard.root()).thenReturn(tempDir);
            when(guard.resolve("/opt/project")).thenReturn(Path.of("/opt/project"));
            when(guard.resolve("app/lib")).thenReturn(tempDir.resolve("app/lib"));

            PermissionProperties properties = mock(PermissionProperties.class);
            when(properties.mode()).thenReturn(PermissionMode.DEFAULT);
            when(properties.allow()).thenReturn(List.of());
            when(properties.deny()).thenReturn(List.of());
            when(properties.ask()).thenReturn(List.of());
            when(properties.additionalDirectories()).thenReturn(List.of("app/lib"));

            Constructor<PermissionLoader> ctor = PermissionLoader.class.getDeclaredConstructor(
                    PermissionProperties.class, WorkspaceGuard.class);
            ctor.setAccessible(true);
            PermissionLoader loader = ctor.newInstance(properties, guard);

            Map<PermissionSource, Path> yamlFiles = new LinkedHashMap<>();
            yamlFiles.put(PermissionSource.USER, userFile);
            yamlFiles.put(PermissionSource.PROJECT, null);
            yamlFiles.put(PermissionSource.LOCAL, null);
            java.lang.reflect.Field filesField = PermissionCollector.class.getDeclaredField("files");
            filesField.setAccessible(true);
            filesField.set(loader, yamlFiles);

            LLMToolPermissionContext context = loader.load();

            assertThat(context.additionalWorkingDirectories()).hasSize(2);
        }
    }

    @Nested
    @DisplayName("load() - merging multiple sources")
    class MergingSources {

        @Test
        @DisplayName("merges rules from all three YAML sources")
        void mergesAllSources() throws Exception {
            Path userFile = tempDir.resolve(".harness/permissions.yaml");
            Files.createDirectories(userFile.getParent());
            Files.writeString(userFile, "allow:\n  - Bash(git *)\n");

            Path projectFile = tempDir.resolve(".harness/permissions.yaml");
            Files.writeString(projectFile, "deny:\n  - Bash(rm -rf)\n");

            Path localFile = tempDir.resolve(".harness/permissions.local.yaml");
            Files.createDirectories(localFile.getParent());
            Files.writeString(localFile, "ask:\n  - Edit(secrets/**)\n");

            // Создаём загрузчик с тремя файлами
            PermissionProperties properties = mock(PermissionProperties.class);
            when(properties.mode()).thenReturn(PermissionMode.DEFAULT);
            when(properties.allow()).thenReturn(List.of("Read(src/main)"));
            when(properties.deny()).thenReturn(List.of("Read(.env)"));
            when(properties.ask()).thenReturn(List.of("Edit(config/**)"));
            when(properties.additionalDirectories()).thenReturn(List.of("lib"));

            WorkspaceGuard guard = mock(WorkspaceGuard.class);
            when(guard.root()).thenReturn(tempDir);
            when(guard.resolve("lib")).thenReturn(tempDir.resolve("lib"));

            Constructor<PermissionLoader> ctor = PermissionLoader.class.getDeclaredConstructor(
                    PermissionProperties.class, WorkspaceGuard.class);
            ctor.setAccessible(true);
            PermissionLoader loader = ctor.newInstance(properties, guard);

            Map<PermissionSource, Path> allFiles = new LinkedHashMap<>();
            allFiles.put(PermissionSource.USER, userFile);
            allFiles.put(PermissionSource.PROJECT, projectFile);
            allFiles.put(PermissionSource.LOCAL, localFile);
            java.lang.reflect.Field filesField = PermissionCollector.class.getDeclaredField("files");
            filesField.setAccessible(true);
            filesField.set(loader, allFiles);

            LLMToolPermissionContext context = loader.load();

            List<PermissionEntry> rules = context.ruleEntries();
            // 3 from application + 1 from user + 1 from project + 1 from local = 6
            assertThat(rules).hasSize(6);

            assertThat(rules.stream().filter(r -> r.source() == PermissionSource.APPLICATION).count()).isEqualTo(3);
            assertThat(rules.stream().filter(r -> r.source() == PermissionSource.USER).count()).isEqualTo(1);
            assertThat(rules.stream().filter(r -> r.source() == PermissionSource.PROJECT).count()).isEqualTo(1);
            assertThat(rules.stream().filter(r -> r.source() == PermissionSource.LOCAL).count()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("load() - edge cases")
    class EdgeCases {

        @Test
        @DisplayName("empty YAML file does not add rules")
        void emptyYamlFile() throws Exception {
            Path userFile = tempDir.resolve(".harness/permissions.yaml");
            Files.createDirectories(userFile.getParent());
            Files.writeString(userFile, "");

            PermissionLoader loader = createLoader(filesWith(PermissionSource.USER, userFile));

            LLMToolPermissionContext context = loader.load();

            assertThat(context.ruleEntries().stream()
                    .anyMatch(r -> r.source() == PermissionSource.USER))
                    .isFalse();
        }

        @Test
        @DisplayName("YAML with only additional-directories adds no rules")
        void directoriesOnlyNoRules() throws Exception {
            Path userFile = tempDir.resolve(".harness/permissions.yaml");
            Files.createDirectories(userFile.getParent());
            Files.writeString(userFile, "additional-directories:\n  - extra/path\n");

            WorkspaceGuard guard = mock(WorkspaceGuard.class);
            when(guard.root()).thenReturn(tempDir);
            when(guard.resolve("extra/path")).thenReturn(tempDir.resolve("extra/path"));
            when(guard.resolve("lib")).thenReturn(tempDir.resolve("lib"));

            PermissionProperties properties = mock(PermissionProperties.class);
            when(properties.mode()).thenReturn(PermissionMode.DEFAULT);
            when(properties.allow()).thenReturn(List.of("Read(src/main)"));
            when(properties.deny()).thenReturn(List.of("Read(.env)"));
            when(properties.ask()).thenReturn(List.of("Edit(config/**)"));
            when(properties.additionalDirectories()).thenReturn(List.of("lib"));

            Constructor<PermissionLoader> ctor = PermissionLoader.class.getDeclaredConstructor(
                    PermissionProperties.class, WorkspaceGuard.class);
            ctor.setAccessible(true);
            PermissionLoader loader = ctor.newInstance(properties, guard);

            Map<PermissionSource, Path> userFiles = new LinkedHashMap<>();
            userFiles.put(PermissionSource.USER, userFile);
            userFiles.put(PermissionSource.PROJECT, null);
            userFiles.put(PermissionSource.LOCAL, null);
            java.lang.reflect.Field filesField = PermissionCollector.class.getDeclaredField("files");
            filesField.setAccessible(true);
            filesField.set(loader, userFiles);

            LLMToolPermissionContext context = loader.load();

            assertThat(context.ruleEntries().stream()
                    .anyMatch(r -> r.source() == PermissionSource.USER))
                    .isFalse();
        }
    }
}
