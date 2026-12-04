package com.garageos.shared.security;

public final class PiiMasker {

    private PiiMasker() {
    }

    public static String maskSensitiveCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String trimmed = raw.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        if (trimmed.length() <= 7) {
            return trimmed.charAt(0) + "***" + trimmed.substring(trimmed.length() - 2);
        }
        return trimmed.substring(0, 2) + "***" + trimmed.substring(trimmed.length() - 4);
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "****";
        }
        String trimmed = email.trim();
        int at = trimmed.indexOf('@');
        if (at <= 1) {
            return "***" + (at >= 0 ? trimmed.substring(at) : "");
        }
        return trimmed.charAt(0) + "***" + trimmed.substring(at);
    }
}
