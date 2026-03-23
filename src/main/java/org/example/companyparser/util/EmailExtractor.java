package org.example.companyparser.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Извлекает email-адреса из текста.
 */
public final class EmailExtractor {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "(?:mailto:)?\\b[a-zA-Z0-9._%+-]{2,}@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}\\b"
    );
    private static final Set<String> BLOCKED_DOMAINS = Set.of("example.com", "test.com");

    private EmailExtractor() {
    }

    public static String extractFirstEmail(String text) {
        return extractBestEmail(text);
    }

    public static String extractBestEmail(String text) {
        List<String> emails = extractAllEmails(text);
        return emails.isEmpty() ? "" : emails.get(0);
    }

    public static List<String> extractAllEmails(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        Set<String> uniqueEmails = new LinkedHashSet<>();
        Matcher matcher = EMAIL_PATTERN.matcher(text);
        while (matcher.find()) {
            String email = normalizeEmail(matcher.group());
            if (isValidEmail(email)) {
                uniqueEmails.add(email);
            }
        }

        List<String> result = new ArrayList<>(uniqueEmails);
        result.sort((left, right) -> Integer.compare(scoreEmail(right), scoreEmail(left)));
        return result;
    }

    private static String normalizeEmail(String rawEmail) {
        return TextUtils.safeLower(TextUtils.removeExtraSpaces(rawEmail))
                .replace("mailto:", "");
    }

    private static boolean isValidEmail(String email) {
        if (email.isBlank() || email.length() < 6 || !email.contains("@")) {
            return false;
        }

        int atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex == email.length() - 1) {
            return false;
        }

        String domain = email.substring(atIndex + 1);
        if (BLOCKED_DOMAINS.contains(domain)) {
            return false;
        }

        return !domain.startsWith(".") && domain.contains(".");
    }

    private static int scoreEmail(String email) {
        int score = 0;
        if (!email.isBlank()) {
            score += 10;
        }
        if (!email.endsWith("@gmail.com")
                && !email.endsWith("@yahoo.com")
                && !email.endsWith("@hotmail.com")
                && !email.endsWith("@mail.ru")
                && !email.endsWith("@yandex.ru")) {
            score += 20;
        }
        if (email.contains(".")) {
            score += 5;
        }
        if (email.length() > 10) {
            score += 5;
        }
        return score;
    }
}
