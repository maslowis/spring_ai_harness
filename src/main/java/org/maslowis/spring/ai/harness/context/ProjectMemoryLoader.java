package org.maslowis.spring.ai.harness.context;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.agent.AgentProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class ProjectMemoryLoader {

    static final String MEMORY_FILE = "HARNESS.md";

    static final int MAX_CHARS = 8000;

    private final AgentProperties properties;
    
    public @Nullable String load() {
        Path file = properties.getWorkspaceRoot().resolve(MEMORY_FILE);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            String content = Files.readString(file).strip();
            if (content.isEmpty()) {
                return null;
            }
            return content.length() <= MAX_CHARS ? content : content.substring(0, MAX_CHARS) + "\n... (lines is cut off)";
        } catch (IOException cannotRead) {
            return null;
        }
    }
}
