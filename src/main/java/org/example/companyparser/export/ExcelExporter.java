package org.example.companyparser.export;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.example.companyparser.model.PersonRecord;
import org.example.companyparser.util.LogUtils;
import org.example.companyparser.util.TextUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.logging.Logger;

/**
 * Экспортирует итоговые записи в Excel.
 */
public class ExcelExporter {

    private static final Logger LOGGER = LogUtils.getLogger(ExcelExporter.class);

    public void export(List<PersonRecord> records, String outputPath) {
        Path path = Paths.get(outputPath);

        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
        } catch (IOException exception) {
            throw new RuntimeException("Failed to create output directory: " + outputPath, exception);
        }

        try (XSSFWorkbook workbook = new XSSFWorkbook();
             OutputStream outputStream = Files.newOutputStream(path)) {

            XSSFSheet sheet = workbook.createSheet("Result");
            createHeader(sheet);
            fillRows(sheet, records);
            autosizeColumns(sheet);
            workbook.write(outputStream);
            LOGGER.info("Excel export completed: " + outputPath + ", records: " + records.size());
        } catch (IOException exception) {
            throw new RuntimeException("Failed to export Excel file: " + outputPath, exception);
        }
    }

    private void createHeader(XSSFSheet sheet) {
        Row headerRow = sheet.createRow(0);
        headerRow.createCell(0).setCellValue("Company");
        headerRow.createCell(1).setCellValue("RegistrationNumber");
        headerRow.createCell(2).setCellValue("Position");
        headerRow.createCell(3).setCellValue("FullName");
        headerRow.createCell(4).setCellValue("INN");
    }

    private void fillRows(XSSFSheet sheet, List<PersonRecord> records) {
        for (int i = 0; i < records.size(); i++) {
            PersonRecord record = records.get(i);
            Row row = sheet.createRow(i + 1);

            createCell(row, 0, record.getCompany());
            createCell(row, 1, record.getRegistrationNumber());
            createCell(row, 2, translateRole(record.getRole()));
            createCell(row, 3, record.getFullName());
            createCell(row, 4, record.getInn());
        }
    }

    private void createCell(Row row, int cellIndex, String value) {
        Cell cell = row.createCell(cellIndex);
        cell.setCellValue(value == null ? "" : value);
    }

    private void autosizeColumns(XSSFSheet sheet) {
        for (int columnIndex = 0; columnIndex <= 4; columnIndex++) {
            sheet.autoSizeColumn(columnIndex);
        }
    }

    private String translateRole(String role) {
        String cleanedRole = TextUtils.removeExtraSpaces(role);
        if (cleanedRole.isBlank()) {
            return "";
        }

        return switch (cleanedRole) {
            case "CEO" -> "Руководитель";
            case "HR_DIRECTOR" -> "Директор по персоналу";
            case "HR_BP" -> "HR Business Partner";
            case "COMPENSATION_BENEFITS" -> "Компенсации и льготы";
            case "ADMIN_DIRECTOR" -> "Административный директор";
            case "CFO" -> "Финансовый директор";
            case "LEGAL_HEAD" -> "Руководитель юридического отдела";
            case "UNKNOWN" -> "";
            default -> cleanedRole;
        };
    }
}