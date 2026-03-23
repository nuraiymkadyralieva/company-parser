package org.example.companyparser.service;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.model.Company;
import org.example.companyparser.model.PersonRecord;
import org.example.companyparser.model.RusprofileCompanyInfo;
import org.example.companyparser.parser.RusprofileParser;
import org.example.companyparser.parser.WhoiswhoParser;
import org.example.companyparser.util.DeduplicationUtils;
import org.example.companyparser.util.LogUtils;
import org.example.companyparser.util.PersonNameExtractor;
import org.example.companyparser.util.TextUtils;
import org.openqa.selenium.WebDriver;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Обрабатывает компании по ролям: сначала одну роль по всем компаниям, затем следующую.
 */
public class ParserOrchestrator {

    private static final Logger LOGGER = LogUtils.getLogger(ParserOrchestrator.class);
    private final RusprofileParser rusprofileParser;
    private final WhoiswhoParser whoiswhoParser;
    private final AppConfig config;

    public ParserOrchestrator(
            RusprofileParser rusprofileParser,
            WhoiswhoParser whoiswhoParser,
            AppConfig config
    ) {
        this.rusprofileParser = rusprofileParser;
        this.whoiswhoParser = whoiswhoParser;
        this.config = config;
    }

    public List<PersonRecord> processCompanies(WebDriver driver, List<Company> companies) {
        List<String> sourceCompanies = extractSourceCompanies(companies);
        List<PersonRecord> result = new ArrayList<>();
        Map<String, RusprofileCompanyInfo> companyInfoMap = new LinkedHashMap<>();

        processChiefExecutives(driver, sourceCompanies, companyInfoMap, result);

        List<PersonRecord> deduplicated = DeduplicationUtils.deduplicate(result);
        LOGGER.info("Total records after deduplication: " + deduplicated.size());
        return deduplicated;
    }

    private void processChiefExecutives(
            WebDriver driver,
            List<String> sourceCompanies,
            Map<String, RusprofileCompanyInfo> companyInfoMap,
            List<PersonRecord> result
    ) {
        for (String sourceCompanyName : sourceCompanies) {
            try {
                LOGGER.info("Processing CEO for company: " + sourceCompanyName);
                RusprofileCompanyInfo companyInfo = rusprofileParser.parseCompany(driver, sourceCompanyName);
                companyInfoMap.put(sourceCompanyName, companyInfo);

                String ceoFullName = TextUtils.removeExtraSpaces(companyInfo.getCeoFullName());
                String ceoRoleTitle = TextUtils.removeExtraSpaces(companyInfo.getCeoRoleTitle());
                if (!PersonNameExtractor.looksLikePersonName(ceoFullName)) {
                    LOGGER.warning("CEO was not found for company: " + sourceCompanyName);
                    continue;
                }

                PersonRecord ceoRecord = new PersonRecord();
                ceoRecord.setCompany(sourceCompanyName);
                ceoRecord.setRole(ceoRoleTitle.isBlank() ? "Руководитель" : ceoRoleTitle);
                ceoRecord.setFullName(ceoFullName);
                ceoRecord.setBirthDate(findBirthDate(driver, ceoFullName));
                ceoRecord.setInn(TextUtils.removeExtraSpaces(companyInfo.getCeoInn()));

                result.add(ceoRecord);
                LOGGER.info("CEO record added for company: " + sourceCompanyName);
            } catch (Exception exception) {
                LOGGER.warning("CEO processing failed for '" + sourceCompanyName + "': " + exception.getMessage());
            } finally {
                sleepQuietly(config.getBetweenCompaniesDelayMs());
            }
        }
    }

    private List<String> extractSourceCompanies(List<Company> companies) {
        List<String> result = new ArrayList<>();
        for (Company company : companies) {
            String sourceCompanyName = company == null ? "" : TextUtils.removeExtraSpaces(company.getName());
            if (!sourceCompanyName.isBlank()) {
                result.add(sourceCompanyName);
            }
        }
        return result;
    }

    private String findBirthDate(WebDriver driver, String fullName) {
        if (!PersonNameExtractor.looksLikePersonName(fullName)) {
            return "";
        }

        try {
            String birthDate = TextUtils.removeExtraSpaces(whoiswhoParser.findBirthDate(driver, fullName));
            if (birthDate.isBlank()) {
                LOGGER.info("Birth date was not found for: " + fullName);
            } else {
                LOGGER.info("Birth date found for: " + fullName + " -> " + birthDate);
            }
            return birthDate;
        } catch (Exception exception) {
            LOGGER.warning("Birth date lookup failed for '" + fullName + "': " + exception.getMessage());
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
