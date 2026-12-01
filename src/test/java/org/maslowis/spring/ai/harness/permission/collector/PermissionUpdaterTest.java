package org.maslowis.spring.ai.harness.permission.collector;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.maslowis.spring.ai.harness.permission.PermissionProperties;
import org.maslowis.spring.ai.harness.permission.entries.PermissionBehavior;
import org.maslowis.spring.ai.harness.permission.entries.PermissionEntry;
import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;
import org.maslowis.spring.ai.harness.permission.entries.PermissionRule;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;

import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PermissionUpdaterTest {

    @TempDir
    Path tempDir;

    private PermissionUpdater createUpdater() throws Exception {
        PermissionProperties properties = mock(PermissionProperties.class);
        when(properties.mode()).thenReturn(PermissionMode.DEFAULT);
        when(properties.allow()).thenReturn(List.of());
        when(properties.deny()).thenReturn(List.of());
        when(properties.ask()).thenReturn(List.of());
        when(properties.additionalDirectories()).thenReturn(List.of());

        WorkspaceGuard guard = mock(WorkspaceGuard.class);
        when(guard.root()).thenReturn(tempDir);

        // Используем reflection для вызова protected конструктора PermissionCollector
        Constructor<PermissionUpdater> ctor = PermissionUpdater.class.getDeclaredConstructor(
                PermissionProperties.class, WorkspaceGuard.class);
        ctor.setAccessible(true);
        PermissionUpdater updater = ctor.newInstance(properties, guard);

        // Устанавливаем files через reflection — поле protected в базовом классе
        Path localFile = tempDir.resolve(".harness/permissions.local.yaml");
        java.lang.reflect.Field filesField = PermissionCollector.class.getDeclaredField("files");
        filesField.setAccessible(true);
        filesField.set(updater, Map.of(PermissionSource.LOCAL, localFile));

        return updater;
    }

    private PermissionEntry makeEntry(String ruleStr, PermissionBehavior behavior) {
        return new PermissionEntry(PermissionRule.parse(ruleStr), behavior, PermissionSource.LOCAL);
    }

    @Nested
    @DisplayName("saveLocalRule() - successful save")
    class SuccessfulSave {

        @Test
        @DisplayName("creates local YAML file and saves new ALLOW rule")
        void createsFileAndSavesRule() throws Exception {
            PermissionUpdater updater = createUpdater();
            PermissionEntry entry = makeEntry("Read(src/**)", PermissionBehavior.ALLOW);

            updater.saveLocalRule(entry);

            Path file = tempDir.resolve(".harness/permissions.local.yaml");
            assertThat(Files.exists(file)).isTrue();
            String content = Files.readString(file);
            assertThat(content).contains("allow:");
            assertThat(content).contains("Read(src/**)");
        }

        @Test
        @DisplayName("saves DENY rule to local YAML")
        void savesDenyRule() throws Exception {
            PermissionUpdater updater = createUpdater();
            PermissionEntry entry = makeEntry("Bash(rm -rf)", PermissionBehavior.DENY);

            updater.saveLocalRule(entry);

            Path file = tempDir.resolve(".harness/permissions.local.yaml");
            String content = Files.readString(file);
            assertThat(content).contains("deny:");
            assertThat(content).contains("Bash(rm -rf)");
        }

        @Test
        @DisplayName("saves ASK rule to local YAML")
        void savesAskRule() throws Exception {
            PermissionUpdater updater = createUpdater();
            PermissionEntry entry = makeEntry("Edit(config/**)", PermissionBehavior.ASK);

            updater.saveLocalRule(entry);

            Path file = tempDir.resolve(".harness/permissions.local.yaml");
            String content = Files.readString(file);
            assertThat(content).contains("ask:");
            assertThat(content).contains("Edit(config/**)");
        }

        @Test
        @DisplayName("appends new rule to existing rules in local YAML")
        void appendsToExistingRules() throws Exception {
            Path file = tempDir.resolve(".harness/permissions.local.yaml");
            Files.createDirectories(file.getParent());
            Files.writeString(file, """
                    allow:
                      - Read(src/main)
                    """);

            PermissionUpdater updater = createUpdater();
            PermissionEntry entry = makeEntry("Read(tests/**)", PermissionBehavior.ALLOW);

            updater.saveLocalRule(entry);

            String content = Files.readString(file);
            assertThat(content).contains("Read(src/main)");
            assertThat(content).contains("Read(tests/**)");
        }
    }

    @Nested
    @DisplayName("saveLocalRule() - duplicate handling")
    class DuplicateHandling {

        @Test
        @DisplayName("does not save duplicate ALLOW rule")
        void noDuplicateAllowRule() throws Exception {
            PermissionUpdater updater = createUpdater();
            PermissionEntry entry = makeEntry("Read(src/**)", PermissionBehavior.ALLOW);

            updater.saveLocalRule(entry);
            String firstContent = Files.readString(tempDir.resolve(".harness/permissions.local.yaml"));

            updater.saveLocalRule(entry);
            String secondContent = Files.readString(tempDir.resolve(".harness/permissions.local.yaml"));

            // Содержимое не должно измениться после повторного сохранения
            assertThat(secondContent).isEqualTo(firstContent);
        }

        @Test
        @DisplayName("different rules are saved separately")
        void differentRulesSavedSeparately() throws Exception {
            PermissionUpdater updater = createUpdater();
            PermissionEntry entry1 = makeEntry("Read(src/**)", PermissionBehavior.ALLOW);
            PermissionEntry entry2 = makeEntry("Read(tests/**)", PermissionBehavior.ALLOW);

            updater.saveLocalRule(entry1);
            updater.saveLocalRule(entry2);

            Path file = tempDir.resolve(".harness/permissions.local.yaml");
            String content = Files.readString(file);
            assertThat(content).contains("Read(src/**)");
            assertThat(content).contains("Read(tests/**)");
        }

        @Test
        @DisplayName("same tool with different behavior saved to different sections")
        void differentBehaviorDifferentSections() throws Exception {
            PermissionUpdater updater = createUpdater();
            PermissionEntry allowEntry = makeEntry("Bash(git *)", PermissionBehavior.ALLOW);
            PermissionEntry denyEntry = makeEntry("Bash(rm -rf)", PermissionBehavior.DENY);

            updater.saveLocalRule(allowEntry);
            updater.saveLocalRule(denyEntry);

            Path file = tempDir.resolve(".harness/permissions.local.yaml");
            String content = Files.readString(file);
            assertThat(content).contains("allow:");
            assertThat(content).contains("deny:");
            assertThat(content).contains("Bash(git *)");
            assertThat(content).contains("Bash(rm -rf)");
        }
    }

    @Nested
    @DisplayName("saveLocalRule() - edge cases")
    class EdgeCases {

        @Test
        @DisplayName("preserves existing YAML structure when adding rule")
        void preservesExistingStructure() throws Exception {
            Path file = tempDir.resolve(".harness/permissions.local.yaml");
            Files.createDirectories(file.getParent());
            Files.writeString(file, """
                    deny:
                      - Bash(rm -rf)
                    mode: ACCEPT_EDITS
                    """);

            PermissionUpdater updater = createUpdater();
            PermissionEntry entry = makeEntry("Read(src/**)", PermissionBehavior.ALLOW);

            updater.saveLocalRule(entry);

            String content = Files.readString(file);
            assertThat(content).contains("deny:");
            assertThat(content).contains("Bash(rm -rf)");
            assertThat(content).contains("mode:");
            assertThat(content).contains("ACCEPT_EDITS");
            assertThat(content).contains("allow:");
            assertThat(content).contains("Read(src/**)");
        }
    }
}
