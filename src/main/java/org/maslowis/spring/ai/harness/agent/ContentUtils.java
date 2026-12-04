package org.maslowis.spring.ai.harness.agent;

import lombok.experimental.UtilityClass;

import java.nio.file.Path;

@UtilityClass
public class ContentUtils {
    public static final int PREVIEW_MAX_LENGTH = 150;
    private static final String[] BINARY_EXTENSIONS = {
        ".jar", ".class", ".png", ".jpg", ".jpeg", ".gif", ".bmp", ".webp", ".ico",
        ".zip", ".tar", ".gz", ".bz2", ".xz", ".7z", ".rar",
        ".so", ".dll", ".dylib", ".o", ".a", ".lib",
        ".exe", ".bin", ".pyc", ".war", ".ear"
    };

    public static String preview(String content) {
        String firstLine = isNotBlank(content) ? content.lines().findFirst().orElse("") : "";
        return firstLine.length() <= PREVIEW_MAX_LENGTH ? firstLine : firstLine.substring(0, PREVIEW_MAX_LENGTH) + "...";
    }

    public static boolean isBlank(String str) {
        return str == null || str.isBlank();
    }

    public static boolean isNotBlank(String str) {
        return !isBlank(str);
    }

    /**
     * Heuristic: skip known binary / archive extensions.
     */
    public static boolean isTextFile(Path path) {
        String name = path.getFileName().toString().toLowerCase();
        for (String ext : BINARY_EXTENSIONS) {
            if (name.endsWith(ext)) return false;
        }
        return true;
    }
}
