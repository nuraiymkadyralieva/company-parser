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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * More resilient DOB parser that uses several HTML search engines and candidate pages.
 */
public class EnhancedBirthDateParser {

    private static final Logger LOGGER = LogUtils.getLogger(EnhancedBirthDateParser.class);

    private static final String GOOGLE_SEARCH_URL = "https://www.google.com/search?hl=ru&q=%s";
    private static final String BING_SEARCH_URL = "https://www.bing.com/search?setlang=ru-RU&q=%s";
    private static final String DDG_SEARCH_URL = "https://html.duckduckgo.com/html/?q=%s";

    private static final Pattern DATE_PATTERN = Pattern.compile(
            "(\\b\\d{2}\\.\\d{2}\\.\\d{4}\\b|\\b\\d{1,2}\\s+(?:января|февраля|марта|апреля|мая|июня|июля|августа|сентября|октября|ноября|декабря)\\s+\\d{4}\\b|\\b\\d{4}-\\d{2}-\\d{2}\\b)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern YEAR_PATTERN = Pattern.compile("(19\\d{2}|20\\d{2})");

    private final AppConfig config;
    private final HttpPageFetcher pageFetcher;

    public EnhancedBirthDateParser(AppConfig config) {
        this.config = config;
        this.pageFetcher = new HttpPageFetcher(Duration.ofSeconds(config.getPageLoadTimeoutSeconds()));
    }

    public String findBirthDate(String fullName) {
        String normalizedName = TextUtils.removeExtraSpaces(fullName);
        if (normalizedName.isBlank() || !PersonNameExtractor.looksLikePersonName(normalizedName)) {
            return "";
        }

        String wikipediaBirthDate = findBirthDateInWikipedia(normalizedName);
        if (!wikipediaBirthDate.isBlank()) {
            return wikipediaBirthDate;
        }

        for (String query : buildQueries(normalizedName)) {
            String birthDate = searchAcrossEngines(normalizedName, query);
            if (!birthDate.isBlank()) {
                return birthDate;
            }
            sleepQuietly(config.getBetweenPagesDelayMs());
        }

        return "";
    }

    private String findBirthDateInWikipedia(String fullName) {
        List<String> wikipediaUrls = List.of(
                buildWikipediaArticleUrl(fullName),
                buildWikipediaSearchUrl(fullName),
                buildWikipediaSearchUrl(buildShortName(fullName))
        );

        for (String url : wikipediaUrls) {
            try {
                String html = fetch(url);
                String text = TextUtils.removeExtraSpaces(Jsoup.parse(html).text());
                String birthDate = extractWikipediaBirthDate(fullName, text);
                if (!birthDate.isBlank()) {
                    LOGGER.info("Birth date found for '" + fullName + "' via wikipedia");
                    return birthDate;
                }
            } catch (Exception exception) {
                LOGGER.fine("Wikipedia DOB lookup failed for '" + fullName + "': " + exception.getMessage());
            }

            sleepQuietly(config.getBetweenPagesDelayMs());
        }

        return "";
    }

    private String searchAcrossEngines(String fullName, String query) {
        List<SearchEngine> searchEngines = List.of(
                new SearchEngine("google", buildGoogleSearchUrl(query)),
                new SearchEngine("bing", buildBingSearchUrl(query)),
                new SearchEngine("duckduckgo", buildDuckDuckGoSearchUrl(query))
        );

        for (SearchEngine searchEngine : searchEngines) {
            try {
                String birthDate = searchBirthDate(fullName, searchEngine);
                if (!birthDate.isBlank()) {
                    LOGGER.info("Birth date found for '" + fullName + "' via " + searchEngine.name());
                    return birthDate;
                }
            } catch (Exception exception) {
                LOGGER.warning("Birth date search failed for '" + fullName + "' via " + searchEngine.name()
                        + " using query '" + query + "': " + exception.getMessage());
            }
        }

        return "";
    }

    private String searchBirthDate(String fullName, SearchEngine searchEngine) {
        String searchHtml = fetch(searchEngine.url());
        if (containsRobotBlock(searchHtml)) {
            LOGGER.fine("Robot/captcha page detected for " + searchEngine.name());
            return "";
        }

        Document searchDocument = Jsoup.parse(searchHtml);
        String searchText = TextUtils.removeExtraSpaces(searchDocument.text());
        String snippetBirthDate = extractBirthDateFromText(fullName, searchText);
        if (!snippetBirthDate.isBlank()) {
            return snippetBirthDate;
        }

        for (String candidateUrl : collectCandidateLinks(searchEngine.name(), searchDocument)) {
            try {
                String candidateHtml = fetch(candidateUrl);
                String candidateText = TextUtils.removeExtraSpaces(Jsoup.parse(candidateHtml).text());
                String candidateBirthDate = extractBirthDateFromText(fullName, candidateText);
                if (!candidateBirthDate.isBlank()) {
                    return candidateBirthDate;
                }
            } catch (Exception exception) {
                LOGGER.fine("Skipping DOB candidate page " + candidateUrl + ": " + exception.getMessage());
            }

            sleepQuietly(config.getBetweenPagesDelayMs());
        }

        return "";
    }

    private List<String> buildQueries(String fullName) {
        String shortName = buildShortName(fullName);
        List<String> queries = new ArrayList<>();
        queries.add("\"" + fullName + "\" дата рождения");
        queries.add("\"" + fullName + "\" биография дата рождения");
        queries.add("\"" + fullName + "\" родился");
        queries.add("\"" + fullName + "\" родилась");
        queries.add("\"" + fullName + "\" born");
        queries.add("\"" + fullName + "\" дата рождения site:wikipedia.org");

        if (!shortName.equals(fullName)) {
            queries.add("\"" + shortName + "\" дата рождения");
            queries.add("\"" + shortName + "\" биография");
        }

        return queries;
    }

    private String buildShortName(String fullName) {
        String[] parts = TextUtils.removeExtraSpaces(fullName).split(" ");
        if (parts.length < 2) {
            return fullName;
        }
        return parts[0] + " " + parts[1];
    }

    private List<String> collectCandidateLinks(String engineName, Document document) {
        Set<String> result = new LinkedHashSet<>();

        for (Element link : document.select("a[href]")) {
            String candidateUrl = extractCandidateUrl(engineName, TextUtils.removeExtraSpaces(link.attr("href")));
            if (candidateUrl.isBlank()) {
                continue;
            }

            result.add(candidateUrl);
            if (result.size() >= 5) {
                break;
            }
        }

        return new ArrayList<>(result);
    }

    private String extractCandidateUrl(String engineName, String href) {
        if (href.isBlank()) {
            return "";
        }

        if ("google".equals(engineName) && href.startsWith("/url?q=")) {
            String withoutPrefix = href.substring("/url?q=".length());
            int ampersandIndex = withoutPrefix.indexOf('&');
            String encodedUrl = ampersandIndex >= 0 ? withoutPrefix.substring(0, ampersandIndex) : withoutPrefix;
            return sanitizeCandidateUrl(URLDecoder.decode(encodedUrl, StandardCharsets.UTF_8));
        }

        if ("duckduckgo".equals(engineName) && href.startsWith("//duckduckgo.com/l/?uddg=")) {
            String encodedPart = href.substring("//duckduckgo.com/l/?uddg=".length());
            int ampersandIndex = encodedPart.indexOf('&');
            String encodedUrl = ampersandIndex >= 0 ? encodedPart.substring(0, ampersandIndex) : encodedPart;
            return sanitizeCandidateUrl(URLDecoder.decode(encodedUrl, StandardCharsets.UTF_8));
        }

        return sanitizeCandidateUrl(href);
    }

    private String sanitizeCandidateUrl(String href) {
        String normalizedHref = TextUtils.safeLower(href);
        if (normalizedHref.isBlank()) {
            return "";
        }

        boolean usefulProtocol = normalizedHref.startsWith("http://") || normalizedHref.startsWith("https://");
        boolean blockedHost = normalizedHref.contains("google.")
                || normalizedHref.contains("bing.com")
                || normalizedHref.contains("duckduckgo.com")
                || normalizedHref.startsWith("mailto:")
                || normalizedHref.startsWith("tel:");

        return usefulProtocol && !blockedHost ? href : "";
    }

    private String extractBirthDateFromText(String fullName, String pageText) {
        String cleanedText = TextUtils.removeExtraSpaces(pageText);
        if (cleanedText.isBlank()) {
            return "";
        }

        String fullNameDate = extractBirthDateNearToken(cleanedText, fullName, true);
        if (!fullNameDate.isBlank()) {
            return fullNameDate;
        }

        String shortName = buildShortName(fullName);
        if (!shortName.equals(fullName)) {
            String shortNameDate = extractBirthDateNearToken(cleanedText, shortName, false);
            if (!shortNameDate.isBlank()) {
                return shortNameDate;
            }
        }

        return "";
    }

    private String extractBirthDateNearToken(String text, String token, boolean requireBirthMarker) {
        String normalizedText = TextUtils.normalize(text);
        String normalizedToken = TextUtils.normalize(token);
        int searchFrom = 0;

        while (searchFrom >= 0 && searchFrom < normalizedText.length()) {
            int tokenIndex = normalizedText.indexOf(normalizedToken, searchFrom);
            if (tokenIndex < 0) {
                break;
            }

            String context = TextUtils.safeSubstring(text, tokenIndex - 260, tokenIndex + normalizedToken.length() + 260);
            String candidate = extractCandidateFromContext(context, requireBirthMarker);
            if (!candidate.isBlank()) {
                return candidate;
            }

            searchFrom = tokenIndex + normalizedToken.length();
        }

        return "";
    }

    private String extractCandidateFromContext(String context, boolean requireBirthMarker) {
        String normalizedContext = TextUtils.normalize(context);
        if (requireBirthMarker && !containsBirthMarker(normalizedContext)) {
            return "";
        }

        Matcher matcher = DATE_PATTERN.matcher(TextUtils.removeExtraSpaces(context));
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
                || normalizedText.contains(TextUtils.normalize("день рождения"))
                || normalizedText.contains(TextUtils.normalize("года рождения"))
                || normalizedText.contains("born");
    }

    private boolean isPlausibleBirthDate(String value) {
        Matcher yearMatcher = YEAR_PATTERN.matcher(value);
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
                || pageText.contains(TextUtils.normalize("подтвердите, что запросы отправляли вы"))
                || pageText.contains("captcha");
    }

    private String buildGoogleSearchUrl(String query) {
        return String.format(GOOGLE_SEARCH_URL, encodeQuery(query));
    }

    private String buildWikipediaArticleUrl(String fullName) {
        return "https://ru.wikipedia.org/wiki/" + encodeArticleTitle(fullName);
    }

    private String buildWikipediaSearchUrl(String query) {
        return "https://ru.wikipedia.org/w/index.php?search=" + encodeQuery(query)
                + "&title=%D0%A1%D0%BB%D1%83%D0%B6%D0%B5%D0%B1%D0%BD%D0%B0%D1%8F:%D0%9F%D0%BE%D0%B8%D1%81%D0%BA&ns0=1";
    }

    private String buildBingSearchUrl(String query) {
        return String.format(BING_SEARCH_URL, encodeQuery(query));
    }

    private String buildDuckDuckGoSearchUrl(String query) {
        return String.format(DDG_SEARCH_URL, encodeQuery(query));
    }

    private String encodeQuery(String query) {
        return URLEncoder.encode(TextUtils.removeExtraSpaces(query), StandardCharsets.UTF_8);
    }

    private String encodeArticleTitle(String title) {
        return URLEncoder.encode(TextUtils.removeExtraSpaces(title).replace(' ', '_'), StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    private String extractWikipediaBirthDate(String fullName, String pageText) {
        String directBirthDate = extractBirthDateNearToken(pageText, fullName, false);
        if (!directBirthDate.isBlank()) {
            return directBirthDate;
        }

        String normalizedText = TextUtils.normalize(pageText);
        int bornMarkerIndex = normalizedText.indexOf(TextUtils.normalize("род."));
        if (bornMarkerIndex >= 0) {
            String context = TextUtils.safeSubstring(pageText, bornMarkerIndex - 60, bornMarkerIndex + 120);
            String candidate = extractCandidateFromContext(context, false);
            if (!candidate.isBlank()) {
                return candidate;
            }
        }

        int birthMarkerIndex = normalizedText.indexOf(TextUtils.normalize("дата рождения"));
        if (birthMarkerIndex >= 0) {
            String context = TextUtils.safeSubstring(pageText, birthMarkerIndex - 60, birthMarkerIndex + 160);
            String candidate = extractCandidateFromContext(context, false);
            if (!candidate.isBlank()) {
                return candidate;
            }
        }

        return "";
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

    private record SearchEngine(String name, String url) {
    }
}
