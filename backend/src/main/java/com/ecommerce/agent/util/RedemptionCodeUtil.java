package com.ecommerce.agent.util;

import java.security.SecureRandom;

public final class RedemptionCodeUtil {

    private static final String CHARSET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private RedemptionCodeUtil() {
    }

    public static String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CHARSET.charAt(RANDOM.nextInt(CHARSET.length())));
        }
        return sb.toString();
    }

    public static String normalizeInput(String input) {
        if (input == null) {
            return "";
        }
        return input.trim().replace("-", "").replace(" ", "").toUpperCase();
    }

    public static String formatDisplay(String normalized) {
        if (normalized == null || normalized.length() != CODE_LENGTH) {
            return normalized;
        }
        return normalized.substring(0, 4) + "-"
                + normalized.substring(4, 8) + "-"
                + normalized.substring(8, 12) + "-"
                + normalized.substring(12, 16);
    }

    public static boolean isValidFormat(String normalized) {
        return normalized != null
                && normalized.length() == CODE_LENGTH
                && normalized.matches("[A-Z2-9]{16}");
    }
}
