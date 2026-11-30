package org.maslowis.spring.ai.harness.permission.prompt;

import org.maslowis.spring.ai.harness.permission.entries.PermissionDecision;

public interface PermissionPrompt {

    enum Answer {ALLOW_ONCE, ALLOW_ALWAYS, DENY}

    Answer ask(String toolName, String target, PermissionDecision decision);
}