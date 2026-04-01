package org.example.companyparser.config;

import org.example.companyparser.util.LogUtils;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * Загружает конфигурацию приложения из application.properties.
 */
public class AppConfig {

    private static final Logger LOGGER = LogUtils.getLogger(AppConfig.class);
    private static final String CONFIG_FILE = "application.properties";

    private static final String DEFAULT_INPUT_FILE = "input/companies.xlsx";
    private static final String DEFAULT_OUTPUT_FILE = "output/result.xlsx";
    private static final String DEFAULT_FAILED_COMPANIES_FILE = "output/failed_companies.txt";
    private static final String DEFAULT_NON_ACTIVE_COMPANIES_FILE = "output/non_active_companies.txt";
    private static final int DEFAULT_MAX_COMPANIES = 10;
    private static final int DEFAULT_PAGE_LOAD_TIMEOUT_SECONDS = 20;
    private static final int DEFAULT_ELEMENT_WAIT_SECONDS = 10;
    private static final long DEFAULT_BETWEEN_COMPANIES_DELAY_MS = 1500L;
    private static final long DEFAULT_BETWEEN_PAGES_DELAY_MS = 800L;
    private static final boolean DEFAULT_HEADLESS = false;
    private static final String DEFAULT_RUSPROFILE_EMAIL = "";
    private static final String DEFAULT_RUSPROFILE_PASSWORD = "";

    private final String inputFile;
    private final String outputFile;
    private final String failedCompaniesFile;
    private final String nonActiveCompaniesFile;
    private final int maxCompanies;
    private final int pageLoadTimeoutSeconds;
    private final int elementWaitSeconds;
    private final long betweenCompaniesDelayMs;
    private final long betweenPagesDelayMs;
    private final boolean headless;
    private final String rusprofileEmail;
    private final String rusprofilePassword;

    private AppConfig(
            String inputFile,
            String outputFile,
            String failedCompaniesFile,
            String nonActiveCompaniesFile,
            int maxCompanies,
            int pageLoadTimeoutSeconds,
            int elementWaitSeconds,
            long betweenCompaniesDelayMs,
            long betweenPagesDelayMs,
            boolean headless,
            String rusprofileEmail,
            String rusprofilePassword
    ) {
        this.inputFile = inputFile;
        this.outputFile = outputFile;
        this.failedCompaniesFile = failedCompaniesFile;
        this.nonActiveCompaniesFile = nonActiveCompaniesFile;
        this.maxCompanies = maxCompanies;
        this.pageLoadTimeoutSeconds = pageLoadTimeoutSeconds;
        this.elementWaitSeconds = elementWaitSeconds;
        this.betweenCompaniesDelayMs = betweenCompaniesDelayMs;
        this.betweenPagesDelayMs = betweenPagesDelayMs;
        this.headless = headless;
        this.rusprofileEmail = rusprofileEmail;
        this.rusprofilePassword = rusprofilePassword;
    }

    public static AppConfig load() {
        Properties properties = new Properties();

        try (InputStream inputStream = AppConfig.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (inputStream != null) {
                properties.load(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
                LOGGER.info("Configuration loaded from " + CONFIG_FILE);
            } else {
                LOGGER.warning("Configuration file " + CONFIG_FILE + " was not found. Default values will be used.");
            }
        } catch (Exception exception) {
            LOGGER.warning("Failed to load configuration file. Default values will be used. Reason: " + exception.getMessage());
        }

        return new AppConfig(
                readString(properties, "app.inputFile", DEFAULT_INPUT_FILE),
                readString(properties, "app.outputFile", DEFAULT_OUTPUT_FILE),
                readString(properties, "app.failedCompaniesFile", DEFAULT_FAILED_COMPANIES_FILE),
                readString(properties, "app.nonActiveCompaniesFile", DEFAULT_NON_ACTIVE_COMPANIES_FILE),
                readInt(properties, "app.maxCompanies", DEFAULT_MAX_COMPANIES),
                readInt(properties, "app.pageLoadTimeoutSeconds", DEFAULT_PAGE_LOAD_TIMEOUT_SECONDS),
                readInt(properties, "app.elementWaitSeconds", DEFAULT_ELEMENT_WAIT_SECONDS),
                readLong(properties, "app.betweenCompaniesDelayMs", DEFAULT_BETWEEN_COMPANIES_DELAY_MS),
                readLong(properties, "app.betweenPagesDelayMs", DEFAULT_BETWEEN_PAGES_DELAY_MS),
                readBoolean(properties, "app.headless", DEFAULT_HEADLESS),
                readSecret(properties, "app.rusprofileEmail", "RUSPROFILE_EMAIL", DEFAULT_RUSPROFILE_EMAIL),
                readSecret(properties, "app.rusprofilePassword", "RUSPROFILE_PASSWORD", DEFAULT_RUSPROFILE_PASSWORD)
        );
    }

    public String getInputFile() {
        return inputFile;
    }

    public String getOutputFile() {
        return outputFile;
    }

    public String getFailedCompaniesFile() {
        return failedCompaniesFile;
    }

    public String getNonActiveCompaniesFile() {
        return nonActiveCompaniesFile;
    }

    public int getMaxCompanies() {
        return maxCompanies;
    }

    public int getPageLoadTimeoutSeconds() {
        return pageLoadTimeoutSeconds;
    }

    public int getElementWaitSeconds() {
        return elementWaitSeconds;
    }

    public long getBetweenCompaniesDelayMs() {
        return betweenCompaniesDelayMs;
    }

    public long getBetweenPagesDelayMs() {
        return betweenPagesDelayMs;
    }

    public boolean isHeadless() {
        return headless;
    }

    public String getRusprofileEmail() {
        return rusprofileEmail;
    }

    public String getRusprofilePassword() {
        return rusprofilePassword;
    }

    private static String readString(Properties properties, String key, String defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            LOGGER.info("Property " + key + " is missing. Default value will be used: " + defaultValue);
            return defaultValue;
        }
        return value.trim();
    }

    private static int readInt(Properties properties, String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            LOGGER.info("Property " + key + " is missing. Default value will be used: " + defaultValue);
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            LOGGER.warning("Property " + key + " has invalid integer value. Default value will be used: " + defaultValue);
            return defaultValue;
        }
    }

    private static long readLong(Properties properties, String key, long defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            LOGGER.info("Property " + key + " is missing. Default value will be used: " + defaultValue);
            return defaultValue;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException exception) {
            LOGGER.warning("Property " + key + " has invalid long value. Default value will be used: " + defaultValue);
            return defaultValue;
        }
    }

    private static boolean readBoolean(Properties properties, String key, boolean defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            LOGGER.info("Property " + key + " is missing. Default value will be used: " + defaultValue);
            return defaultValue;
        }
        return Boolean.parseBoolean(value.trim());
    }

    private static String readSecret(Properties properties, String propertyKey, String envKey, String defaultValue) {
        String propertyValue = properties.getProperty(propertyKey);
        if (propertyValue != null && !propertyValue.isBlank()) {
            return propertyValue.trim();
        }

        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            LOGGER.info("Environment variable " + envKey + " is set and will be used.");
            return envValue.trim();
        }

        return defaultValue;
    }
}
