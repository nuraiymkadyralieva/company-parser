package org.example.companyparser.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PersonNameExtractor {

    private static final Pattern CYRILLIC_NAME_PATTERN = Pattern.compile(
            "\\b[\\u0410-\\u042F\\u0401][\\u0430-\\u044F\\u0451]{1,30}(?:[-''][\\u0410-\\u042F\\u0401][\\u0430-\\u044F\\u0451]{1,30})?(?:\\s+[\\u0410-\\u042F\\u0401][\\u0430-\\u044F\\u0451]{1,30}(?:[-''][\\u0410-\\u042F\\u0401][\\u0430-\\u044F\\u0451]{1,30})?){1,2}\\b"
    );
    private static final Pattern LATIN_NAME_PATTERN = Pattern.compile(
            "\\b[A-Z][a-z]{1,30}(?:[-''][A-Z][a-z]{1,30})?(?:\\s+[A-Z][a-z]{1,30}(?:[-''][A-Z][a-z]{1,30})?){1,2}\\b"
    );

    private static final List<String> STOP_WORDS = List.of(
            "\u0434\u0438\u0440\u0435\u043a\u0442\u043e\u0440", "\u0434\u0435\u043f\u0430\u0440\u0442\u0430\u043c\u0435\u043d\u0442", "\u0443\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435", "\u043a\u043e\u043c\u043f\u0430\u043d\u0438\u044f", "\u043a\u043e\u043d\u0442\u0430\u043a\u0442\u044b", "team", "management",
            "legal", "finance", "hr", "\u0440\u0443\u043a\u043e\u0432\u043e\u0434\u0438\u0442\u0435\u043b\u044c", "\u043d\u0430\u0447\u0430\u043b\u044c\u043d\u0438\u043a", "\u043e\u0442\u0434\u0435\u043b", "\u0441\u043b\u0443\u0436\u0431\u0430", "\u0444\u0443\u043d\u043a\u0446\u0438\u044f",
            "\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435", "\u043f\u0435\u0440\u0441\u043e\u043d\u0430\u043b", "\u0431\u0443\u0445\u0433\u0430\u043b\u0442\u0435\u0440", "officer", "manager", "group", "corporate",
            "\u0446\u0435\u043d\u0442\u0440", "\u043e\u0444\u0438\u0441", "\u0432\u043e\u0439\u0442\u0438", "\u0444\u0438\u043b\u044c\u0442\u0440\u044b", "\u0438\u0441\u043a\u0430\u0442\u044c", "\u043f\u043e\u0438\u0441\u043a", "\u0437\u0430\u043a\u0443\u043f\u043a\u0438", "\u043a\u0430\u0440\u044c\u0435\u0440\u0430", "\u0443\u0441\u0442\u0430\u0432",
            "\u043e\u0431\u0449\u0435\u0441\u0442\u0432\u043e", "\u0441\u043e\u0432\u0435\u0442", "\u0447\u043b\u0435\u043d\u044b", "\u043f\u0440\u0435\u0437\u0438\u0434\u0435\u043d\u0442\u0430", "\u043f\u0440\u0435\u0434\u0441\u0435\u0434\u0430\u0442\u0435\u043b\u044f", "\u043f\u043e\u0434\u0440\u043e\u0431\u043d\u0435\u0435", "\u0432\u0441\u0435 \u0438\u0441\u043a\u0430\u0442\u044c",
            "\u0446\u0435\u043d\u0430 \u043a\u0430\u043f\u0438\u0442\u0430\u043b\u0438\u0437\u0430\u0446\u0438\u044f", "\u0444\u043e\u043d\u0434", "\u043a\u043e\u0432\u0447\u0435\u0433", "\u0440\u043e\u0441\u0441\u0435\u0442\u0438", "\u043d\u043e\u0432\u043e\u0441\u0442\u0438", "\u0430\u043d\u0430\u043b\u0438\u0442\u0438\u043a\u0430", "\u0438\u0441\u0442\u043e\u0440\u0438\u044f",
            "\u0440\u0430\u0437\u0432\u0435\u0440\u043d\u0443\u0442\u044c", "\u0432\u0438\u043a\u0438\u043f\u0435\u0434\u0438\u044f", "\u043a\u0430\u043b\u0435\u043d\u0434\u0430\u0440\u044c", "\u0441\u0438\u0441\u0442\u0435\u043c\u0430", "\u043e\u0431\u0437\u043e\u0440", "\u043a\u0430\u0440\u0442\u0438\u043d\u043a\u0438", "\u0432\u0438\u0434\u0435\u043e",
            "\u043a\u043e\u0440\u043e\u0442\u043a\u0438\u0435", "\u0432\u0430\u043a\u0430\u043d\u0441\u0438\u0438", "google", "partner", "business", "born"
    );

    private PersonNameExtractor() {
    }

    public static String extractBestNameNearPosition(String text, String position) {
        String cleanedText = TextUtils.removeExtraSpaces(text);
        String normalizedPosition = TextUtils.normalize(position);
        int positionIndex = TextUtils.normalize(cleanedText).indexOf(normalizedPosition);
        if (positionIndex < 0) {
            return "";
        }

        List<String> candidates = extractAllCandidateNames(cleanedText);
        return candidates.stream()
                .sorted(Comparator.comparingInt(candidate -> distanceToPosition(cleanedText, candidate, positionIndex)))
                .findFirst()
                .orElse("");
    }

    public static List<String> extractAllCandidateNames(String text) {
        String cleanedText = TextUtils.removeExtraSpaces(text);
        if (cleanedText.isBlank()) {
            return List.of();
        }

        Set<String> uniqueCandidates = new LinkedHashSet<>();
        addMatches(cleanedText, CYRILLIC_NAME_PATTERN, uniqueCandidates);
        addMatches(cleanedText, LATIN_NAME_PATTERN, uniqueCandidates);

        List<String> result = new ArrayList<>();
        for (String candidate : uniqueCandidates) {
            String cleanedCandidate = cleanCandidate(candidate);
            if (looksLikePersonName(cleanedCandidate)) {
                result.add(cleanedCandidate);
            }
        }

        return result;
    }

    public static boolean looksLikePersonName(String value) {
        String cleanedValue = cleanCandidate(value);
        if (cleanedValue.isBlank()) {
            return false;
        }
        if (!Character.isLetter(cleanedValue.charAt(0))) {
            return false;
        }
        if (cleanedValue.length() < 5 || cleanedValue.length() > 80) {
            return false;
        }

        String normalized = TextUtils.normalize(cleanedValue);
        for (String stopWord : STOP_WORDS) {
            if (normalized.contains(TextUtils.normalize(stopWord))) {
                return false;
            }
        }

        String[] parts = cleanedValue.split("\\s+");
        if (parts.length < 2 || parts.length > 3) {
            return false;
        }

        int capitalizedParts = 0;
        for (String part : parts) {
            String normalizedPart = part.replace(".", "");
            if (normalizedPart.length() < 2 || normalizedPart.length() > 35) {
                return false;
            }
            if (!Character.isLetter(normalizedPart.charAt(0))) {
                return false;
            }
            if (Character.isUpperCase(normalizedPart.charAt(0))) {
                capitalizedParts++;
            }
        }

        return capitalizedParts >= 2;
    }

    private static String cleanCandidate(String value) {
        String cleaned = TextUtils.removeExtraSpaces(value);
        cleaned = cleaned.replaceAll("^[\\p{Punct}\\s]+", "");
        cleaned = cleaned.replaceAll("[\\p{Punct}\\s]+$", "");
        return TextUtils.removeExtraSpaces(cleaned);
    }

    private static void addMatches(String text, Pattern pattern, Set<String> candidates) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            candidates.add(TextUtils.removeExtraSpaces(matcher.group()));
        }
    }

    private static int distanceToPosition(String context, String candidate, int positionIndex) {
        int candidateIndex = context.indexOf(candidate);
        if (candidateIndex < 0) {
            return Integer.MAX_VALUE;
        }
        return Math.abs(candidateIndex - positionIndex);
    }
}