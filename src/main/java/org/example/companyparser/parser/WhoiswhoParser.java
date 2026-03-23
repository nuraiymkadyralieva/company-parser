package org.example.companyparser.parser;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.util.LogUtils;
import org.example.companyparser.util.PersonNameExtractor;
import org.example.companyparser.util.TextUtils;
import org.example.companyparser.util.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ищет дату рождения руководителя через Google по ФИО.
 * Класс сохранен под старым именем, чтобы не ломать существующий pipeline.
 */
public class WhoiswhoParser {

    private static final Logger LOGGER = LogUtils.getLogger(WhoiswhoParser.class);
    private static final String GOOGLE_SEARCH_URL = "https://www.google.com/search?q=%s";
    private static final By BODY = By.tagName("body");
    private static final By SEARCH_RESULT_LINKS = By.cssSelector("a[href]");

    private static final Pattern BIRTH_DATE_PATTERN = Pattern.compile(
            "(\\d{2}\\.\\d{2}\\.\\d{4}|\\d{1,2}\\s+[а-яА-ЯёЁ]+\\s+\\d{4}|\\d{4}-\\d{2}-\\d{2})"
    );

    private final AppConfig config;

    public WhoiswhoParser(AppConfig config) {
        this.config = config;
    }

    public String findBirthDate(WebDriver driver, String fullName) {
        String normalizedName = TextUtils.removeExtraSpaces(fullName);
        if (normalizedName.isBlank() || !PersonNameExtractor.looksLikePersonName(normalizedName)) {
            return "";
        }

        List<String> queries = buildQueries(normalizedName);
        for (String query : queries) {
            try {
                String birthDate = searchBirthDateByGoogle(driver, normalizedName, query);
                if (!birthDate.isBlank()) {
                    return birthDate;
                }
            } catch (Exception exception) {
                LOGGER.warning("Birth date search failed for '" + normalizedName + "': " + exception.getMessage());
            }

            sleepQuietly(config.getBetweenPagesDelayMs());
        }

        return "";
    }

    private String searchBirthDateByGoogle(WebDriver driver, String fullName, String query) {
        driver.get(buildGoogleSearchUrl(query));
        WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());

        String pageText = safeGetPageText(driver);
        String birthDate = extractBirthDateNearName(fullName, pageText);
        if (!birthDate.isBlank()) {
            return birthDate;
        }

        List<String> candidateLinks = collectCandidateLinks(driver);
        for (String candidateLink : candidateLinks) {
            try {
                driver.get(candidateLink);
                WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
                String candidatePageText = safeGetPageText(driver);
                String candidateBirthDate = extractBirthDateNearName(fullName, candidatePageText);
                if (!candidateBirthDate.isBlank()) {
                    return candidateBirthDate;
                }
            } catch (Exception exception) {
                LOGGER.fine("Skipping Google result page due to error: " + exception.getMessage());
            }
        }

        return "";
    }

    private List<String> buildQueries(String fullName) {
        return List.of(
                fullName + " дата рождения",
                "\"" + fullName + "\" дата рождения",
                "\"" + fullName + "\" born"
        );
    }

    private List<String> collectCandidateLinks(WebDriver driver) {
        List<String> links = new ArrayList<>();
        List<WebElement> elements;

        try {
            elements = new ArrayList<>(WaitUtils.waitAllVisible(driver, SEARCH_RESULT_LINKS, config.getElementWaitSeconds()));
        } catch (TimeoutException timeoutException) {
            elements = new ArrayList<>(driver.findElements(SEARCH_RESULT_LINKS));
        }

        for (WebElement element : elements) {
            String href = TextUtils.removeExtraSpaces(element.getAttribute("href"));
            if (isUsefulResultLink(href) && !links.contains(href)) {
                links.add(href);
            }

            if (links.size() >= 3) {
                break;
            }
        }

        return links;
    }

    private String extractBirthDateNearName(String fullName, String pageText) {
        String cleanedText = TextUtils.removeExtraSpaces(pageText);
        if (cleanedText.isBlank()) {
            return "";
        }

        String normalizedText = TextUtils.normalize(cleanedText);
        String normalizedName = TextUtils.normalize(fullName);
        int nameIndex = normalizedText.indexOf(normalizedName);

        if (nameIndex >= 0) {
            String context = TextUtils.safeSubstring(cleanedText, nameIndex - 400, nameIndex + normalizedName.length() + 400);
            String fromContext = extractDateLikeValue(context);
            if (!fromContext.isBlank()) {
                return fromContext;
            }
        }

        String[] lines = cleanedText.split("\\R");
        for (String line : lines) {
            String normalizedLine = TextUtils.normalize(line);
            if (normalizedLine.contains(normalizedName)
                    || normalizedLine.contains(TextUtils.normalize("дата рождения"))
                    || normalizedLine.contains(TextUtils.normalize("родился"))
                    || normalizedLine.contains(TextUtils.normalize("родилась"))
                    || normalizedLine.contains("born")) {
                String fromLine = extractDateLikeValue(line);
                if (!fromLine.isBlank()) {
                    return fromLine;
                }
            }
        }

        return "";
    }

    private String extractDateLikeValue(String text) {
        Matcher matcher = BIRTH_DATE_PATTERN.matcher(TextUtils.removeExtraSpaces(text));
        if (matcher.find()) {
            return matcher.group(1);
        }

        return "";
    }

    private boolean isUsefulResultLink(String href) {
        if (href == null || href.isBlank()) {
            return false;
        }

        String normalizedHref = TextUtils.safeLower(href);
        return (normalizedHref.startsWith("http://") || normalizedHref.startsWith("https://"))
                && !normalizedHref.contains("google.com")
                && !normalizedHref.contains("webcache")
                && !normalizedHref.startsWith("mailto:")
                && !normalizedHref.startsWith("tel:");
    }

    private String buildGoogleSearchUrl(String query) {
        return String.format(
                GOOGLE_SEARCH_URL,
                URLEncoder.encode(TextUtils.removeExtraSpaces(query), StandardCharsets.UTF_8)
        );
    }

    private String safeGetPageText(WebDriver driver) {
        try {
            return TextUtils.removeExtraSpaces(driver.findElement(BODY).getText());
        } catch (Exception exception) {
            return "";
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
