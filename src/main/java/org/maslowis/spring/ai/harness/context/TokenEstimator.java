package org.maslowis.spring.ai.harness.context;

import lombok.experimental.UtilityClass;
import org.springframework.ai.chat.messages.Message;

@UtilityClass
public class TokenEstimator {

    private static final double CHARS_PER_TOKEN = 3.5;

    public static int estimate(String text) {
        if (text == null) {
            return 0;
        } else {
            double a = text.length() / CHARS_PER_TOKEN;
            return (int) Math.round(a);
        }
    }

    public static int estimate(Message message) {
        return estimate(message != null ? message.getText() : null);
    }
}
