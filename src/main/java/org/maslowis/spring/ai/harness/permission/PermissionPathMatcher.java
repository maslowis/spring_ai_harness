package org.maslowis.spring.ai.harness.permission;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.regex.Pattern;

@UtilityClass
public class PermissionPathMatcher {

    public static boolean matches(Path root, Path path, String pattern) {
        // Compare both path and pattern against /, regardless of the current OS separator.
        String glob = pattern.replace('\\', '/');
        // A double / in the rule means an absolute path, e.g. //C:/project/src/**.
        if (glob.startsWith("//")) return globMatches(glob.substring(2), slashes(path.toAbsolutePath().normalize()));
        // A ~/... pattern is counted from the user's home directory.
        if (glob.startsWith("~/"))
            return globMatches(glob.substring(2), relative(Path.of(System.getProperty("user.home")), path));
        // Everything else is from the project: src/**, /src/** and ./src/** mean the same thing.
        return globMatches(glob.replaceFirst("^/", "").replaceFirst("^\\./", ""), relative(root, path));
    }

    /**
     * Path relative to base with / separator. null — path on another drive, cannot be made relative.
     */
    private static @Nullable String relative(Path base, Path path) {
        if (!base.getRoot().equals(path.getRoot())) return null;
        return slashes(base.relativize(path));
    }

    private static String slashes(Path path) {
        return path.toString().replace('\\', '/');
    }

    private static boolean globMatches(String glob, @Nullable String candidate) {
        if (candidate == null) return false;
        // On Windows compare case-insensitively; on other OSes preserve case.
        int flags = System.getProperty("os.name").toLowerCase().contains("win") ? Pattern.CASE_INSENSITIVE : 0;
        return Pattern.compile(toRegex(glob), flags).matcher(candidate).matches();
    }

    /**
     * Convert a pattern to a regular expression: ** — any directories, * — within a single name, ? — one character.
     */
    private static String toRegex(String glob) {
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            // Two stars can capture multiple nested directories.
            if (c == '*' && i + 1 < glob.length() && glob.charAt(i + 1) == '*') {
                i++;
                // The **/ combination also allows the absence of an intermediate directory: **/App.java matches App.java.
                if (i + 1 < glob.length() && glob.charAt(i + 1) == '/') {
                    i++;
                    regex.append("(?:.*/)?");
                    // Without the following /, ** matches any remaining path.
                } else regex.append(".*");
                // A single * matches only within one segment, without crossing /.
            } else if (c == '*') regex.append("[^/]*");
                // The ? sign matches one character of the name, except /.
            else if (c == '?') regex.append("[^/]");
                // Other characters are literal: a dot must not become a regex operator.
            else regex.append(Pattern.quote(String.valueOf(c)));
        }
        // A rule on a directory extends to its contents; the trailing /** already accounts for this.
        if (!glob.endsWith("/**")) regex.append("(?:/.*)?");
        return regex.append('$').toString();
    }
}
