package org.example.companyparser.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.logging.Logger;

/**
 * Пишет компании с ошибками в текстовый файл.
 */
public class FailedCompanyWriter {

    private static final Logger LOGGER = LogUtils.getLogger(FailedCompanyWriter.class);

    public void reset(String outputPath) {
        Path path = Paths.get(outputPath);
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, "", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException exception) {
            throw new RuntimeException("Failed to initialize failed companies file: " + outputPath, exception);
        }
    }

    public void append(String outputPath, String companyName, String reason) {
        Path path = Paths.get(outputPath);
        String line = TextUtils.removeExtraSpaces(companyName)
                + " | "
                + TextUtils.removeExtraSpaces(reason)
                + System.lineSeparator();

        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            LOGGER.warning("Added company to " + path.getFileName() + ": " + companyName + " | " + reason);
        } catch (IOException exception) {
            throw new RuntimeException("Failed to append failed company: " + companyName, exception);
        }
    }

    public void append(String outputPath, String companyName, String registrationNumber, String reason) {
        Path path = Paths.get(outputPath);
        String line = TextUtils.removeExtraSpaces(companyName)
                + " | "
                + TextUtils.removeExtraSpaces(registrationNumber)
                + " | "
                + TextUtils.removeExtraSpaces(reason)
                + System.lineSeparator();

        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            LOGGER.warning("Added company to " + path.getFileName() + ": "
                    + companyName + " | " + registrationNumber + " | " + reason);
        } catch (IOException exception) {
            throw new RuntimeException("Failed to append failed company: " + companyName, exception);
        }
    }
}
