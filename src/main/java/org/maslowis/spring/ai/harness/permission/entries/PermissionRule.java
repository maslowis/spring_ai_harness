package org.maslowis.spring.ai.harness.permission.entries;

import org.jspecify.annotations.Nullable;

/**
 * Rule from allow, deny or ask: tool name and an optional argument pattern. Examples
 * of parsing:
 *
 * <pre>
 * parse("Bash")            → toolName="Bash", argumentPattern=null
 * parse("Bash(git push*)") → toolName="Bash", argumentPattern="git push*"
 * parse("Edit(src/**)")    → toolName="Edit", argumentPattern="src/**"
 * parse("  Read( *.md ) ") → toolName="Read", argumentPattern="*.md"
 * parse("Bash()")          → toolName="Bash", argumentPattern=null
 * parse("Bash(git push")   → IllegalArgumentException: unclosed parenthesis
 * </pre>
 * <p>
 * PermissionEvaluator checks the whole tool name. PathInspector and CommandInspector check the
 * pattern. Without a pattern the rule applies to the entire tool. If a deny rule matches —
 * refuse; from allow — dismiss the regular question.
 */
public record PermissionRule(String toolName, @Nullable String argumentPattern) {

    public static PermissionRule parse(String raw) {
        // Remove outer whitespace, e.g. before Bash(git status).
        String text = raw.strip();
        // An empty string cannot name a tool.
        if (text.isEmpty()) {
            throw new IllegalArgumentException("tool not specified in rule: " + raw);
        }
        // The first parenthesis separates the tool name from its argument pattern.
        int open = text.indexOf('(');
        // Without parentheses we get a rule for the whole Tool, e.g. Bash.
        if (open < 0) {
            // null means no refinement: the rule applies to all arguments of this Tool.
            return new PermissionRule(text, null);
        }
        // If we opened a parenthesis, we require a closing one at the end of the rule.
        if (!text.endsWith(")")) {
            throw new IllegalArgumentException("unclosed parenthesis in rule: " + raw);
        }
        // Take the name before the parenthesis: Edit(src/**) becomes Edit.
        String tool = text.substring(0, open).strip();
        // Take only the contents of the parentheses: Edit(src/**) becomes src/**.
        String pattern = text.substring(open + 1, text.length() - 1).strip();
        // A notation like (src/**) does not specify which Tool the rule belongs to.
        if (tool.isEmpty()) {
            throw new IllegalArgumentException("tool not specified in rule: " + raw);
        }
        // Empty parentheses are equivalent to no pattern: Bash() means the whole Bash.
        return new PermissionRule(tool, pattern.isEmpty() ? null : pattern);
    }

    /**
     * We compare only the name: Edit and edit — true; Edit and Bash — false.
     */
    public boolean appliesTo(String tool) {
        // Compare the name case-insensitively; the argument pattern is not checked here yet.
        return toolName.equalsIgnoreCase(tool);
    }

    @Override
    public String toString() {
        // Reconstruct the string for a human message or YAML recording.
        return argumentPattern == null ? toolName : "%s(%s)".formatted(toolName, argumentPattern);
    }
}
