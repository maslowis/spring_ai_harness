package org.maslowis.spring.ai.harness.permission.collector;

import org.maslowis.spring.ai.harness.permission.PermissionProperties;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.entries.*;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class PermissionLoader extends PermissionCollector {

    @Autowired
    public PermissionLoader(PermissionProperties properties, WorkspaceGuard guard) {
        // In a production app we use standard paths; tests can pass their own via the second constructor.
        super(properties, guard, Map.of(
                PermissionSource.USER, Path.of(System.getProperty("user.home"), ".harness", "permissions.yaml"),
                PermissionSource.PROJECT, guard.root().resolve(".harness/permissions.yaml"),
                PermissionSource.LOCAL, guard.root().resolve(".harness/permissions.local.yaml")));
    }

    public LLMToolPermissionContext load() {
        ArrayList<PermissionEntry> rules = new ArrayList<>();
        ArrayList<Path> directories = new ArrayList<>();
        addRules(rules, properties.allow(), PermissionBehavior.ALLOW, PermissionSource.APPLICATION);
        addRules(rules, properties.deny(), PermissionBehavior.DENY, PermissionSource.APPLICATION);
        addRules(rules, properties.ask(), PermissionBehavior.ASK, PermissionSource.APPLICATION);

        properties.additionalDirectories().forEach(path -> directories.add(guard.resolve(path)));

        PermissionMode mode = properties.mode();

        for (PermissionSource source : List.of(PermissionSource.USER, PermissionSource.PROJECT, PermissionSource.LOCAL)) {
            Path file = files.get(source);
            // In tests the map may not contain all sources; skip missing sources.
            if (file == null) continue;
            // Read one YAML. If the file is missing, we get an empty map and keep the previous mode.
            Map<String, Object> settings = read(file);
            // Add allow/ask/deny lists to already collected rules; do not replace or sort by pattern specificity.
            for (PermissionBehavior behavior : PermissionBehavior.values())
                addRules(rules, strings(settings.get(behavior.name().toLowerCase(Locale.ROOT))), behavior, source);
            // Additional working directories are also collected from all sources.
            for (String directory : strings(settings.get("additional-directories")))
                directories.add(guard.resolve(directory));
            // Only an explicitly set mode replaces the previous one; a file with only rules does not change the mode.
            if (settings.get("mode") != null) mode = PermissionMode.valueOf(settings.get("mode").toString());
        }


        return new LLMToolPermissionContext(mode, rules, directories);

    }

    private static void addRules(List<PermissionEntry> out, List<String> values, PermissionBehavior behavior, PermissionSource source) {
        // Parse Tool(pattern), preserve type and source.
        for (String line : values) {
            out.add(new PermissionEntry(PermissionRule.parse(line), behavior, source));
        }
    }
}
