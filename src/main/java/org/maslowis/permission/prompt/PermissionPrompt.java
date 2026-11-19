package org.maslowis.permission.prompt;

import org.maslowis.permission.entries.PermissionDecision;

public interface PermissionPrompt {

    enum Answer {ALLOW_ONCE, ALLOW_ALWAYS, DENY}

    Answer ask(String toolName, String target, PermissionDecision decision);
}