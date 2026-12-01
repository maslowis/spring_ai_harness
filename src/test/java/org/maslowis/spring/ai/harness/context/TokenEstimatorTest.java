package org.maslowis.spring.ai.harness.context;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;

import static org.assertj.core.api.Assertions.assertThat;

class TokenEstimatorTest {

    @Test
    void estimate_null_returnsZero() {
        assertThat(TokenEstimator.estimate((String) null)).isZero();
    }

    @Test
    void estimate_emptyString_returnsZero() {
        assertThat(TokenEstimator.estimate("")).isZero();
    }

    @Test
    void estimate_approximatesCharsToTokens() {
        // ~3.5 chars per token: 35 chars ≈ 10 tokens
        assertThat(TokenEstimator.estimate("a".repeat(35))).isEqualTo(10);
    }

    @Test
    void estimate_message_withNullText_returnsZero() {
        var msg = new AssistantMessage(null);
        assertThat(TokenEstimator.estimate(msg)).isZero();
    }

    @Test
    void estimate_message_delegatesToText() {
        var msg = new UserMessage("hello world");
        assertThat(TokenEstimator.estimate(msg)).isEqualTo(TokenEstimator.estimate("hello world"));
    }
}
