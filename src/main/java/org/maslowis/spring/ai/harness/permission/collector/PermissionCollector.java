package org.maslowis.spring.ai.harness.permission.collector;

import org.maslowis.spring.ai.harness.permission.PermissionProperties;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

abstract class PermissionCollector {

    // Initial lines from application.yaml; Spring already bound YAML to this record.
    protected final PermissionProperties properties;
    // Helps convert relative paths to absolute ones; does not resolve permissions on its own.
    protected final WorkspaceGuard guard;
    // Paths of three additional sources: user, project and local.
    protected final Map<PermissionSource, Path> files;

    PermissionCollector(PermissionProperties properties, WorkspaceGuard guard, Map<PermissionSource, Path> files) {
        this.properties = properties;
        this.guard = guard;
        // Freeze the path map so nothing outside can change it after the briefing is created.
        this.files = Map.copyOf(files);
    }

    protected static List<String> strings(Object value) {
        // Missing allow/ask/deny or a directory list is treated as an empty list.
        if (value == null) return List.of();
        // A list is expected in YAML here: a string instead of a list is treated as a configuration error.
        if (!(value instanceof List<?> list))
            throw new IllegalArgumentException("expected a list of rules, got: " + value);
        // Convert YAML list elements to strings before parsing rules.
        return list.stream().map(Object::toString).toList();
    }

    @SuppressWarnings("unchecked")
    protected static Map<String, Object> read(Path file) {
        // Additional files are optional; a missing file adds nothing.
        if (!Files.exists(file)) return new LinkedHashMap<>();
        // Open YAML; try will close the file on both successful read and error.
        try (var input = Files.newBufferedReader(file)) {
            // SnakeYAML converts file contents to Java objects: maps, lists and strings.
            Object value = new Yaml().load(input);
            // An empty YAML file adds no settings.
            if (value == null) return new LinkedHashMap<>();
            // The top level of the file must be a map with allow/deny/ask/mode keys.
            if (!(value instanceof Map<?, ?>))
                throw new IllegalArgumentException("settings must be a YAML object: " + file);
            // The map preserves remaining settings when we append a local rule.
            return new LinkedHashMap<>((Map<String, Object>) value);
        } catch (IOException e) {
            // Report which file could not be read; silently losing its denials is not acceptable.
            throw new IllegalStateException("cannot read settings " + file, e);
        }
    }
}
