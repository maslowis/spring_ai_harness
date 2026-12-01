package org.maslowis.spring.ai.harness.tool.impl.todo;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Locale;

public enum TodoStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED;

    /**
     * The schema promises the model constant names: PENDING, IN_PROGRESS, COMPLETED.
     * But the model can easily send "in_progress" — we forgive the case so as not to lose a call over a letter.
     */
    @JsonCreator
    static TodoStatus fromJson(String raw) {
        return valueOf(raw.strip().toUpperCase(Locale.ROOT));
    }
}
