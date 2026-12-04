package com.cnc.calculator.revisor.model;

import java.util.ArrayList;
import java.util.List;

public class AuditFinding {

    public enum Category {
        EMPTY_OR_STUB,
        TRAILING_CODE,
        EXACT_CODE_DUP,
        SAME_PART_DUP,
        TYPO_OR_GEOMETRY_DUP,
        FALSE_DUP_WARNING,
        SERVICE_OR_TEMP,
        PROTECTED_INFO
    }

    public final Category category;
    public final String title;
    public final String reason;
    public final int similarityPercent; // -1 if not applicable
    public final List<CncProgram> programs = new ArrayList<>();
    public final List<String> recommendedDeleteIds = new ArrayList<>();

    public AuditFinding(Category category, String title, String reason, int similarityPercent) {
        this.category = category;
        this.title = title;
        this.reason = reason;
        this.similarityPercent = similarityPercent;
    }

    public String getBadgeText() {
        switch (category) {
            case EMPTY_OR_STUB:
                return "ПУСТАЯ / ЗАГЛУШКА";
            case TRAILING_CODE:
                return "КОД ПОСЛЕ ЗАВЕРШЕНИЯ";
            case EXACT_CODE_DUP:
                return "100% ДУБЛЬ КОДА";
            case SAME_PART_DUP:
                return "ДУБЛЬ / ВЕРСИЯ";
            case TYPO_OR_GEOMETRY_DUP:
                return "СКРЫТЫЙ ДУБЛЬ";
            case FALSE_DUP_WARNING:
                return "НЕ УДАЛЯТЬ (РАЗНЫЙ КОД)";
            case SERVICE_OR_TEMP:
                return "СЕРВИС / РАЗОВАЯ";
            case PROTECTED_INFO:
                return "ЗАЩИЩЕНО (МАКРОС)";
            default:
                return "ПРОВЕРКА";
        }
    }
}
