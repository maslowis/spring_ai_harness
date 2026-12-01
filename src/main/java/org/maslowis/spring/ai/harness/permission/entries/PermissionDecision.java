package org.maslowis.spring.ai.harness.permission.entries;

import java.util.List;

/**
 * Decision for a single call: ALLOW — execute, DENY — refuse, ASK — inquire.
 * The tool or PermissionService returns this record to the registry.
 * On ASK, a true flag allows dismissing the question with a permission or mode; false does not.
 * Do not modify the record: create a new one for a different decision.
 */
public record PermissionDecision(PermissionBehavior behavior, String reason, boolean askAlways,
                                 List<PermissionUpdate> suggestions) {
    public PermissionDecision {
        // Freeze options: the dialog will pick from them but will not change the check list.
        suggestions = List.copyOf(suggestions);
    }

    public static PermissionDecision allow(String reason) {
        // Ready permission for this call; Gate will return it to the registry without a dialog.
        return new PermissionDecision(PermissionBehavior.ALLOW, reason, false, List.of());
    }

    public static PermissionDecision ask(String reason) {
        // Regular question: PermissionEvaluator may still dismiss it with a mode or a whole-Tool permission.
        return new PermissionDecision(PermissionBehavior.ASK, reason, false, List.of());
    }

    /**
     * For this ASK we always ask the person, even in BYPASS_PERMISSIONS and with a whole-Tool permission.
     */
    public static PermissionDecision askAlways(String reason) {
        // Mandatory question: checks return it before bypass and ALLOW. A person's answer can still permit the call.
        return new PermissionDecision(PermissionBehavior.ASK, reason, true, List.of());
    }

    public static PermissionDecision deny(String reason) {
        // Refusal ends the check. true here does not dismiss DENY: overridable is considered only for ASK.
        return new PermissionDecision(PermissionBehavior.DENY, reason, false, List.of());
    }

    /**
     * The same answer with options the dialog will suggest remembering.
     */
    public PermissionDecision withSuggestions(List<PermissionUpdate> updates) {
        return new PermissionDecision(behavior, reason, askAlways, updates);
    }


}
