package org.maslowis.spring.ai.harness.tool.guard;

import org.maslowis.spring.ai.harness.agent.AgentProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;

@Component
public class WorkspaceGuard {

    private final Path root;

    public WorkspaceGuard(AgentProperties agentProperties) {
        this.root = Path.of(agentProperties.workspaceRoot()).toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    public Path resolve(String rawPath) {
        // Without a path you cannot compare a rule or invoke a file operation.
        if (rawPath == null || rawPath.isBlank()) throw new WorkspaceViolationException("Path is empty");
        // Expand ~/ relative to the user's home directory.
        if (rawPath.startsWith("~/"))
            return Path.of(System.getProperty("user.home")).resolve(rawPath.substring(2)).normalize();
        Path candidate = Path.of(rawPath);
        // We keep the absolute path; we attach the relative one to the project. .. normalize, but do not allow access.
        return (candidate.isAbsolute() ? candidate : root.resolve(candidate)).normalize();
    }

    /**
     * Input: /app/meow_link/file.txt.
     * but the link to meow_link itself is a symlink and it leads where it is forbidden to write: meow_link = /var/docs
     * output we must return /var/docs/file.txt
     */
    public Path realPath(Path path) {
        Path absolutePath = path.toAbsolutePath().normalize();
        Path realPath = absolutePath;
        while (realPath != null && !Files.exists(realPath, LinkOption.NOFOLLOW_LINKS)) {
            realPath = realPath.getParent();
        }
        if (realPath == null) {
            throw new WorkspaceViolationException("Can not check path: " + path);
        }
        try {
            return realPath.toRealPath().resolve(realPath.relativize(absolutePath)).normalize();
        } catch (IOException e) {
            // A path resolution error turns into a refusal, not an automatic grant.
            throw new WorkspaceViolationException("Can not check path " + path + ": " + e.getMessage());
        }
    }

    public List<Path> pathsForCheck(Path path) {
        Path real = realPath(path);
        return real.equals(path) ? List.of(path) : List.of(path, real);
    }


    public String relativize(Path path) {
        // A path on another drive or UNC cannot be made relative: we show it in full, not fall.
        if (!root.getRoot().equals(path.getRoot())) return path.toString().replace('\\', '/');
        return root.relativize(path).toString().replace("\\", "/");
    }

}
