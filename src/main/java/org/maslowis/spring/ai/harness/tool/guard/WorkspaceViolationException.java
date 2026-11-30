package org.maslowis.spring.ai.harness.tool.guard;

public class WorkspaceViolationException extends RuntimeException {
    public WorkspaceViolationException(String message) {
        super(message);
    }
}