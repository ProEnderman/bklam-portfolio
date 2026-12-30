package com.restaurant.util;

import java.util.regex.Pattern;

public final class LogSanitizer {

    private static final Pattern EMAIL =
            Pattern.compile("([\\p{L}\\p{N}_%+-])[\\p{L}\\p{N}._%+-]*@([\\p{L}\\p{N}-]+(?:\\.[\\p{L}\\p{N}-]+)+)");
    /** International numbers with "+", and 11-digit Russian numbers starting with 7 or 8. */
    private static final Pattern PHONE = Pattern.compile(
            "(?<![\\w-])(?:\\+\\d[\\d ().-]{8,17}\\d|[78][ (-]*\\d{3}[ )-]*\\d{3}[ -]?\\d{2}[ -]?\\d{2})(?![\\w-])");

    private LogSanitizer() {}

    /** Masks every email address and phone number inside a text: {@code a***@example.com}, {@code ***67}. */
    public static String maskPersonalData(String text) {
        if (text == null || text.isEmpty()) return text;
        String masked = text.indexOf('@') < 0 ? text : EMAIL.matcher(text).replaceAll("$1***@$2");
        return PHONE.matcher(masked).replaceAll(m -> maskPhone(m.group()));
    }

    /** For values known to be a login or email; also hides logins that are not email addresses. */
    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) return "(none)";
        int at = email.lastIndexOf('@');
        return email.charAt(0) + "***" + (at > 0 ? email.substring(at) : "");
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return "(none)";
        String digits = phone.replaceAll("\\D", "");
        return digits.length() < 6 ? "***" : "***" + digits.substring(digits.length() - 2);
    }

    public static String tokenState(String token) {
        if (token == null) return "missing";
        String trimmed = token.trim();
        if (trimmed.isEmpty()) return "empty";
        return "present(len=" + trimmed.length() + ")";
    }

    public static String secretState(String secret) {
        if (secret == null) return "missing";
        if (secret.isEmpty()) return "empty";
        return "configured(len=" + secret.length() + ")";
    }
}
