package org.maslowis.spring.ai.harness.tool.guard;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.permission.PermissionPathMatcher;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.entries.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@UtilityClass
public class PathInspector {

    // These directories contain settings: regular ALLOW and write mode in them are not enough.
    private static final Set<String> PROTECTED_DIRECTORIES = Set.of(".git", ".idea", ".vscode", ".claude", ".harness", ".mvn", ".husky", ".cargo", ".devcontainer", ".yarn");
    // We also consider these files as settings, even if they are outside the service directory.
    private static final Set<String> PROTECTED_FILES = Set.of(
            ".gitconfig", ".gitmodules", ".bashrc", ".bash_profile", ".bash_login", ".bash_aliases", ".bash_logout", ".zshrc", ".zprofile", ".zshenv", ".zlogin", ".zlogout",
            ".envrc", ".profile", ".npmrc", ".yarnrc", ".yarnrc.yml", ".pnp.cjs", ".pnp.loader.mjs", ".pnpmfile.cjs", "bunfig.toml", ".bunfig.toml", ".bazelrc",
            ".bazelversion", ".bazeliskrc", ".pre-commit-config.yaml", "lefthook.yml", "lefthook.yaml", ".lefthook.yml", ".lefthook.yaml", ".mcp.json", ".claude.json",
            ".ripgreprc", "pyrightconfig.json", "maven-wrapper.properties", "gradle-wrapper.properties");


    public static PermissionDecision checkRead(WorkspaceGuard guard, String rawPath, LLMToolPermissionContext settings) {
        return check(guard, rawPath, settings, false);
    }

    public static PermissionDecision checkWrite(WorkspaceGuard guard, String rawPath, LLMToolPermissionContext settings) {
        return check(guard, rawPath, settings, true);
    }

    private static PermissionDecision check(WorkspaceGuard guard, String rawPath, LLMToolPermissionContext settings, boolean write) {
        if (isNetwork(rawPath))
            return PermissionDecision.askAlways("network path: confirmation required before accessing the network");
        Path path = guard.resolve(rawPath);
        PermissionEntry deny = find(guard, path, settings, PermissionBehavior.DENY, write);
        if (deny != null) return PermissionDecision.deny("denied by rule " + deny.rule());
        PermissionEntry ask = find(guard, path, settings, PermissionBehavior.ASK, write);
        if (ask != null) return PermissionDecision.askAlways("question by rule " + ask.rule());
        if (write && isProtected(guard, path))
            return PermissionDecision.askAlways("Git, IDE or agent settings: " + rawPath);
        // В ОРИГИНАЛЕ здесь два исключения из защиты настроек. У нас их нет — в них некому писать.
        // 1. Служебный каталог сессии: свои планы, заметки и черновики агент пишет без вопроса.
        // 2. Согласие в диалоге на весь .claude/** снимает защиту с каталога агента до конца сессии.

        boolean inside = inWorkingDirectories(guard, path, settings);
        if (inside && (!write || settings.mode() == PermissionMode.ACCEPT_EDITS))
            return PermissionDecision.allow(write ? "acceptEdits inside the working area" : "read inside the working area");
        PermissionEntry allow = find(guard, path, settings, PermissionBehavior.ALLOW, write);
        if (allow != null) return PermissionDecision.allow("allowed by rule " + allow.rule());
        return PermissionDecision.ask(inside ? "modifying a file" : "path outside working directories: " + rawPath)
                                 .withSuggestions(suggestions(path, write, inside));
    }

    /**
     * What to suggest remembering. Always for the session and always a directory, not a single file: a rule for one
     * file will not remove the question on the next one. Read — Read(//directory/**), write — Edit(//directory/**),
     * and outside the working area the write adds the directory itself: the Edit rule does not allow either Bash,
     * nor read. The pattern is absolute: a relative /** would also match a path outside the project —
     * relativize returns such a path as ../file. We do not suggest disk root and directories with * or ? in the name.
     */
    private static List<PermissionUpdate> suggestions(Path path, boolean write, boolean inside) {
        List<PermissionUpdate> updates = new ArrayList<>();
        Path directory = Files.isDirectory(path) ? path : path.getParent();
        if (directory == null || directory.getParent() == null || directory.toString().matches(".*[*?].*"))
            return updates;
        String folder = "//" + directory.toString().replace('\\', '/') + "/**";
        updates.add(PermissionUpdate.rule(new PermissionRule(write ? "Edit" : "Read", folder), PermissionBehavior.ALLOW, PermissionSource.SESSION));
        if (write && !inside) updates.add(PermissionUpdate.directory(directory.toString()));
        return updates;
    }

    private static boolean isNetwork(String rawPath) {
        return rawPath != null && (rawPath.startsWith("\\\\") || rawPath.startsWith("//"));
    }

    private static boolean isProtected(WorkspaceGuard guard, Path path) {
        // Настройки считаем защищёнными, даже если к ним ведёт ссылка из обычного каталога.
        return guard.pathsForCheck(path).stream().anyMatch(p -> {
            // Смотрим каждый сегмент: src/.git/config тоже находится внутри .git.
            for (int i = 0; i < p.getNameCount(); i++) {
                String segment = p.getName(i).toString().toLowerCase(Locale.ROOT);
                // A repository inside .claude/worktrees is a normal working area.
                if (segment.equals(".claude") && i + 1 < p.getNameCount() && p.getName(i + 1).toString().equalsIgnoreCase("worktrees"))
                    continue;
                if (PROTECTED_DIRECTORIES.contains(segment)) return true;
                // Also check user settings .config/git separately.
                if (segment.equals(".config") && i + 1 < p.getNameCount() && p.getName(i + 1).toString().equalsIgnoreCase("git"))
                    return true;
            }
            // Even without a service directory, a name like .bashrc or .gitconfig requires protection.
            return p.getFileName() != null && PROTECTED_FILES.contains(p.getFileName().toString().toLowerCase(Locale.ROOT));
        });
    }

    private static boolean inWorkingDirectories(WorkspaceGuard guard, Path path, LLMToolPermissionContext settings) {
        List<Path> roots = new ArrayList<>(settings.additionalWorkingDirectories());
        roots.add(guard.root());
        // Both the link and its target must lie in at least one allowed working directory.
        return guard.pathsForCheck(path).stream()
                    .allMatch(p -> roots.stream().anyMatch(r -> p.startsWith(r.toAbsolutePath().normalize()) || p.startsWith(guard.realPath(r))));
    }

    private static @Nullable PermissionEntry find(WorkspaceGuard guard, Path path, LLMToolPermissionContext settings, PermissionBehavior behavior, boolean write) {
        // Iterate over combined rules; a narrower pattern does not get priority.
        for (PermissionEntry entry : settings.ruleEntries()) {
            if (entry.behavior() == behavior && matches(guard, path, entry, write)) return entry;
        }
        return null;
    }

    private static boolean matches(WorkspaceGuard guard, Path path, PermissionEntry entry, boolean write) {
        // Read — Read rules, write — Edit rules. A rule without a path refers to the tool, not the file.
        String pattern = entry.rule().argumentPattern();
        if (pattern == null || !entry.rule().appliesTo(write ? "Edit" : "Read")) return false;
        // ALLOW looks only at the named path: link resolution does not extend to another's target.
        if (entry.behavior() == PermissionBehavior.ALLOW)
            return PermissionPathMatcher.matches(guard.root(), path, pattern);
        // DENY and ASK trigger on both the link and its real address: a ban cannot be bypassed via alias.
        return guard.pathsForCheck(path).stream().anyMatch(p -> PermissionPathMatcher.matches(guard.root(), p, pattern));
    }
}
