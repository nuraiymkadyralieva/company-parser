package org.example.companyparser.parser;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.util.HttpPageFetcher;
import org.example.companyparser.util.LogUtils;
import org.example.companyparser.util.PersonNameExtractor;
import org.example.companyparser.util.TextUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ищет дату рождения через HTML-выдачу Google без Selenium.
 */
public class GoogleBirthDateParser {

    private static final Logger LOGGER = LogUtils.getLogger(GoogleBirthDateParser.class);
    private static final String GOOGLE_SEARCH_URL = "https://www.google.com/search?hl=ru&q=%s";
    private static final Pattern STRICT_BIRTH_DATE_PATTERN = Pattern.compile(
            "(\\d{2}\\.\\d{2}\\.\\d{4}|\\d{1,2}\\s+[\\p{IsCyrillic}]+\\s+\\d{4}|\\d{4}-\\d{2}-\\d{2})"
    );

    private final AppConfig config;
    private final HttpPageFetcher pageFetcher;

    public GoogleBirthDateParser(AppConfig config) {
        this.config = config;
        this.pageFetcher = new HttpPageFetcher(Duration.ofSeconds(config.getPageLoadTimeoutSeconds()));
    }

    public String findBirthDate(String fullName) {
        String normalizedName = TextUtils.removeExtraSpaces(fullName);
        if (normalizedName.isBlank() || !PersonNameExtractor.looksLikePersonName(normalizedName)) {
            return "";
        }

        for (String query : buildQueries(normalizedName)) {
            try {
                String birthDate = searchBirthDate(normalizedName, query);
                if (!birthDate.isBlank()) {
                    return birthDate;
                }
            } catch (Exception exception) {
                LOGGER.warning("Birth date search failed for '" + normalizedName + "' using query '" + query + "': " + exception.getMessage());
            }

            sleepQuietly(config.getBetweenPagesDelayMs());
        }

        return "";
    }

    private String searchBirthDate(String fullName, String query) {
        String googleHtml = fetch(buildGoogleSearchUrl(query));
        if (containsRobotBlock(googleHtml)) {
            return "";
        }

        String googleText = TextUtils.removeExtraSpaces(Jsoup.parse(googleHtml).text());
        String birthDate = extractBirthDateNearName(fullName, googleText);
        if (!birthDate.isBlank()) {
            return birthDate;
        }

        for (String candidateUrl : collectCandidateLinks(googleHtml)) {
            try {
                String candidateHtml = fetch(candidateUrl);
                String candidateText = TextUtils.removeExtraSpaces(Jsoup.parse(candidateHtml).text());
                String candidateBirthDate = extractBirthDateNearName(fullName, candidateText);
                if (!candidateBirthDate.isBlank()) {
                    return candidateBirthDate;
                }
            } catch (Exception exception) {
                LOGGER.fine("Skipping DOB candidate page: " + exception.getMessage());
            }
        }

        return "";
    }

    private List<String> buildQueries(String fullName) {
        return List.of(
                "\"" + fullName + "\" дата рождения",
                "\"" + fullName + "\" биография дата рождения",
                "\"" + fullName + "\" родился"
        );
    }

    private List<String> collectCandidateLinks(String html) {
        Document document = Jsoup.parse(html);
        List<String> result = new ArrayList<>();

        for (Element link : document.select("a[href]")) {
            String href = TextUtils.removeExtraSpaces(link.attr("href"));
            String candidateUrl = extractCandidateUrl(href);
            if (candidateUrl.isBlank() || result.contains(candidateUrl)) {
                continue;
            }
            result.add(candidateUrl);
            if (result.size() >= 3) {
                break;
            }
        }

        return result;
    }

    private String extractCandidateUrl(String href) {
        if (href.startsWith("/url?q=")) {
            String withoutPrefix = href.substring("/url?q=".length());
            int ampersandIndex = withoutPrefix.indexOf('&');
            String encodedUrl = ampersandIndex >= 0 ? withoutPrefix.substring(0, ampersandIndex) : withoutPrefix;
            String decodedUrl = URLDecoder.decode(encodedUrl, StandardCharsets.UTF_8);
            return isUsefulResultLink(decodedUrl) ? decodedUrl : "";
        }

        return isUsefulResultLink(href) ? href : "";
    }

    private boolean isUsefulResultLink(String href) {
        String normalizedHref = TextUtils.safeLower(href);
        return !normalizedHref.isBlank()
                && (normalizedHref.startsWith("http://") || normalizedHref.startsWith("https://"))
                && !normalizedHref.contains("google.")
                && !normalizedHref.startsWith("mailto:")
                && !normalizedHref.startsWith("tel:");
    }

    private String extractBirthDateNearName(String fullName, String pageText) {
        String cleanedText = TextUtils.removeExtraSpaces(pageText);
        if (cleanedText.isBlank()) {
            return "";
        }

        String normalizedText = TextUtils.normalize(cleanedText);
        String normalizedName = TextUtils.normalize(fullName);
        int searchFrom = 0;

        while (searchFrom >= 0 && searchFrom < normalizedText.length()) {
            int nameIndex = normalizedText.indexOf(normalizedName, searchFrom);
            if (nameIndex < 0) {
                break;
            }

            String context = TextUtils.safeSubstring(
                    cleanedText,
                    nameIndex - 220,
                    nameIndex + normalizedName.length() + 220
            );
            if (containsBirthMarker(TextUtils.normalize(context))) {
                String candidate = extractStrictDate(context);
                if (!candidate.isBlank()) {
                    return candidate;
                }
            }

            searchFrom = nameIndex + normalizedName.length();
        }

        return "";
    }

    private String extractStrictDate(String text) {
        Matcher matcher = STRICT_BIRTH_DATE_PATTERN.matcher(TextUtils.removeExtraSpaces(text));
        while (matcher.find()) {
            String candidate = matcher.group(1);
            if (isPlausibleBirthDate(candidate)) {
                return candidate;
            }
        }
        return "";
    }

    private boolean containsBirthMarker(String normalizedText) {
        return normalizedText.contains(TextUtils.normalize("дата рождения"))
                || normalizedText.contains(TextUtils.normalize("родился"))
                || normalizedText.contains(TextUtils.normalize("родилась"))
                || normalizedText.contains("born");
    }

    private boolean isPlausibleBirthDate(String value) {
        Matcher yearMatcher = Pattern.compile("(19\\d{2}|20\\d{2})").matcher(value);
        if (!yearMatcher.find()) {
            return false;
        }

        int year = Integer.parseInt(yearMatcher.group(1));
        int currentYear = LocalDate.now().getYear();
        return year >= 1900 && year <= currentYear - 18;
    }

    private boolean containsRobotBlock(String html) {
        String pageText = TextUtils.normalize(Jsoup.parse(html).text());
        return pageText.contains(TextUtils.normalize("не робот"))
                || pageText.contains(TextUtils.normalize("наши системы обнаружили необычный трафик"))
                || pageText.contains("captcha");
    }

    private String buildGoogleSearchUrl(String query) {
        return String.format(
                GOOGLE_SEARCH_URL,
                URLEncoder.encode(TextUtils.removeExtraSpaces(query), StandardCharsets.UTF_8)
        );
    }

    private String fetch(String url) {
        try {
            return pageFetcher.fetch(url);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while loading " + url, exception);
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to load " + url + ": " + exception.getMessage(), exception);
        }
    }

    private void sleepQuietly(long delayMs) {
        if (delayMs <= 0) {
            return;
        }

        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
