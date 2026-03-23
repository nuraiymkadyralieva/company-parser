package org.example.companyparser.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Извлекает телефонные номера из текста.
 */
public final class PhoneExtractor {

    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?<!\\d)(?:\\+7|7|8)[\\s\\-()]*(?:\\d[\\s\\-()]*){10}(?!\\d)"
    );

    private PhoneExtractor() {
    }

    public static String extractFirstPhone(String text) {
        return extractBestPhone(text);
    }

    public static String extractBestPhone(String text) {
        List<String> phones = extractAllPhones(text);
        return phones.isEmpty() ? "" : phones.get(0);
    }

    public static List<String> extractAllPhones(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        Set<String> uniquePhones = new LinkedHashSet<>();
        Matcher matcher = PHONE_PATTERN.matcher(text);
        while (matcher.find()) {
            String normalizedPhone = normalizePhone(matcher.group());
            if (!normalizedPhone.isBlank()) {
                uniquePhones.add(normalizedPhone);
            }
        }

        List<String> result = new ArrayList<>(uniquePhones);
        result.sort((left, right) -> Integer.compare(scorePhone(right), scorePhone(left)));
        return result;
    }

    private static String normalizePhone(String rawPhone) {
        String digits = TextUtils.removeExtraSpaces(rawPhone).replaceAll("\\D", "");
        if (digits.length() == 11 && digits.startsWith("8")) {
            digits = "7" + digits.substring(1);
        }

        if (digits.length() == 11 && digits.startsWith("7")) {
            return "+7" + digits.substring(1);
        }

        return "";
    }

    private static int scorePhone(String phone) {
        int score = 0;
        if (phone.startsWith("+7")) {
            score += 20;
        }
        if (phone.length() == 12) {
            score += 10;
        }
        return score;
    }
}
