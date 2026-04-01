package org.example.companyparser.parser;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.model.RusprofileCompanyInfo;
import org.example.companyparser.util.HttpPageFetcher;
import org.example.companyparser.util.LogUtils;
import org.example.companyparser.util.PersonNameExtractor;
import org.example.companyparser.util.TextUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RusprofileHtmlParser {

    private static final Logger LOGGER = LogUtils.getLogger(RusprofileHtmlParser.class);

    private static final String RUSPROFILE_BASE_URL = "https://www.rusprofile.ru";
    private static final String RUSPROFILE_SEARCH_URL = RUSPROFILE_BASE_URL + "/search?query=%s";

    private static final String ACTIVE_STATUS = "\u0414\u0435\u0439\u0441\u0442\u0432\u0443\u044e\u0449\u0430\u044f \u043e\u0440\u0433\u0430\u043d\u0438\u0437\u0430\u0446\u0438\u044f";
    private static final String LIQUIDATED_STATUS = "\u041e\u0440\u0433\u0430\u043d\u0438\u0437\u0430\u0446\u0438\u044f \u043b\u0438\u043a\u0432\u0438\u0434\u0438\u0440\u043e\u0432\u0430\u043d\u0430";
    private static final String LIQUIDATED_SHORT_STATUS = "\u041b\u0438\u043a\u0432\u0438\u0434\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u0430\u044f";
    private static final String LIQUIDATION_STATUS = "\u0412 \u043f\u0440\u043e\u0446\u0435\u0441\u0441\u0435 \u043b\u0438\u043a\u0432\u0438\u0434\u0430\u0446\u0438\u0438";
    private static final String REORGANIZATION_STATUS = "\u0412 \u043f\u0440\u043e\u0446\u0435\u0441\u0441\u0435 \u0440\u0435\u043e\u0440\u0433\u0430\u043d\u0438\u0437\u0430\u0446\u0438\u0438";
    private static final String BANKRUPTCY_STATUS = "\u0412 \u043f\u0440\u043e\u0446\u0435\u0441\u0441\u0435 \u0431\u0430\u043d\u043a\u0440\u043e\u0442\u0441\u0442\u0432\u0430";
    private static final String UNKNOWN_STATUS = "\u0421\u0442\u0430\u0442\u0443\u0441 \u043d\u0435 \u043e\u043f\u0440\u0435\u0434\u0435\u043b\u0435\u043d";
    private static final String ORGANIZATION_MANAGER_ROLE = "\u0423\u043f\u0440\u0430\u0432\u043b\u044f\u044e\u0449\u0430\u044f \u043e\u0440\u0433\u0430\u043d\u0438\u0437\u0430\u0446\u0438\u044f";
    private static final String LEADER_LABEL = "\u0420\u0443\u043a\u043e\u0432\u043e\u0434\u0438\u0442\u0435\u043b\u044c";
    private static final String BOARD_CHAIR = "\u041f\u0440\u0435\u0434\u0441\u0435\u0434\u0430\u0442\u0435\u043b\u044c \u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u044f";
    private static final String PRESIDENT = "\u041f\u0440\u0435\u0437\u0438\u0434\u0435\u043d\u0442";
    private static final String GENERAL_DIRECTOR = "\u0413\u0435\u043d\u0435\u0440\u0430\u043b\u044c\u043d\u044b\u0439 \u0434\u0438\u0440\u0435\u043a\u0442\u043e\u0440";
    private static final String MANAGING_DIRECTOR = "\u0423\u043f\u0440\u0430\u0432\u043b\u044f\u044e\u0449\u0438\u0439 \u0434\u0438\u0440\u0435\u043a\u0442\u043e\u0440";
    private static final String CEO = "\u0413\u043b\u0430\u0432\u043d\u044b\u0439 \u0438\u0441\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u0439 \u0434\u0438\u0440\u0435\u043a\u0442\u043e\u0440";
    private static final String LIQUIDATION_CHAIR = "\u041f\u0440\u0435\u0434\u0441\u0435\u0434\u0430\u0442\u0435\u043b\u044c \u043b\u0438\u043a\u0432\u0438\u0434\u0430\u0446\u0438\u043e\u043d\u043d\u043e\u0439 \u043a\u043e\u043c\u0438\u0441\u0441\u0438\u0438";
    private static final String BANKRUPTCY_MANAGER = "\u041a\u043e\u043d\u043a\u0443\u0440\u0441\u043d\u044b\u0439 \u0443\u043f\u0440\u0430\u0432\u043b\u044f\u044e\u0449\u0438\u0439";

    private static final Pattern PERSON_INN_PATTERN = Pattern.compile("(?<!\\d)\\d{12}(?!\\d)");
    private static final Pattern COMPANY_INN_PATTERN = Pattern.compile("(?<!\\d)\\d{10}(?!\\d)");

    private final HttpPageFetcher pageFetcher;

    public RusprofileHtmlParser(AppConfig config) {
        this.pageFetcher = new HttpPageFetcher(Duration.ofSeconds(config.getPageLoadTimeoutSeconds()));
    }

    public void verifyAvailability() {
        fetch(RUSPROFILE_BASE_URL);
    }

    public RusprofileCompanyInfo parseCompany(String sourceCompanyName, String registrationNumber) {
        String cleanedRegistrationNumber = TextUtils.removeExtraSpaces(registrationNumber);
        if (cleanedRegistrationNumber.isBlank()) {
            throw new IllegalStateException("Registration number is missing");
        }

        String companyUrl = findCompanyCardUrl(cleanedRegistrationNumber);
        if (companyUrl.isBlank()) {
            throw new IllegalStateException("Rusprofile company card was not found for registration number: " + cleanedRegistrationNumber);
        }

        String companyHtml = fetch(companyUrl);
        Document companyDocument = Jsoup.parse(companyHtml, companyUrl);
        if (!companyHtml.contains(cleanedRegistrationNumber)) {
            throw new IllegalStateException("Rusprofile company card does not match registration number: " + cleanedRegistrationNumber);
        }

        RusprofileCompanyInfo info = new RusprofileCompanyInfo();
        info.setCompanyName(TextUtils.removeExtraSpaces(sourceCompanyName));
        info.setCompanyStatus(extractCompanyStatus(companyHtml));

        LeaderInfo leaderInfo = extractLeaderInfo(companyDocument);
        if (leaderInfo.name().isBlank()) {
            throw new IllegalStateException("Leader block was not parsed");
        }

        String leaderInn = "";
        if (!leaderInfo.link().isBlank()) {
            String leaderHtml = fetch(leaderInfo.link());
            leaderInn = extractInnFromLeaderPage(leaderHtml, leaderInfo.organizationManager());
        }

        info.setCeoRoleTitle(TextUtils.removeExtraSpaces(leaderInfo.role()));
        info.setCeoFullName(TextUtils.removeExtraSpaces(leaderInfo.name()));
        info.setCeoInn(TextUtils.removeExtraSpaces(leaderInn));
        info.setLeaderLink(TextUtils.removeExtraSpaces(leaderInfo.link()));
        info.setOrganizationManager(leaderInfo.organizationManager());
        return info;
    }

    private String findCompanyCardUrl(String registrationNumber) {
        try {
            String searchUrl = String.format(
                    RUSPROFILE_SEARCH_URL,
                    URLEncoder.encode(registrationNumber, StandardCharsets.UTF_8)
            );
            String html = fetch(searchUrl);
            Document document = Jsoup.parse(html, searchUrl);
            String directCompanyUrl = extractDirectCompanyUrl(document, registrationNumber);
            if (!directCompanyUrl.isBlank()) {
                return directCompanyUrl;
            }
            return extractCompanyUrlByRegistrationNumber(document, registrationNumber);
        } catch (Exception exception) {
            LOGGER.warning("Rusprofile search failed for registration number '" + registrationNumber + "': " + exception.getMessage());
            return "";
        }
    }

    private String extractDirectCompanyUrl(Document document, String registrationNumber) {
        Element canonical = document.selectFirst("link[rel=canonical]");
        if (canonical != null) {
            String href = toAbsoluteUrl(canonical.attr("href"));
            if (href.contains("/id/")) {
                return href;
            }
        }

        Element ogUrl = document.selectFirst("meta[property=og:url]");
        if (ogUrl != null) {
            String href = toAbsoluteUrl(ogUrl.attr("content"));
            if (href.contains("/id/")) {
                return href;
            }
        }

        return "";
    }

    private String extractCompanyUrlByRegistrationNumber(Document document, String registrationNumber) {
        Elements links = document.select("a[href*=/id/]");
        for (Element link : links) {
            String href = toAbsoluteUrl(link.attr("href"));
            if (href.isBlank() || !href.contains("/id/")) {
                continue;
            }

            Element container = firstNonNull(link.closest("div"), link.closest("article"), link.closest("li"), link.closest("section"));
            String text = TextUtils.removeExtraSpaces(container != null ? container.text() : link.text());
            if (text.isBlank()) {
                continue;
            }
            if (text.contains(registrationNumber)) {
                return href;
            }
        }

        return "";
    }

    private LeaderInfo extractLeaderInfo(Document document) {
        LeaderInfo organizationLeader = extractOrganizationLeader(document);
        if (!organizationLeader.name().isBlank()) {
            return organizationLeader;
        }

        LeaderInfo personLeader = extractPersonLeader(document);
        if (!personLeader.name().isBlank()) {
            return personLeader;
        }

        return new LeaderInfo("", "", "", false);
    }

    private LeaderInfo extractOrganizationLeader(Document document) {
        Elements blocks = document.select("div, section, article, li, dl");
        LeaderInfo bestMatch = new LeaderInfo("", "", "", false);
        int bestBlockLength = Integer.MAX_VALUE;

        for (Element block : blocks) {
            String blockText = TextUtils.removeExtraSpaces(block.text());
            if (!TextUtils.normalize(blockText).contains(TextUtils.normalize(ORGANIZATION_MANAGER_ROLE))) {
                continue;
            }

            for (Element link : block.select("a[href*=/id/]")) {
                String name = TextUtils.removeExtraSpaces(link.text());
                String href = toAbsoluteUrl(link.attr("href"));
                if (name.isBlank() || href.isBlank() || !looksLikeCompanyName(name)) {
                    continue;
                }

                int blockLength = blockText.length();
                if (blockLength < bestBlockLength) {
                    bestBlockLength = blockLength;
                    bestMatch = new LeaderInfo(ORGANIZATION_MANAGER_ROLE, name, href, true);
                }
            }
        }

        return bestMatch;
    }

    private LeaderInfo extractPersonLeader(Document document) {
        LeaderInfo bestMatch = new LeaderInfo("", "", "", false);
        int bestBlockLength = Integer.MAX_VALUE;

        Elements blocks = document.select("div, section, article, li, dl");
        for (Element block : blocks) {
            String text = TextUtils.removeExtraSpaces(block.text());
            if (!looksLikeLeaderContext(text) || text.length() < 10 || text.length() > 1200) {
                continue;
            }
            if (TextUtils.normalize(text).contains(TextUtils.normalize(ORGANIZATION_MANAGER_ROLE))) {
                continue;
            }

            String fullName = extractLeaderNameFromBlock(block, text);
            if (fullName.isBlank()) {
                continue;
            }

            String role = extractRoleTitle(text, fullName);
            String leaderLink = extractLeaderLinkFromBlock(block, fullName);
            if (leaderLink.isBlank()) {
                leaderLink = extractLeaderLinkFromDocument(document, fullName);
            }

            if (text.length() < bestBlockLength) {
                bestBlockLength = text.length();
                bestMatch = new LeaderInfo(role, fullName, leaderLink, false);
            }
        }

        return bestMatch;
    }

    private String extractLeaderNameFromBlock(Element block, String blockText) {
        Element exactPersonLink = findPersonLink(block, true);
        if (exactPersonLink != null) {
            return TextUtils.removeExtraSpaces(exactPersonLink.text());
        }

        Element fallbackPersonLink = findPersonLink(block, false);
        if (fallbackPersonLink != null) {
            return TextUtils.removeExtraSpaces(fallbackPersonLink.text());
        }

        String bestName = "";
        for (String roleKeyword : leaderRoleKeywords()) {
            String candidate = PersonNameExtractor.extractBestNameNearPosition(blockText, roleKeyword);
            if (PersonNameExtractor.looksLikePersonName(candidate)) {
                bestName = candidate;
                break;
            }
        }

        if (!bestName.isBlank()) {
            return bestName;
        }

        List<String> names = PersonNameExtractor.extractAllCandidateNames(blockText);
        return names.isEmpty() ? "" : names.get(0);
    }

    private String extractLeaderLinkFromBlock(Element block, String fullName) {
        if (fullName.isBlank()) {
            return "";
        }

        for (Element link : block.select("a[href]")) {
            String linkText = TextUtils.removeExtraSpaces(link.text());
            if (!linkText.equals(fullName)) {
                continue;
            }
            String href = toAbsoluteUrl(link.attr("href"));
            if (href.contains("/person/")) {
                return href;
            }
        }

        for (Element link : block.select("a[href]")) {
            String linkText = TextUtils.removeExtraSpaces(link.text());
            if (!linkText.equals(fullName)) {
                continue;
            }
            String href = toAbsoluteUrl(link.attr("href"));
            if (!href.contains("/id/")) {
                return href;
            }
        }

        return "";
    }

    private String extractLeaderLinkFromDocument(Document document, String fullName) {
        if (fullName.isBlank()) {
            return "";
        }

        for (Element link : document.select("a[href*=/person/]")) {
            if (TextUtils.removeExtraSpaces(link.text()).equals(fullName)) {
                return toAbsoluteUrl(link.attr("href"));
            }
        }

        return "";
    }

    private Element findPersonLink(Element block, boolean strictPersonHref) {
        for (Element link : block.select("a[href]")) {
            String linkText = TextUtils.removeExtraSpaces(link.text());
            if (!PersonNameExtractor.looksLikePersonName(linkText)) {
                continue;
            }

            String href = toAbsoluteUrl(link.attr("href"));
            if (strictPersonHref) {
                if (href.contains("/person/")) {
                    return link;
                }
                continue;
            }

            if (!href.contains("/id/")) {
                return link;
            }
        }

        return null;
    }

    private List<String> leaderRoleKeywords() {
        return List.of(
                LEADER_LABEL,
                GENERAL_DIRECTOR,
                MANAGING_DIRECTOR,
                PRESIDENT,
                BOARD_CHAIR,
                CEO,
                LIQUIDATION_CHAIR,
                BANKRUPTCY_MANAGER
        );
    }

    private boolean looksLikeLeaderContext(String text) {
        String normalized = TextUtils.normalize(text);
        return normalized.contains(TextUtils.normalize(LEADER_LABEL))
                || normalized.contains(TextUtils.normalize(BOARD_CHAIR))
                || normalized.contains(TextUtils.normalize(PRESIDENT))
                || normalized.contains(TextUtils.normalize(GENERAL_DIRECTOR))
                || normalized.contains(TextUtils.normalize(MANAGING_DIRECTOR))
                || normalized.contains(TextUtils.normalize(CEO))
                || normalized.contains(TextUtils.normalize(LIQUIDATION_CHAIR))
                || normalized.contains(TextUtils.normalize(BANKRUPTCY_MANAGER));
    }

    private String extractRoleTitle(String contextText, String fullName) {
        for (String rawLine : contextText.split("\\R")) {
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
            if (TextUtils.normalize(line).equals(TextUtils.normalize(LEADER_LABEL))) {
                continue;
            }
            return line;
        }
        return LEADER_LABEL;
    }

    private String extractInnFromLeaderPage(String html, boolean organizationManager) {
        String pageText = TextUtils.removeExtraSpaces(Jsoup.parse(html).text());
        if (pageText.isBlank()) {
            return "";
        }

        return organizationManager
                ? extractInnByPriority(pageText, COMPANY_INN_PATTERN, PERSON_INN_PATTERN)
                : extractInnByPriority(pageText, PERSON_INN_PATTERN, COMPANY_INN_PATTERN);
    }

    private String extractInnByPriority(String pageText, Pattern primaryPattern, Pattern fallbackPattern) {
        Matcher primaryMatcher = primaryPattern.matcher(pageText);
        if (primaryMatcher.find()) {
            return primaryMatcher.group();
        }

        Matcher fallbackMatcher = fallbackPattern.matcher(pageText);
        if (fallbackMatcher.find()) {
            return fallbackMatcher.group();
        }

        return "";
    }

    private String extractCompanyStatus(String html) {
        String normalizedHtml = TextUtils.normalize(html);
        if (normalizedHtml.contains(TextUtils.normalize(LIQUIDATION_STATUS))) {
            return LIQUIDATION_STATUS;
        }
        if (normalizedHtml.contains(TextUtils.normalize(REORGANIZATION_STATUS))) {
            return REORGANIZATION_STATUS;
        }
        if (normalizedHtml.contains(TextUtils.normalize(BANKRUPTCY_STATUS))) {
            return BANKRUPTCY_STATUS;
        }
        if (normalizedHtml.contains(TextUtils.normalize(LIQUIDATED_STATUS))) {
            return LIQUIDATED_STATUS;
        }
        if (normalizedHtml.contains(TextUtils.normalize(LIQUIDATED_SHORT_STATUS))) {
            return LIQUIDATED_SHORT_STATUS;
        }
        if (normalizedHtml.contains(TextUtils.normalize(ACTIVE_STATUS))) {
            return ACTIVE_STATUS;
        }

        return ACTIVE_STATUS;
    }

    private boolean looksLikeCompanyName(String value) {
        String normalized = TextUtils.normalize(value);
        return normalized.contains("\u043e\u043e\u043e")
                || normalized.contains("\u0430\u043e")
                || normalized.contains("\u043f\u0430\u043e")
                || normalized.contains("\u043e\u0430\u043e")
                || normalized.contains("\u0437\u0430\u043e")
                || normalized.contains("\u043d\u0430\u043e")
                || normalized.contains("\u0438\u043f");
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

    private String toAbsoluteUrl(String href) {
        String cleanedHref = TextUtils.removeExtraSpaces(href);
        if (cleanedHref.isBlank()) {
            return "";
        }
        if (cleanedHref.startsWith("http://") || cleanedHref.startsWith("https://")) {
            return cleanedHref;
        }
        if (cleanedHref.startsWith("/")) {
            return RUSPROFILE_BASE_URL + cleanedHref;
        }
        return RUSPROFILE_BASE_URL + "/" + cleanedHref;
    }

    private String extractPrimaryCompanyAreaText(Document document) {
        Element heading = firstNonNull(
                document.selectFirst("h1"),
                document.selectFirst("[itemprop=name]"),
                document.selectFirst(".company-name"),
                document.selectFirst(".page-title")
        );
        if (heading == null) {
            return "";
        }

        List<Element> candidates = new ArrayList<>();
        candidates.add(heading);
        candidates.add(heading.parent());
        candidates.add(heading.closest("header"));
        candidates.add(heading.closest("section"));
        candidates.add(heading.closest("article"));
        candidates.add(heading.closest("div"));

        for (Element candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            String text = extractTopAreaText(candidate);
            if (text.isBlank()) {
                continue;
            }
            if (containsExactStatus(text, ACTIVE_STATUS)
                    || containsExactStatus(text, LIQUIDATION_STATUS)
                    || containsExactStatus(text, REORGANIZATION_STATUS)
                    || containsExactStatus(text, BANKRUPTCY_STATUS)
                    || containsExactStatus(text, LIQUIDATED_STATUS)
                    || containsExactStatus(text, LIQUIDATED_SHORT_STATUS)) {
                return text;
            }
        }

        return "";
    }

    private String extractTopAreaText(Element element) {
        String text = TextUtils.removeExtraSpaces(element.text());
        if (text.isBlank()) {
            return "";
        }

        String[] lines = text.split("\\R");
        StringBuilder topLines = new StringBuilder();
        int limit = Math.min(lines.length, 6);
        for (int index = 0; index < limit; index++) {
            String line = TextUtils.removeExtraSpaces(lines[index]);
            if (line.isBlank()) {
                continue;
            }
            if (!topLines.isEmpty()) {
                topLines.append('\n');
            }
            topLines.append(line);
        }

        return TextUtils.removeExtraSpaces(topLines.toString());
    }

    private boolean containsExactStatus(String text, String status) {
        String normalizedText = TextUtils.normalize(text);
        String normalizedStatus = TextUtils.normalize(status);
        return normalizedText.contains(normalizedStatus);
    }

    @SafeVarargs
    private final <T> T firstNonNull(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private record LeaderInfo(String role, String name, String link, boolean organizationManager) {
    }
}
