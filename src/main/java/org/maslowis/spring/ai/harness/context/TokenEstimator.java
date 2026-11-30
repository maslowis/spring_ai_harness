package org.maslowis.spring.ai.harness.context;

import lombok.experimental.UtilityClass;

@UtilityClass
public class TokenEstimator {

    private static final double CHARS_PER_TOKEN = 3.5;

    public static long estimate(String text) {
        if (text == null) {
            return 0;
        } else {
            double a = text.length() / CHARS_PER_TOKEN;
            return Math.round(a);
        }
    }
}
