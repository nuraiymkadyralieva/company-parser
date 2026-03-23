package org.example.companyparser.util;

import org.example.companyparser.model.PersonRecord;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Утилиты для удаления дублей PersonRecord.
 */
public final class DeduplicationUtils {

    private DeduplicationUtils() {
    }

    public static List<PersonRecord> deduplicate(List<PersonRecord> records) {
        Map<String, PersonRecord> uniqueRecords = new LinkedHashMap<>();

        for (PersonRecord record : records) {
            if (record == null) {
                continue;
            }

            String key = buildKey(record);
            if (key.isBlank()) {
                continue;
            }

            PersonRecord existingRecord = uniqueRecords.get(key);
            if (existingRecord == null) {
                uniqueRecords.put(key, record);
            } else {
                merge(existingRecord, record);
            }
        }

        return new ArrayList<>(uniqueRecords.values());
    }

    private static String buildKey(PersonRecord record) {
        String company = TextUtils.normalize(record.getCompany());
        String role = TextUtils.normalize(record.getRole());
        String fullName = TextUtils.normalize(record.getFullName());
        String inn = TextUtils.normalize(record.getInn());

        if (company.isBlank() || role.isBlank()) {
            return "";
        }
        if (!fullName.isBlank()) {
            return company + "|" + role + "|" + fullName;
        }
        if (!inn.isBlank()) {
            return company + "|" + role + "|" + inn;
        }

        return "";
    }

    private static void merge(PersonRecord target, PersonRecord source) {
        if (TextUtils.removeExtraSpaces(target.getBirthDate()).isBlank()) {
            target.setBirthDate(TextUtils.removeExtraSpaces(source.getBirthDate()));
        }
        if (TextUtils.removeExtraSpaces(target.getInn()).isBlank()) {
            target.setInn(TextUtils.removeExtraSpaces(source.getInn()));
        }
    }
}