package org.maslowis.spring.ai.harness.permission;

import org.maslowis.spring.ai.harness.permission.entries.PermissionMode;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

@ConfigurationProperties("harness.permission")
public record PermissionProperties( // Default mode, if application.yaml did not set one.
                                    @DefaultValue("DEFAULT") PermissionMode mode,
                                    // Strings of allowing rules: e.g. Bash(git status).
                                    @DefaultValue({}) List<String> allow,
                                    // Denials: e.g. Read(.env). They are stronger than permissions from any source.
                                    @DefaultValue({}) List<String> deny,
                                    // Explicit mandatory questions: e.g. Edit(src/security/**).
                                    @DefaultValue({}) List<String> ask,
                                    // Additional working directories; this is not ALLOW for all Bash commands.
                                    @DefaultValue({}) List<String> additionalDirectories) {
}
