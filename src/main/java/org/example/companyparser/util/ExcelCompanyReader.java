package org.example.companyparser.util;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.example.companyparser.model.Company;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Читает компании из первого листа Excel.
 */
public class ExcelCompanyReader {

    private static final Logger LOGGER = LogUtils.getLogger(ExcelCompanyReader.class);
    private static final String COMPANY_COLUMN_NAME = "Компания";
    private static final String REGISTRATION_NUMBER_COLUMN_NAME = "Регистрационный номер";

    public List<Company> readCompanies(String filePath) {
        Path path = Paths.get(filePath);
        List<Company> companies = new ArrayList<>();

        if (!Files.exists(path)) {
            LOGGER.warning("Input file does not exist: " + filePath);
            return companies;
        }

        try (InputStream inputStream = Files.newInputStream(path);
             Workbook workbook = new XSSFWorkbook(inputStream)) {

            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                LOGGER.warning("Input Excel is empty: " + filePath);
                return companies;
            }

            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                LOGGER.warning("Header row is missing in input Excel: " + filePath);
                return companies;
            }

            int companyColumnIndex = findColumnIndex(headerRow, COMPANY_COLUMN_NAME);
            if (companyColumnIndex < 0) {
                throw new IllegalArgumentException("Column 'Компания' was not found in input file.");
            }

            int registrationNumberColumnIndex = findColumnIndex(headerRow, REGISTRATION_NUMBER_COLUMN_NAME);
            if (registrationNumberColumnIndex < 0) {
                throw new IllegalArgumentException("Column 'Регистрационный номер' was not found in input file.");
            }

            DataFormatter dataFormatter = new DataFormatter();
            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) {
                    continue;
                }

                Cell companyCell = row.getCell(companyColumnIndex);
                Cell registrationNumberCell = row.getCell(registrationNumberColumnIndex);
                String companyName = TextUtils.removeExtraSpaces(dataFormatter.formatCellValue(companyCell));
                String registrationNumber = TextUtils.removeExtraSpaces(dataFormatter.formatCellValue(registrationNumberCell));
                if (!companyName.isBlank() || !registrationNumber.isBlank()) {
                    companies.add(new Company(companyName, registrationNumber));
                }
            }
        } catch (IOException exception) {
            throw new RuntimeException("Failed to read input Excel: " + filePath, exception);
        }

        LOGGER.info("Companies loaded from Excel: " + companies.size());
        return companies;
    }

    private int findColumnIndex(Row headerRow, String expectedHeader) {
        DataFormatter dataFormatter = new DataFormatter();

        for (Cell cell : headerRow) {
            String value = TextUtils.removeExtraSpaces(dataFormatter.formatCellValue(cell));
            if (expectedHeader.equalsIgnoreCase(value)) {
                return cell.getColumnIndex();
            }
        }

        return -1;
    }
}