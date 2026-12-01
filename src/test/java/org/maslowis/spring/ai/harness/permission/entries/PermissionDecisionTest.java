package org.maslowis.spring.ai.harness.permission.entries;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionDecisionTest {

    @Test
    void allow_returnsDecisionWithAllowBehavior() {
        var decision = PermissionDecision.allow("reason");
        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ALLOW);
        assertThat(decision.reason()).isEqualTo("reason");
        assertThat(decision.askAlways()).isFalse();
        assertThat(decision.suggestions()).isEmpty();
    }

    @Test
    void ask_returnsDecisionWithAskBehavior() {
        var decision = PermissionDecision.ask("reason");
        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ASK);
        assertThat(decision.reason()).isEqualTo("reason");
        assertThat(decision.askAlways()).isFalse();
        assertThat(decision.suggestions()).isEmpty();
    }

    @Test
    void askAlways_returnsDecisionWithAskAndAlwaysFlag() {
        var decision = PermissionDecision.askAlways("reason");
        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ASK);
        assertThat(decision.reason()).isEqualTo("reason");
        assertThat(decision.askAlways()).isTrue();
        assertThat(decision.suggestions()).isEmpty();
    }

    @Test
    void deny_returnsDecisionWithDenyBehavior() {
        var decision = PermissionDecision.deny("reason");
        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.DENY);
        assertThat(decision.reason()).isEqualTo("reason");
        assertThat(decision.askAlways()).isFalse();
        assertThat(decision.suggestions()).isEmpty();
    }

    @Test
    void withSuggestions_returnsNewDecisionWithSuggestions() {
        var suggestions = List.of(
                PermissionUpdate.rule(new PermissionRule("Edit", "src/**"), PermissionBehavior.ALLOW, PermissionSource.SESSION)
        );
        var decision = PermissionDecision.ask("reason").withSuggestions(suggestions);
        assertThat(decision.behavior()).isEqualTo(PermissionBehavior.ASK);
        assertThat(decision.suggestions()).hasSize(1);
        // Suggestions are immutable
        assertThatThrownBy(() -> decision.suggestions().add(null))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
