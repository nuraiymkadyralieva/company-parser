package org.example.companyparser.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Извлекает и валидирует кандидатные ФИО из текста.
 */
public final class PersonNameExtractor {

    private static final Pattern CYRILLIC_NAME_PATTERN = Pattern.compile(
            "\\b[А-ЯЁ][а-яё]{1,30}(?:[-'][А-ЯЁ][а-яё]{1,30})?(?:\\s+[А-ЯЁ][а-яё]{1,30}(?:[-'][А-ЯЁ][а-яё]{1,30})?){1,2}\\b"
    );
    private static final Pattern LATIN_NAME_PATTERN = Pattern.compile(
            "\\b[A-Z][a-z]{1,30}(?:[-'][A-Z][a-z]{1,30})?(?:\\s+[A-Z][a-z]{1,30}(?:[-'][A-Z][a-z]{1,30})?){1,2}\\b"
    );

    private static final List<String> STOP_WORDS = List.of(
            "директор", "департамент", "управление", "компания", "контакты", "team", "management",
            "legal", "finance", "hr", "руководитель", "начальник", "отдел", "служба", "функция",
            "правление", "персонал", "бухгалтер", "officer", "manager", "group", "corporate",
            "центр", "офис", "войти", "фильтры", "искать", "поиск", "закупки", "карьера", "устав",
            "общество", "совет", "члены", "президента", "председателя", "подробнее", "все искать",
            "цена капитализация", "фонд", "ковчег", "россети", "новости", "аналитика", "история",
            "развернуть", "википедия", "календарь", "система", "обзор", "картинки", "видео",
            "короткие", "вакансии", "google", "partner", "business", "born"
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
