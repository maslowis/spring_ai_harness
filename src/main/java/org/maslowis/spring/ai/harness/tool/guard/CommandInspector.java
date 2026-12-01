package org.maslowis.spring.ai.harness.tool.guard;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;
import org.maslowis.spring.ai.harness.permission.context.LLMToolPermissionContext;
import org.maslowis.spring.ai.harness.permission.entries.*;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@UtilityClass
public class CommandInspector {

    // A small list of commands that we consider read-only without a question in the training agent.
    private static final Set<String> READ_ONLY = Set.of(
            "pwd", "cd", "ls", "ls -la", "dir", "java -version", "git status", "git status --short", "git status --porcelain", "git log --oneline", "git diff",
            "git diff --stat", "git branch --show-current");
    // These command fragments require confirmation even with a regular ALLOW.
    private static final List<String> DANGEROUS = List.of(
            "rm -rf", "rm -fr", "git reset --hard", "git clean -f", "git checkout --", "git restore ", "push --force", "push -f", "drop table", "drop database", "shutdown", "kill -9", "mkfs",
            "format ");
    // Shell characters behind which a second command or file write may be hidden.
    private static final String UNPARSED_SYNTAX = "&|;\r\n`$()<>%!";


    public static PermissionDecision check(String command, LLMToolPermissionContext settings) {
        if (command == null || command.isBlank()) return PermissionDecision.deny("command not specified");
        command = command.strip();
        PermissionEntry deny = findRule(command, settings, PermissionBehavior.DENY);
        if (deny != null) return PermissionDecision.deny("denied by rule " + deny.rule());
        PermissionEntry ask = findRule(command, settings, PermissionBehavior.ASK);
        if (ask != null) return PermissionDecision.askAlways("question by rule " + ask.rule());
        if (command.contains("&&")) return checkChain(command, settings);
        if (hasUnparsedSyntax(command))
            return PermissionDecision.askAlways("compound command, substitution or redirection: confirmation required");
        String dangerous = findDangerous(command);
        if (dangerous != null) return PermissionDecision.askAlways("irreversible operation: " + dangerous);
        // В ОРИГИНАЛЕ здесь проверяются пути в аргументах: mkdir, cp, rm и подобные команды проходят
        // те же файловые проверки, что Write и Edit, — запрет Edit(.env) останавливает и rm .env.
        // У нас этого нет: команда сравнивается с правилами только как текст.
        PermissionEntry allow = findRule(command, settings, PermissionBehavior.ALLOW);
        if (allow != null) return PermissionDecision.allow("allowed by rule " + allow.rule());
        if (READ_ONLY.contains(command)) return PermissionDecision.allow("command only reads");
        return PermissionDecision.ask("executing a command in the system").withSuggestions(rememberCommand(command));
    }

    /**
     * We suggest remembering this command in local. An asterisk at the end would make the rule a prefix
     * (Bash(ls *) would allow any ls), so we do not suggest remembering such a command.
     */
    private static List<PermissionUpdate> rememberCommand(String command) {
        if (command.endsWith("*")) return List.of();
        return List.of(PermissionUpdate.rule(new PermissionRule("Bash", command), PermissionBehavior.ALLOW, PermissionSource.LOCAL));
    }


    /**
     * Return the found dangerous fragment, e.g. "git reset --hard"; null — there is none.
     */
    private static @Nullable String findDangerous(String command) {
        String lower = command.toLowerCase(Locale.ROOT);
        return DANGEROUS.stream().filter(lower::contains).findFirst().orElse(null);
    }

    private static boolean hasUnparsedSyntax(String command) {
        return command.chars().anyMatch(c -> UNPARSED_SYNTAX.indexOf(c) >= 0);
    }

    /**
     * Search for a Bash rule of the required type: exact string or prefix with a trailing *. null — there is none.
     */
    private static @Nullable PermissionEntry findRule(String command, LLMToolPermissionContext settings, PermissionBehavior behavior) {
        return settings.ruleEntries().stream()
                       .filter(e -> e.behavior() == behavior && e.rule().appliesTo("Bash") && e.rule().argumentPattern() != null)
                       .filter(e -> matches(command, e.rule().argumentPattern()))
                       .findFirst().orElse(null);
    }

    /**
     * git status* will match git status --short; without an asterisk we compare the string as a whole.
     */
    private static boolean matches(String command, String pattern) {
        pattern = pattern.strip();
        return pattern.endsWith("*") ? command.startsWith(pattern.substring(0, pattern.length() - 1)) : command.equals(pattern);
    }


    /**
     * Chain a && b && c: check each part with the same check. Denial of any part denies everything,
     * a mandatory question of any part remains mandatory, the string is allowed only when all parts are allowed.
     * In the ORIGINAL, any compound command is parsed this way — ; | || and substitutions: the shell parser splits
     * the string into subcommands, and each is checked against denials. We only go by parts for &&.
     */
    private static PermissionDecision checkChain(String command, LLMToolPermissionContext settings) {
        // With quotes and escaping && may end up inside a string: such a command cannot be split.
        if (command.contains("\"") || command.contains("'") || command.contains("\\"))
            return PermissionDecision.askAlways("complex command parsing: confirmation required");
        boolean allAllowed = true;
        PermissionDecision requiredQuestion = null;
        for (String part : command.split("&&", -1)) {
            PermissionDecision decision = check(part, settings);
            if (decision.behavior() == PermissionBehavior.DENY) return decision;
            if (decision.askAlways()) requiredQuestion = decision;
            allAllowed &= decision.behavior() == PermissionBehavior.ALLOW;
        }
        if (requiredQuestion != null) return requiredQuestion;
        return allAllowed ? PermissionDecision.allow("all parts of the command are allowed") : PermissionDecision.ask("question for the entire Bash string");
    }
}
