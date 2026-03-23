package org.example.companyparser.matcher;

import org.example.companyparser.model.RoleType;
import org.example.companyparser.util.TextUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Сопоставляет текст должности с одной из целевых ролей проекта.
 */
public class RoleMatcher {

    private final Map<RoleType, List<String>> roleSynonyms;
    private final Map<RoleType, List<String>> weakRoleSynonyms;

    public RoleMatcher() {
        this.roleSynonyms = buildRoleSynonyms();
        this.weakRoleSynonyms = buildWeakRoleSynonyms();
    }

    public RoleType match(String rawPosition) {
        String normalizedPosition = TextUtils.normalize(rawPosition);
        if (normalizedPosition.isBlank()) {
            return RoleType.UNKNOWN;
        }

        RoleType strongMatch = findBestMatch(normalizedPosition, roleSynonyms);
        if (strongMatch != RoleType.UNKNOWN) {
            return strongMatch;
        }

        if (looksTooGeneric(normalizedPosition)) {
            return RoleType.UNKNOWN;
        }

        return findBestMatch(normalizedPosition, weakRoleSynonyms);
    }

    public Map<RoleType, List<String>> getRoleSynonyms() {
        return Collections.unmodifiableMap(roleSynonyms);
    }

    public List<String> synonymsFor(RoleType roleType) {
        return roleSynonyms.getOrDefault(roleType, List.of());
    }

    public boolean containsRoleKeyword(String text) {
        return !findMatchedKeywords(text).isEmpty();
    }

    public List<String> findMatchedKeywords(String text) {
        String normalizedText = TextUtils.normalize(text);
        if (normalizedText.isBlank()) {
            return List.of();
        }

        List<String> matchedKeywords = new ArrayList<>();
        for (List<String> synonyms : roleSynonyms.values()) {
            for (String synonym : synonyms) {
                String normalizedSynonym = TextUtils.normalize(synonym);
                if (normalizedText.contains(normalizedSynonym)) {
                    matchedKeywords.add(synonym);
                }
            }
        }

        for (List<String> synonyms : weakRoleSynonyms.values()) {
            for (String synonym : synonyms) {
                String normalizedSynonym = TextUtils.normalize(synonym);
                if (normalizedText.contains(normalizedSynonym) && !matchedKeywords.contains(synonym)) {
                    matchedKeywords.add(synonym);
                }
            }
        }

        return matchedKeywords;
    }

    public List<String> getAllSynonyms() {
        List<String> result = new ArrayList<>();
        for (List<String> synonyms : roleSynonyms.values()) {
            result.addAll(synonyms);
        }
        for (List<String> synonyms : weakRoleSynonyms.values()) {
            result.addAll(synonyms);
        }
        return result;
    }

    private RoleType findBestMatch(String normalizedPosition, Map<RoleType, List<String>> synonymsMap) {
        RoleType bestRole = RoleType.UNKNOWN;
        int bestScore = 0;

        for (Map.Entry<RoleType, List<String>> entry : synonymsMap.entrySet()) {
            for (String synonym : entry.getValue()) {
                String normalizedSynonym = TextUtils.normalize(synonym);
                int score = scoreMatch(normalizedPosition, normalizedSynonym);
                if (score > bestScore) {
                    bestScore = score;
                    bestRole = entry.getKey();
                }
            }
        }

        return bestRole;
    }

    private int scoreMatch(String normalizedPosition, String normalizedSynonym) {
        if (normalizedPosition.equals(normalizedSynonym)) {
            return 300 + normalizedSynonym.length();
        }
        if (normalizedPosition.startsWith(normalizedSynonym) || normalizedPosition.endsWith(normalizedSynonym)) {
            return 220 + normalizedSynonym.length();
        }
        if (normalizedPosition.contains(normalizedSynonym)) {
            return 150 + normalizedSynonym.length();
        }
        return 0;
    }

    private boolean looksTooGeneric(String normalizedPosition) {
        List<String> genericWords = List.of(
                "правление",
                "финансы",
                "финансовый блок",
                "юридический блок",
                "legal",
                "finance",
                "hr",
                "персонал",
                "administration"
        );

        for (String genericWord : genericWords) {
            if (normalizedPosition.equals(genericWord) || normalizedPosition.startsWith(genericWord + " ")) {
                return true;
            }
        }

        return false;
    }

    private Map<RoleType, List<String>> buildRoleSynonyms() {
        Map<RoleType, List<String>> synonyms = new EnumMap<>(RoleType.class);

        synonyms.put(RoleType.CEO, List.of(
                "генеральный директор",
                "гендиректор",
                "ceo",
                "chief executive officer",
                "президент",
                "председатель правления",
                "управляющий директор",
                "исполнительный директор"
        ));

        synonyms.put(RoleType.HR_DIRECTOR, List.of(
                "hr директор",
                "hr-директор",
                "директор по персоналу",
                "директор по управлению персоналом",
                "head of hr",
                "hr director",
                "chief human resources officer"
        ));

        synonyms.put(RoleType.HR_BP, List.of(
                "hr business partner",
                "hrbp",
                "бизнес-партнер по персоналу",
                "партнер по персоналу",
                "hr бизнес-партнер"
        ));

        synonyms.put(RoleType.COMPENSATION_BENEFITS, List.of(
                "менеджер по компенсациям и льготам",
                "compensation and benefits",
                "c&b",
                "c&b manager",
                "специалист по компенсациям и льготам",
                "compensation & benefits"
        ));

        synonyms.put(RoleType.ADMIN_DIRECTOR, List.of(
                "административный директор",
                "директор по административным вопросам",
                "director of administration",
                "head of administration",
                "руководитель аппарата"
        ));

        synonyms.put(RoleType.CFO, List.of(
                "финансовый директор",
                "cfo",
                "chief financial officer",
                "директор по финансам",
                "finance director",
                "главный бухгалтер"
        ));

        synonyms.put(RoleType.LEGAL_HEAD, List.of(
                "руководитель юридического отдела",
                "начальник юридического отдела",
                "директор по правовым вопросам",
                "head of legal",
                "legal director",
                "chief legal officer",
                "правовое обеспечение"
        ));

        return synonyms;
    }

    private Map<RoleType, List<String>> buildWeakRoleSynonyms() {
        Map<RoleType, List<String>> synonyms = new EnumMap<>(RoleType.class);

        synonyms.put(RoleType.CEO, List.of(
                "директор",
                "руководитель компании"
        ));
        synonyms.put(RoleType.HR_DIRECTOR, List.of(
                "управление персоналом",
                "персонал"
        ));
        synonyms.put(RoleType.HR_BP, List.of(
                "hr partner"
        ));
        synonyms.put(RoleType.COMPENSATION_BENEFITS, List.of(
                "компенсации и льготы"
        ));
        synonyms.put(RoleType.ADMIN_DIRECTOR, List.of(
                "административные вопросы"
        ));
        synonyms.put(RoleType.CFO, List.of(
                "финансы",
                "финансовый блок"
        ));
        synonyms.put(RoleType.LEGAL_HEAD, List.of(
                "юридический отдел",
                "правовые вопросы"
        ));

        return synonyms;
    }
}
