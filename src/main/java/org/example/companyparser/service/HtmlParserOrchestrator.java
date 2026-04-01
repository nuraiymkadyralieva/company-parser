package org.example.companyparser.service;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.export.ExcelExporter;
import org.example.companyparser.model.Company;
import org.example.companyparser.model.PersonRecord;
import org.example.companyparser.model.RusprofileCompanyInfo;
import org.example.companyparser.parser.RusprofileHtmlParser;
import org.example.companyparser.util.DeduplicationUtils;
import org.example.companyparser.util.FailedCompanyWriter;
import org.example.companyparser.util.LogUtils;
import org.example.companyparser.util.TextUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class HtmlParserOrchestrator {

    private static final Logger LOGGER = LogUtils.getLogger(HtmlParserOrchestrator.class);
    private static final int EXPORT_BATCH_SIZE = 10;
    private static final int COOL_DOWN_BATCH_SIZE = 20;
    private static final long COOL_DOWN_DELAY_MS = 120_000L;
    private static final String DEFAULT_LEADER_ROLE = "\u0420\u0443\u043a\u043e\u0432\u043e\u0434\u0438\u0442\u0435\u043b\u044c";

    private final RusprofileHtmlParser rusprofileHtmlParser;
    private final ExcelExporter excelExporter;
    private final FailedCompanyWriter failedCompanyWriter;
    private final AppConfig config;

    public HtmlParserOrchestrator(
            RusprofileHtmlParser rusprofileHtmlParser,
            ExcelExporter excelExporter,
            FailedCompanyWriter failedCompanyWriter,
            AppConfig config
    ) {
        this.rusprofileHtmlParser = rusprofileHtmlParser;
        this.excelExporter = excelExporter;
        this.failedCompanyWriter = failedCompanyWriter;
        this.config = config;
    }

    public List<PersonRecord> processCompanies(List<Company> companies) {
        List<PersonRecord> result = new ArrayList<>();
        int processedCompanies = 0;
        failedCompanyWriter.reset(config.getFailedCompaniesFile());
        failedCompanyWriter.reset(config.getNonActiveCompaniesFile());

        for (Company company : companies) {
            String sourceCompanyName = company == null ? "" : TextUtils.removeExtraSpaces(company.getName());
            String registrationNumber = company == null ? "" : TextUtils.removeExtraSpaces(company.getRegistrationNumber());
            if (sourceCompanyName.isBlank() && registrationNumber.isBlank()) {
                continue;
            }

            try {
                LOGGER.info("Processing leader for company: " + sourceCompanyName + " | registration number: " + registrationNumber);
                RusprofileCompanyInfo companyInfo = rusprofileHtmlParser.parseCompany(sourceCompanyName, registrationNumber);
                String leaderName = TextUtils.removeExtraSpaces(companyInfo.getCeoFullName());
                if (leaderName.isBlank()) {
                    throw new IllegalStateException("Leader was not found");
                }

                PersonRecord record = new PersonRecord();
                record.setCompany(sourceCompanyName);
                record.setRegistrationNumber(registrationNumber);
                record.setRole(TextUtils.removeExtraSpaces(companyInfo.getCeoRoleTitle()).isBlank()
                        ? DEFAULT_LEADER_ROLE
                        : TextUtils.removeExtraSpaces(companyInfo.getCeoRoleTitle()));
                record.setFullName(leaderName);
                record.setInn(TextUtils.removeExtraSpaces(companyInfo.getCeoInn()));
                result.add(record);
                if (result.size() % EXPORT_BATCH_SIZE == 0) {
                    excelExporter.export(DeduplicationUtils.deduplicate(result), config.getOutputFile());
                    LOGGER.info("Intermediate Excel save completed after " + result.size() + " records");
                }
                LOGGER.info("Leader record added for company: " + sourceCompanyName);
            } catch (Exception exception) {
                String errorMessage = TextUtils.removeExtraSpaces(exception.getMessage());
                if (errorMessage.isBlank()) {
                    errorMessage = exception.getClass().getSimpleName();
                }
                LOGGER.warning("Leader processing failed for '" + sourceCompanyName + "': " + errorMessage);
                failedCompanyWriter.append(config.getFailedCompaniesFile(), sourceCompanyName, errorMessage);
            } finally {
                processedCompanies++;
                if (processedCompanies % COOL_DOWN_BATCH_SIZE == 0) {
                    LOGGER.info("Cooldown pause started after " + processedCompanies + " companies. Sleeping for 120 seconds.");
                    sleepQuietly(COOL_DOWN_DELAY_MS);
                }
                sleepQuietly(config.getBetweenCompaniesDelayMs());
            }
        }

        List<PersonRecord> deduplicated = DeduplicationUtils.deduplicate(result);
        excelExporter.export(deduplicated, config.getOutputFile());
        return deduplicated;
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
