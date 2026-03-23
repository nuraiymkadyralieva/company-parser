package org.example.companyparser.parser;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.model.PersonRecord;
import org.example.companyparser.model.RoleType;
import org.example.companyparser.util.LogUtils;
import org.example.companyparser.util.PersonNameExtractor;
import org.example.companyparser.util.TextUtils;
import org.example.companyparser.util.WaitUtils;
import org.openqa.selenium.By;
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
 * Ищет сотрудников по роли через Google-поиск с жёстким шаблоном запроса.
 */
public class CompanySiteParser {

    private static final Logger LOGGER = LogUtils.getLogger(CompanySiteParser.class);
    private static final String GOOGLE_SEARCH_URL = "https://www.google.com/search?q=%s";
    private static final By BODY = By.tagName("body");
    private static final Pattern PERSON_INN_PATTERN = Pattern.compile("(?<!\\d)\\d{12}(?!\\d)");

    private final AppConfig config;

    public CompanySiteParser(AppConfig config) {
        this.config = config;
    }

    public PersonRecord findRolePerson(WebDriver driver, String companyName, RoleType roleType, String ceoFullName) {
        if (roleType == null || roleType == RoleType.UNKNOWN || roleType == RoleType.CEO) {
            return null;
        }

        try {
            String query = buildRoleQuery(companyName, roleType);
            driver.get(buildGoogleSearchUrl(query));
            WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());

            String pageText = safeGetPageText(driver);
            String fullName = extractRoleFullName(pageText, companyName, roleType, ceoFullName);
            if (!PersonNameExtractor.looksLikePersonName(fullName)) {
                return null;
            }

            String inn = findInnForPerson(driver, companyName, roleType, fullName);

            PersonRecord record = new PersonRecord();
            record.setCompany(TextUtils.removeExtraSpaces(companyName));
            record.setRole(roleType.name());
            record.setFullName(TextUtils.removeExtraSpaces(fullName));
            record.setBirthDate("");
            record.setInn(TextUtils.removeExtraSpaces(inn));
            return record;
        } catch (Exception exception) {
            LOGGER.warning("Role search failed for '" + companyName + "', role '" + roleType.name() + "': " + exception.getMessage());
            return null;
        }
    }

    public String findPersonInn(WebDriver driver, String companyName, String roleLabel, String fullName) {
        if (!PersonNameExtractor.looksLikePersonName(fullName)) {
            return "";
        }

        try {
            String query = buildInnQuery(companyName, roleLabel, fullName);
            driver.get(buildGoogleSearchUrl(query));
            WaitUtils.waitPageReady(driver, config.getPageLoadTimeoutSeconds());
            return extractInn(safeGetPageText(driver));
        } catch (Exception exception) {
            LOGGER.warning("INN search failed for '" + fullName + "': " + exception.getMessage());
            return "";
        }
    }

    private String findInnForPerson(WebDriver driver, String companyName, RoleType roleType, String fullName) {
        return findPersonInn(driver, companyName, roleSearchLabel(roleType), fullName);
    }

    private String extractRoleFullName(String pageText, String companyName, RoleType roleType, String ceoFullName) {
        String cleanedText = TextUtils.removeExtraSpaces(pageText);
        if (cleanedText.isBlank()) {
            return "";
        }

        String normalizedText = TextUtils.normalize(cleanedText);
        String normalizedCeo = TextUtils.normalize(ceoFullName);
        String roleLabel = roleSearchLabel(roleType);
        String normalizedRole = TextUtils.normalize(roleLabel);
        String normalizedCompany = TextUtils.normalize(companyName);

        List<String> contexts = new ArrayList<>();
        contexts.addAll(extractContextsAround(cleanedText, normalizedText, normalizedRole, 220));
        contexts.addAll(extractContextsAround(cleanedText, normalizedText, normalizedCompany, 220));

        for (String line : cleanedText.split("\\R")) {
            String normalizedLine = TextUtils.normalize(line);
            if (normalizedLine.contains(normalizedRole)
                    || normalizedLine.contains(normalizedCompany)
                    || normalizedLine.contains("занимает")
                    || normalizedLine.contains("назначен")
                    || normalizedLine.contains("возглавляет")
                    || normalizedLine.contains("руководитель")) {
                contexts.add(line);
            }
        }

        for (String context : contexts) {
            String candidate = selectCandidateFromContext(context, normalizedCeo);
            if (!candidate.isBlank()) {
                return candidate;
            }
        }

        return "";
    }

    private List<String> extractContextsAround(String sourceText, String normalizedSourceText, String normalizedNeedle, int radius) {
        List<String> contexts = new ArrayList<>();
        if (normalizedNeedle.isBlank()) {
            return contexts;
        }

        int fromIndex = 0;
        while (fromIndex >= 0) {
            int matchIndex = normalizedSourceText.indexOf(normalizedNeedle, fromIndex);
            if (matchIndex < 0) {
                break;
            }

            contexts.add(TextUtils.safeSubstring(sourceText, matchIndex - radius, matchIndex + normalizedNeedle.length() + radius));
            fromIndex = matchIndex + normalizedNeedle.length();
        }

        return contexts;
    }

    private String selectCandidateFromContext(String context, String normalizedCeo) {
        List<String> candidates = PersonNameExtractor.extractAllCandidateNames(context);
        for (String candidate : candidates) {
            String normalizedCandidate = TextUtils.normalize(candidate);
            if (!normalizedCeo.isBlank() && normalizedCandidate.equals(normalizedCeo)) {
                continue;
            }
            if (PersonNameExtractor.looksLikePersonName(candidate)) {
                return candidate;
            }
        }

        return "";
    }

    private String extractInn(String pageText) {
        Matcher matcher = PERSON_INN_PATTERN.matcher(TextUtils.removeExtraSpaces(pageText));
        if (matcher.find()) {
            return matcher.group();
        }
        return "";
    }

    private String buildRoleQuery(String companyName, RoleType roleType) {
        return "\"" + TextUtils.removeExtraSpaces(companyName) + "\" + " +
                "\"" + roleSearchLabel(roleType) + "\" +" +
                "фио+ только фио без лишних слов если есть данные, не дублируй фио сео. " +
                "только фио человека нужной должности в этой компании. если нет данных ответь просто нет данных. " +
                "фио/нет данных.";
    }

    private String buildInnQuery(String companyName, String roleLabel, String fullName) {
        return "\"" + TextUtils.removeExtraSpaces(companyName) + "\" + " +
                "\"" + TextUtils.removeExtraSpaces(roleLabel) + "\" + " +
                "\"" + TextUtils.removeExtraSpaces(fullName) + "\" +" +
                "инн+ только инн без лишних слов если есть данные. если нет данных ответь просто нет данных. " +
                "инн/нет данных.";
    }

    private String roleSearchLabel(RoleType roleType) {
        return switch (roleType) {
            case HR_DIRECTOR -> "директор по персоналу";
            case HR_BP -> "HR Business Partner";
            case COMPENSATION_BENEFITS -> "компенсации и льготы";
            case ADMIN_DIRECTOR -> "административный директор";
            case CFO -> "финансовый директор";
            case LEGAL_HEAD -> "руководитель юридического отдела";
            case CEO -> "руководитель";
            default -> "";
        };
    }

    private String buildGoogleSearchUrl(String query) {
        return String.format(
                GOOGLE_SEARCH_URL,
                URLEncoder.encode(TextUtils.removeExtraSpaces(query), StandardCharsets.UTF_8)
        );
    }

    private String safeGetPageText(WebDriver driver) {
        try {
            WebElement body = driver.findElement(BODY);
            return TextUtils.removeExtraSpaces(body.getText());
        } catch (Exception exception) {
            return "";
        }
    }
}
