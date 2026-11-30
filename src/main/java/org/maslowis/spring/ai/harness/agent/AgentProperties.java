package org.maslowis.spring.ai.harness.agent;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;

@ConfigurationProperties("harness.agent")
public record AgentProperties(
        @DefaultValue("20") int maxTurns,
        @DefaultValue(".") String workspaceRoot,
        @DefaultValue("false") boolean personalityEnabled
) {

    public AgentProperties {
        if (maxTurns < 1) {
            throw new IllegalArgumentException("harness.agent.max-turns should be >= 1, but put: " + maxTurns);
        }
        if (workspaceRoot == null || workspaceRoot.isBlank()) {
            throw new IllegalArgumentException("harness.agent.workspace-root can't be empty");
        }
    }

    public Path getWorkspaceRoot() {
        return Path.of(workspaceRoot).toAbsolutePath().normalize();
    }
}
