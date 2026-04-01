package org.example.companyparser;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.export.ExcelExporter;
import org.example.companyparser.model.Company;
import org.example.companyparser.model.PersonRecord;
import org.example.companyparser.parser.RusprofileHtmlParser;
import org.example.companyparser.service.HtmlParserOrchestrator;
import org.example.companyparser.util.ExcelCompanyReader;
import org.example.companyparser.util.FailedCompanyWriter;
import org.example.companyparser.util.LogUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Финальная точка входа приложения.
 * Загружает конфигурацию, запускает pipeline парсинга и сохраняет итоговый Excel.
 */
public class Main {

    private static final Logger LOGGER = LogUtils.getLogger(Main.class);

    public static void main(String[] args) {
        try {
            LOGGER.info("Starting Company Parser...");
            AppConfig config = AppConfig.load();
            LOGGER.info("Configuration loaded successfully.");
            LOGGER.info("Input file: " + config.getInputFile());
            LOGGER.info("Output file: " + config.getOutputFile());
            LOGGER.info("Failed companies file: " + config.getFailedCompaniesFile());
            LOGGER.info("Non-active companies file: " + config.getNonActiveCompaniesFile());

            ExcelCompanyReader companyReader = new ExcelCompanyReader();
            List<Company> allCompanies = companyReader.readCompanies(config.getInputFile());

            if (allCompanies.isEmpty()) {
                LOGGER.warning("No companies found in input file. Program will stop.");
                return;
            }

            LOGGER.info("Number of companies before limit: " + allCompanies.size());
            List<Company> companies = limitCompanies(allCompanies, config.getMaxCompanies());
            LOGGER.info("Number of companies after limit: " + companies.size());

            ExcelExporter exporter = new ExcelExporter();
            FailedCompanyWriter failedCompanyWriter = new FailedCompanyWriter();
            RusprofileHtmlParser rusprofileParser = new RusprofileHtmlParser(config);
            LOGGER.info("Checking Rusprofile availability before processing...");
            try {
                rusprofileParser.verifyAvailability();
                LOGGER.info("Rusprofile is available. Starting processing.");
            } catch (Exception exception) {
                LOGGER.warning("Rusprofile availability check failed, continuing anyway: " + exception.getMessage());
            }
            HtmlParserOrchestrator orchestrator = new HtmlParserOrchestrator(
                    rusprofileParser,
                    exporter,
                    failedCompanyWriter,
                    config
            );

            List<PersonRecord> records = orchestrator.processCompanies(companies);

            LOGGER.info("Total results saved: " + records.size());
            LOGGER.info("Result file saved to: " + config.getOutputFile());
        } catch (Exception exception) {
            LOGGER.severe("Application finished with error: " + exception.getMessage());
        }
    }

    private static List<Company> limitCompanies(List<Company> companies, int maxCompanies) {
        if (maxCompanies <= 0 || companies.size() <= maxCompanies) {
            return companies;
        }

        return new ArrayList<>(companies.subList(0, maxCompanies));
    }
}
