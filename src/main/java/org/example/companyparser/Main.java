package org.example.companyparser;

import org.example.companyparser.config.AppConfig;
import org.example.companyparser.config.SeleniumConfig;
import org.example.companyparser.export.ExcelExporter;
import org.example.companyparser.model.Company;
import org.example.companyparser.model.PersonRecord;
import org.example.companyparser.parser.RusprofileParser;
import org.example.companyparser.parser.WhoiswhoParser;
import org.example.companyparser.service.ParserOrchestrator;
import org.example.companyparser.util.ExcelCompanyReader;
import org.example.companyparser.util.LogUtils;
import org.openqa.selenium.WebDriver;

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
        WebDriver driver = null;

        try {
            LOGGER.info("Starting Company Parser...");
            AppConfig config = AppConfig.load();
            LOGGER.info("Configuration loaded successfully.");
            LOGGER.info("Input file: " + config.getInputFile());
            LOGGER.info("Output file: " + config.getOutputFile());
            LOGGER.info("Headless mode: " + config.isHeadless());

            ExcelCompanyReader companyReader = new ExcelCompanyReader();
            List<Company> allCompanies = companyReader.readCompanies(config.getInputFile());

            if (allCompanies.isEmpty()) {
                LOGGER.warning("No companies found in input file. Program will stop.");
                return;
            }

            LOGGER.info("Number of companies before limit: " + allCompanies.size());
            List<Company> companies = limitCompanies(allCompanies, config.getMaxCompanies());
            LOGGER.info("Number of companies after limit: " + companies.size());

            LOGGER.info("Starting Chrome...");
            driver = SeleniumConfig.createDriver(config);

            RusprofileParser rusprofileParser = new RusprofileParser(config);
            WhoiswhoParser whoiswhoParser = new WhoiswhoParser(config);
            ParserOrchestrator orchestrator = new ParserOrchestrator(
                    rusprofileParser,
                    whoiswhoParser,
                    config
            );

            List<PersonRecord> records = orchestrator.processCompanies(driver, companies);

            LOGGER.info("Exporting result to Excel: " + config.getOutputFile());
            ExcelExporter exporter = new ExcelExporter();
            exporter.export(records, config.getOutputFile());

            LOGGER.info("Total results saved: " + records.size());
            LOGGER.info("Result file saved to: " + config.getOutputFile());
        } catch (Exception exception) {
            LOGGER.severe("Application finished with error: " + exception.getMessage());
        } finally {
            if (driver != null) {
                LOGGER.info("Closing browser...");
                driver.quit();
            }
        }
    }

    private static List<Company> limitCompanies(List<Company> companies, int maxCompanies) {
        if (maxCompanies <= 0 || companies.size() <= maxCompanies) {
            return companies;
        }

        return new ArrayList<>(companies.subList(0, maxCompanies));
    }
}
