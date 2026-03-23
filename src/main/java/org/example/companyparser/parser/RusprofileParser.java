package org.example.companyparser.parser;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.model.RusprofileCompanyInfo;
import org.example.companyparser.util.LogUtils;
import org.example.companyparser.util.PersonNameExtractor;
import org.example.companyparser.util.TextUtils;
import org.example.companyparser.util.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Парсер Rusprofile для поиска карточки компании и извлечения руководителя и ИНН руководителя.
 */
public class RusprofileParser {

    private static final String RUSPROFILE_URL = "https://www.rusprofile.ru/";
    private static final String RUSPROFILE_SEARCH_URL = "https://www.rusprofile.ru/search?query=%s";
    private static final Logger LOGGER = LogUtils.getLogger(RusprofileParser.class);

    private static final String LEADER_LABEL = "\u0420\u0443\u043a\u043e\u0432\u043e\u0434\u0438\u0442\u0435\u043b\u044c";
    private static final String BOARD_CHAIR_LABEL = "\u041f\u0440\u0435\u0434\u0441\u0435\u0434\u0430\u0442\u0435\u043b\u044c \u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u044f";
    private static final String PRESIDENT_LABEL = "\u041f\u0440\u0435\u0437\u0438\u0434\u0435\u043d\u0442";
    private static final String GENERAL_DIRECTOR_LABEL = "\u0413\u0435\u043d\u0435\u0440\u0430\u043b\u044c\u043d\u044b\u0439 \u0434\u0438\u0440\u0435\u043a\u0442\u043e\u0440";
    private static final String MANAGING_DIRECTOR_LABEL = "\u0423\u043f\u0440\u0430\u0432\u043b\u044f\u044e\u0449\u0438\u0439 \u0434\u0438\u0440\u0435\u043a\u0442\u043e\u0440";
    private static final String CHIEF_EXECUTIVE_LABEL = "\u0413\u043b\u0430\u0432\u043d\u044b\u0439 \u0438\u0441\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u0439 \u0434\u0438\u0440\u0435\u043a\u0442\u043e\u0440";

    private static final By SEARCH_INPUT = By.cssSelector("input[type='text'], input[name='query']");
    private static final By SEARCH_RESULTS_LINKS = By.cssSelector("a[href*='/id/'], a[href*='/search?query=']");
    private static final By COMPANY_TITLE_PRIMARY = By.cssSelector("h1");
    private static final By COMPANY_TITLE_SECONDARY = By.cssSelector("[itemprop='name'], .company-name, .page-title");
    private static final By ALL_LINKS = By.cssSelector("a[href]");
    private static final By PERSON_LINKS = By.cssSelector("a[href*='/person/']");
    private static final By LOGIN_EMAIL_INPUT = By.cssSelector("input[type='email'], input[name*='email'], input[autocomplete='username']");
    private static final By LOGIN_PASSWORD_INPUT = By.cssSelector("input[type='password'], input[name*='password'], input[autocomplete='current-password']");
    private static final By LOGIN_BUTTON = By.cssSelector("button[type='submit'], input[type='submit']");
    private static final Pattern INN_PATTERN = Pattern.compile("(?<!\\d)\\d{12}(?!\\d)");

    private final AppConfig config;

    public RusprofileParser(AppConfig config) {
        this.config = config;
    }

    public RusprofileCompanyInfo parseCompany(WebDriver driver, String companyName) {
        RusprofileCompanyInfo info = new RusprofileCompanyInfo(companyName, "", "", "", "");

        try {
            ensureLoggedIn(driver);
            if (!retrySearch(driver, companyName, 2)) {
                LOGGER.warning("Rusprofile search did not produce results for company: " + companyName);
                return info;
            }

            if (!openFirstCompanyCard(driver)) {
                LOGGER.warning("Rusprofile card not found for company: " + companyName);
                return info;
            }

            WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());

            LeaderInfo leaderInfo = extractLeaderInfo(driver);
            String parsedCompanyName = extractCompanyName(driver);
            String officialWebsite = extractOfficialWebsite(driver);
            String ceoInn = extractLeaderInn(driver, leaderInfo.personHref());

            info.setCompanyName(TextUtils.removeExtraSpaces(parsedCompanyName.isBlank() ? companyName : parsedCompanyName));
            info.setCeoFullName(TextUtils.removeExtraSpaces(leaderInfo.fullName()));
            info.setCeoRoleTitle(TextUtils.removeExtraSpaces(leaderInfo.roleTitle()));
            info.setCeoInn(TextUtils.removeExtraSpaces(ceoInn));
            info.setOfficialWebsite(TextUtils.removeExtraSpaces(officialWebsite));
        } catch (Exception exception) {
            LOGGER.warning("Rusprofile parsing failed for company '" + companyName + "': " + exception.getMessage());
        }

        return info;
    }

    private void ensureLoggedIn(WebDriver driver) {
        String email = TextUtils.removeExtraSpaces(config.getRusprofileEmail());
        String password = TextUtils.removeExtraSpaces(config.getRusprofilePassword());
        if (email.isBlank() || password.isBlank()) {
            return;
        }

        try {
            openHomePage(driver);
            if (isLoginPresent(driver)) {
                performLogin(driver, email, password);
                sleepQuietly(config.getBetweenPagesDelayMs());
            }
        } catch (Exception exception) {
            LOGGER.warning("Rusprofile login failed: " + exception.getMessage());
        }
    }

    private void openHomePage(WebDriver driver) {
        driver.get(RUSPROFILE_URL);
        WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
    }

    private boolean isLoginPresent(WebDriver driver) {
        return !driver.findElements(LOGIN_PASSWORD_INPUT).isEmpty() || !driver.findElements(LOGIN_EMAIL_INPUT).isEmpty();
    }

    private void performLogin(WebDriver driver, String email, String password) {
        List<WebElement> emailInputs = driver.findElements(LOGIN_EMAIL_INPUT);
        if (!emailInputs.isEmpty()) {
            WebElement emailInput = emailInputs.get(0);
            emailInput.clear();
            emailInput.sendKeys(email);
        }

        List<WebElement> passwordInputs = driver.findElements(LOGIN_PASSWORD_INPUT);
        if (passwordInputs.isEmpty()) {
            return;
        }

        WebElement passwordInput = passwordInputs.get(0);
        passwordInput.clear();
        passwordInput.sendKeys(password);

        List<WebElement> loginButtons = driver.findElements(LOGIN_BUTTON);
        if (!loginButtons.isEmpty()) {
            loginButtons.get(0).click();
        } else {
            passwordInput.sendKeys(Keys.ENTER);
        }

        WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
    }

    private boolean retrySearch(WebDriver driver, String companyName, int attempts) {
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                driver.get(buildSearchUrl(companyName));
                WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
                if (!driver.findElements(SEARCH_RESULTS_LINKS).isEmpty()) {
                    return true;
                }
            } catch (Exception exception) {
                LOGGER.warning("Rusprofile search attempt " + attempt + " failed for '" + companyName + "': " + exception.getMessage());
            }

            sleepQuietly(config.getBetweenPagesDelayMs());
            if (attempt < attempts) {
                searchCompanyViaHomePage(driver, companyName);
            }
        }

        return false;
    }

    private boolean openFirstCompanyCard(WebDriver driver) {
        List<WebElement> links;
        try {
            links = WaitUtils.waitAllVisible(driver, SEARCH_RESULTS_LINKS, config.getElementWaitSeconds());
        } catch (TimeoutException timeoutException) {
            return false;
        }

        for (WebElement link : links) {
            String href = TextUtils.removeExtraSpaces(link.getAttribute("href"));
            String text = TextUtils.removeExtraSpaces(link.getText());
            if (isCompanyCardLink(href, text)) {
                link.click();
                return true;
            }
        }

        return false;
    }

    private String extractCompanyName(WebDriver driver) {
        Optional<WebElement> primaryTitle = WaitUtils.findOptional(driver, COMPANY_TITLE_PRIMARY);
        if (primaryTitle.isPresent()) {
            return TextUtils.removeExtraSpaces(primaryTitle.get().getText());
        }

        return WaitUtils.findOptional(driver, COMPANY_TITLE_SECONDARY)
                .map(WebElement::getText)
                .map(TextUtils::removeExtraSpaces)
                .orElse("");
    }

    private LeaderInfo extractLeaderInfo(WebDriver driver) {
        for (WebElement container : findLeaderContainers(driver)) {
            LeaderInfo fromContainer = extractLeaderInfoFromContainer(container);
            if (!fromContainer.fullName().isBlank()) {
                return fromContainer;
            }
        }

        LeaderInfo fromPersonLinks = extractLeaderInfoFromPersonLinks(driver);
        if (!fromPersonLinks.fullName().isBlank()) {
            return fromPersonLinks;
        }

        String pageText = safeGetPageText(driver);
        if (pageText.isBlank()) {
            return new LeaderInfo("", "", "");
        }

        String[] lines = pageText.split("\\R");
        for (int index = 0; index < lines.length; index++) {
            if (!TextUtils.normalize(lines[index]).contains(TextUtils.normalize(LEADER_LABEL))) {
                continue;
            }

            for (int offset = 1; offset <= 3 && index + offset < lines.length; offset++) {
                String candidate = TextUtils.removeExtraSpaces(lines[index + offset]);
                if (PersonNameExtractor.looksLikePersonName(candidate)) {
                    String roleTitle = offset > 1 ? TextUtils.removeExtraSpaces(lines[index + 1]) : LEADER_LABEL;
                    return new LeaderInfo(normalizeLeaderRole(roleTitle), candidate, "");
                }
            }
        }

        return new LeaderInfo("", "", "");
    }

    private LeaderInfo extractLeaderInfoFromPersonLinks(WebDriver driver) {
        for (WebElement personLink : driver.findElements(PERSON_LINKS)) {
            String fullName = TextUtils.removeExtraSpaces(personLink.getText());
            if (!PersonNameExtractor.looksLikePersonName(fullName)) {
                continue;
            }

            WebElement contextContainer = findNearestContextContainer(personLink);
            if (contextContainer == null) {
                continue;
            }

            String contextText = TextUtils.removeExtraSpaces(contextContainer.getText());
            if (!looksLikeLeaderContext(contextText)) {
                continue;
            }

            String roleTitle = extractRoleTitleFromContext(contextText, fullName);
            String personHref = TextUtils.removeExtraSpaces(personLink.getAttribute("href"));
            return new LeaderInfo(normalizeLeaderRole(roleTitle), fullName, personHref);
        }

        return new LeaderInfo("", "", "");
    }

    private List<WebElement> findLeaderContainers(WebDriver driver) {
        List<By> locators = List.of(
                By.xpath("//*[normalize-space()='" + LEADER_LABEL + "']/ancestor::*[self::div or self::section or self::article or self::li][1]"),
                By.xpath("//*[contains(normalize-space(), '" + LEADER_LABEL + "')]/ancestor::*[self::div or self::section or self::article or self::li][1]"),
                By.xpath("//*[normalize-space()='" + LEADER_LABEL + "']/following::*[self::div or self::section or self::article or self::li][1]")
        );

        List<WebElement> result = new ArrayList<>();
        for (By locator : locators) {
            result.addAll(driver.findElements(locator));
        }
        return result;
    }

    private LeaderInfo extractLeaderInfoFromContainer(WebElement container) {
        List<String> names = PersonNameExtractor.extractAllCandidateNames(container.getText());
        String fullName = names.isEmpty() ? "" : names.get(0);
        if (!PersonNameExtractor.looksLikePersonName(fullName)) {
            return new LeaderInfo("", "", "");
        }

        String roleTitle = "";
        List<String> lines = List.of(container.getText().split("\\R"));
        for (String rawLine : lines) {
            String line = TextUtils.removeExtraSpaces(rawLine);
            if (line.isBlank()) {
                continue;
            }
            if (LEADER_LABEL.equalsIgnoreCase(line)) {
                continue;
            }
            if (line.equals(fullName)) {
                continue;
            }
            if (PersonNameExtractor.looksLikePersonName(line)) {
                continue;
            }
            if (line.matches(".*\\d{4}.*")) {
                continue;
            }
            roleTitle = line;
            break;
        }

        if (roleTitle.isBlank()) {
            roleTitle = LEADER_LABEL;
        }

        return new LeaderInfo(normalizeLeaderRole(roleTitle), fullName, extractPersonHref(container, fullName));
    }

    private WebElement findNearestContextContainer(WebElement element) {
        List<By> locators = List.of(
                By.xpath("./ancestor::*[self::div or self::section or self::article or self::li][1]"),
                By.xpath("./ancestor::*[self::div or self::section or self::article or self::li][2]"),
                By.xpath("./ancestor::*[self::div or self::section or self::article or self::li][3]")
        );

        for (By locator : locators) {
            try {
                WebElement container = element.findElement(locator);
                if (container != null) {
                    return container;
                }
            } catch (Exception ignored) {
                // Try broader ancestor container.
            }
        }

        return null;
    }

    private boolean looksLikeLeaderContext(String contextText) {
        String normalized = TextUtils.normalize(contextText);
        return normalized.contains(TextUtils.normalize(LEADER_LABEL))
                || normalized.contains(TextUtils.normalize(BOARD_CHAIR_LABEL))
                || normalized.contains(TextUtils.normalize(PRESIDENT_LABEL))
                || normalized.contains(TextUtils.normalize(GENERAL_DIRECTOR_LABEL))
                || normalized.contains(TextUtils.normalize(MANAGING_DIRECTOR_LABEL))
                || normalized.contains(TextUtils.normalize(CHIEF_EXECUTIVE_LABEL));
    }

    private String extractRoleTitleFromContext(String contextText, String fullName) {
        List<String> lines = List.of(contextText.split("\\R"));
        for (String rawLine : lines) {
            String line = TextUtils.removeExtraSpaces(rawLine);
            if (line.isBlank() || line.equals(fullName)) {
                continue;
            }
            if (PersonNameExtractor.looksLikePersonName(line)) {
                continue;
            }
            if (line.matches(".*\\d{4}.*")) {
                continue;
            }
            if (TextUtils.normalize(line).contains(TextUtils.normalize(LEADER_LABEL))) {
                continue;
            }
            return line;
        }

        return LEADER_LABEL;
    }

    private String normalizeLeaderRole(String roleTitle) {
        String cleanedRole = TextUtils.removeExtraSpaces(roleTitle);
        if (cleanedRole.isBlank()) {
            return LEADER_LABEL;
        }

        String normalized = TextUtils.normalize(cleanedRole);
        if (normalized.contains(TextUtils.normalize(BOARD_CHAIR_LABEL))) {
            return BOARD_CHAIR_LABEL;
        }
        if (normalized.contains(TextUtils.normalize(PRESIDENT_LABEL))) {
            return PRESIDENT_LABEL;
        }
        if (normalized.contains(TextUtils.normalize(GENERAL_DIRECTOR_LABEL))) {
            return GENERAL_DIRECTOR_LABEL;
        }
        if (normalized.contains(TextUtils.normalize(MANAGING_DIRECTOR_LABEL))) {
            return MANAGING_DIRECTOR_LABEL;
        }
        if (normalized.contains(TextUtils.normalize(CHIEF_EXECUTIVE_LABEL))) {
            return CHIEF_EXECUTIVE_LABEL;
        }

        return cleanedRole;
    }

    private String extractLeaderInn(WebDriver driver, String personHref) {
        if (personHref == null || personHref.isBlank()) {
            return "";
        }

        String currentUrl = driver.getCurrentUrl();
        try {
            driver.get(personHref);
            WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
            return extractInnFromText(safeGetPageText(driver));
        } catch (Exception exception) {
            LOGGER.warning("Rusprofile person INN parsing failed: " + exception.getMessage());
            return "";
        } finally {
            try {
                driver.get(currentUrl);
                WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
            } catch (Exception ignored) {
                // Best effort return to company card after person page parsing.
            }
        }
    }

    private String extractPersonHref(WebElement container, String fullName) {
        for (WebElement link : container.findElements(PERSON_LINKS)) {
            String href = TextUtils.removeExtraSpaces(link.getAttribute("href"));
            String text = TextUtils.removeExtraSpaces(link.getText());
            if (href.isBlank()) {
                continue;
            }
            if (text.equals(fullName) || TextUtils.containsIgnoreCase(text, fullName)) {
                return href;
            }
        }

        for (WebElement link : container.findElements(PERSON_LINKS)) {
            String href = TextUtils.removeExtraSpaces(link.getAttribute("href"));
            if (!href.isBlank()) {
                return href;
            }
        }

        return "";
    }

    private String extractInnFromText(String pageText) {
        Matcher matcher = INN_PATTERN.matcher(TextUtils.removeExtraSpaces(pageText));
        if (matcher.find()) {
            return matcher.group();
        }

        return "";
    }

    private String extractOfficialWebsite(WebDriver driver) {
        for (WebElement link : driver.findElements(ALL_LINKS)) {
            String href = TextUtils.removeExtraSpaces(link.getAttribute("href"));
            if (isExternalWebsite(href)) {
                return href;
            }
        }
        return "";
    }

    private boolean isExternalWebsite(String href) {
        return href != null
                && !href.isBlank()
                && (href.startsWith("http://") || href.startsWith("https://"))
                && !href.contains("rusprofile.ru")
                && !href.contains("javascript:")
                && !href.startsWith("mailto:")
                && !href.startsWith("tel:");
    }

    private boolean isCompanyCardLink(String href, String text) {
        String normalizedHref = TextUtils.safeLower(href);
        String normalizedText = TextUtils.normalize(text);
        return normalizedHref.contains("/id/")
                && !normalizedHref.contains("/search")
                && !normalizedText.contains("\u043d\u043e\u0432\u043e\u0441\u0442\u0438")
                && !normalizedText.contains("\u0430\u043d\u0430\u043b\u0438\u0442\u0438\u043a\u0430")
                && !normalizedText.isBlank();
    }

    private void searchCompanyViaHomePage(WebDriver driver, String companyName) {
        try {
            openHomePage(driver);
            Optional<WebElement> optionalSearchInput = WaitUtils.findOptional(driver, SEARCH_INPUT);
            if (optionalSearchInput.isEmpty()) {
                driver.get(buildSearchUrl(companyName));
                WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
                return;
            }

            WebElement searchInput = optionalSearchInput.get();
            searchInput.clear();
            searchInput.sendKeys(companyName);
            searchInput.submit();
            WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
        } catch (Exception exception) {
            driver.get(buildSearchUrl(companyName));
            WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
        }
    }

    private String buildSearchUrl(String companyName) {
        return String.format(
                RUSPROFILE_SEARCH_URL,
                URLEncoder.encode(TextUtils.removeExtraSpaces(companyName), StandardCharsets.UTF_8)
        );
    }

    private String safeGetPageText(WebDriver driver) {
        try {
            return TextUtils.removeExtraSpaces(driver.findElement(By.tagName("body")).getText());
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

    private record LeaderInfo(String roleTitle, String fullName, String personHref) {
    }
}
