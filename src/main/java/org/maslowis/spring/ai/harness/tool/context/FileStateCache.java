package org.maslowis.spring.ai.harness.tool.context;

import org.jspecify.annotations.NonNull;
import org.maslowis.spring.ai.harness.agent.ContentUtils;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class FileStateCache {

    private static final long TTL_NANOS = TimeUnit.MINUTES.toNanos(5);
    private static final int MAX_ENTRIES = 500;

    private final Map<Path, FileState> filesContext = new ConcurrentHashMap<>();
    private final AtomicInteger size = new AtomicInteger();

    public void save(@NonNull Path file) {
        try {
            var key = file.normalize();
            // Only cache text files — skip binaries, logs, etc.
            if (!ContentUtils.isTextFile(key)) return;
            var val = new FileState(Files.readString(key), lastModifiedAt(key), System.nanoTime());
            if (size.incrementAndGet() > MAX_ENTRIES) {
                evictExpired();
            }
            filesContext.put(key, val);
        } catch (IOException e) {
            throw new RuntimeException("Fail read file %s".formatted(file));
        }
    }

    public FileState get(@NonNull Path file) {
        return filesContext.get(file.normalize());
    }

    public boolean sameContentOnDisk(@NonNull Path file, FileState cachedState) {
        try {
            return Files.readString(file).equals(cachedState.content);
        } catch (IOException e) {
            return false;
        }
    }

    public String whyFileNotEditable(@NonNull Path file) {
        if (!Files.exists(file)) {
            return null;
        }

        var cachedState = get(file);
        if (cachedState == null) {
            return "File %s was not read. First, read it using the read_file tool.".formatted(file);
        }
        // Check TTL — expired entries are removed
        if (System.nanoTime() - cachedState.timestamp > TTL_NANOS) {
            filesContext.remove(file.normalize());
            size.decrementAndGet();
            return "File %s cache expired. Read it again.".formatted(file);
        }
        if (lastModifiedAt(file) > cachedState.lastModifiedAt && !sameContentOnDisk(file, cachedState)) {
            return "File %s was changed. Repeat read it using the read_file tool.".formatted(file);
        }

        return null;
    }

    private static long lastModifiedAt(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    /**
     * Remove entries whose TTL has expired.
     */
    private void evictExpired() {
        filesContext.entrySet().removeIf(e ->
                                                 System.nanoTime() - e.getValue().timestamp > TTL_NANOS
                                        );
        // Fallback: if still over limit, remove the oldest entry
        if (size.get() > MAX_ENTRIES) {
            filesContext.entrySet().stream()
                        .min(Comparator.comparingLong(e -> e.getValue().timestamp))
                        .ifPresent(e -> {
                            filesContext.remove(e.getKey());
                            size.decrementAndGet();
                        });
        }
    }

    public record FileState(String content, long lastModifiedAt, long timestamp) {
    }
}
