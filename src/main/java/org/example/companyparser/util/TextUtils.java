package org.example.companyparser.util;

import java.util.Locale;

/**
 * Утилиты для безопасной работы со строками.
 */
public final class TextUtils {

    private TextUtils() {
    }

    public static String normalize(String text) {
        return safeLower(removeExtraSpaces(text))
                .replace('ё', 'е');
    }

    public static String safeLower(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT);
    }

    public static String removeExtraSpaces(String text) {
        if (text == null) {
            return "";
        }

        return text.replace('\u00A0', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static boolean containsIgnoreCase(String source, String target) {
        String normalizedSource = safeLower(removeExtraSpaces(source));
        String normalizedTarget = safeLower(removeExtraSpaces(target));

        if (normalizedSource.isBlank() || normalizedTarget.isBlank()) {
            return false;
        }

        return normalizedSource.contains(normalizedTarget);
    }

    public static String safeSubstring(String text, int start, int end) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        int safeStart = Math.max(0, start);
        int safeEnd = Math.min(text.length(), end);
        if (safeStart >= safeEnd) {
            return "";
        }

        return text.substring(safeStart, safeEnd);
    }
}
