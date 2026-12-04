package com.cnc.calculator.revisor.engine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.AuditFinding;
import com.cnc.calculator.revisor.model.CncProgram;

public final class NcAnalyzer {

    private NcAnalyzer() {}

    public static AnalysisReport analyze(String fileName, List<CncProgram> programs) {
        AnalysisReport report = new AnalysisReport();
        report.fileName = fileName;
        report.programs.addAll(programs);

        for (CncProgram p : programs) {
            report.byId.put(p.programId, p);
            report.byNumber.put(p.programNumber, p);
        }

        // 1. Build call graph & mark protected programs (G65 P..., M98 P..., O9xxx, NEUDALAT, PROGREV)
        for (CncProgram caller : programs) {
            for (Integer targetNum : caller.callsPrograms) {
                CncProgram target = report.byNumber.get(targetNum);
                if (target != null) {
                    target.calledByPrograms.add(caller.programNumber);
                }
            }
        }

        List<CncProgram> protectedList = new ArrayList<>();
        for (CncProgram p : programs) {
            List<String> reasons = new ArrayList<>();
            if (!p.calledByPrograms.isEmpty()) {
                List<String> callers = new ArrayList<>();
                for (Integer num : p.calledByPrograms) {
                    CncProgram c = report.byNumber.get(num);
                    callers.add(c != null ? c.programId : ("O" + num));
                }
                reasons.add("вызывается из " + String.join(", ", callers) + " (G65/M98)");
            }
            String ut = p.title != null ? p.title.toUpperCase(Locale.US) : "";
            if (ut.contains("NEUDAL") || ut.contains("NE UDAL") || ut.contains("НЕУДАЛ")) {
                reasons.add("помечена «НЕ УДАЛЯТЬ»");
            }
            if (ut.contains("PROGREV") || ut.contains("ПРОГРЕВ")) {
                reasons.add("прогрев станка");
            }
            if (ut.contains("PARTIYA") || ut.contains("ПАРТИЯ")) {
                reasons.add("запуск серии");
            }
            if (p.programNumber >= 9000) {
                reasons.add("системный диапазон O9xxx");
            }
            if (!reasons.isEmpty()) {
                p.isProtected = true;
                p.protectedReason = String.join("; ", reasons);
                protectedList.add(p);
            }
        }
        report.countProtected = protectedList.size();

        // 2. Empty and Stub-before-M30 programs
        for (CncProgram p : programs) {
            if (p.isEmpty) {
                AuditFinding f = new AuditFinding(
                        AuditFinding.Category.EMPTY_OR_STUB,
                        p.programId + " — пустая программа",
                        "В программе нет ни одного рабочего перемещения или инструмента (" + p.totalLines + " стр.). Безопасна к удалению.",
                        -1
                );
                f.programs.add(p);
                if (!p.isProtected) f.recommendedDeleteIds.add(p.programId);
                report.findings.add(f);
                report.countEmptyOrStub++;
            } else if (p.isStubBeforeM30) {
                AuditFinding f = new AuditFinding(
                        AuditFinding.Category.EMPTY_OR_STUB,
                        p.programId + " — завершена до рабочего кода",
                        "Программа завершается до рабочего кода. Строк после M30 или M02: " + p.tailCodeLines + ".",
                        -1
                );
                f.programs.add(p);
                if (!p.isProtected) f.recommendedDeleteIds.add(p.programId);
                report.findings.add(f);
                report.countEmptyOrStub++;
            }
        }

        for (CncProgram p : programs) {
            if (p.tailCodeLines <= 0 || p.isStubBeforeM30) continue;
            AuditFinding finding = new AuditFinding(
                    AuditFinding.Category.TRAILING_CODE,
                    p.programId + " — код после завершения",
                    "Строк после M30 или M02: " + p.tailCodeLines + ". Проверьте этот участок перед правкой программы.",
                    -1
            );
            finding.programs.add(p);
            report.findings.add(finding);
            report.countWithDeadTail++;
        }

        // 3. Exact code duplicates (same normalized hash, non-empty)
        Map<String, List<CncProgram>> byHash = new LinkedHashMap<>();
        for (CncProgram p : programs) {
            if (p.isEmpty || p.isStubBeforeM30 || p.activeCodeLines < 5) continue;
            byHash.computeIfAbsent(p.normalizedCodeHash, k -> new ArrayList<>()).add(p);
        }

        Set<String> reportedPairs = new HashSet<>();
        for (List<CncProgram> group : byHash.values()) {
            if (group.size() > 1) {
                AuditFinding f = new AuditFinding(
                        AuditFinding.Category.EXACT_CODE_DUP,
                        "100% совпадение G-кода (" + group.size() + " шт.)",
                        "Рабочий G-код этих программ полностью идентичен (отличаются только пробелы или комментарии).",
                        100
                );
                f.programs.addAll(group);
                for (int i = 0; i < group.size(); i++) {
                    report.duplicateProgramIds.add(group.get(i).programId);
                    if (i > 0 && !group.get(i).isProtected) {
                        f.recommendedDeleteIds.add(group.get(i).programId);
                    }
                    for (int j = i + 1; j < group.size(); j++) {
                        reportedPairs.add(pairKey(group.get(i), group.get(j)));
                    }
                }
                report.findings.add(f);
                report.countExactDups += (group.size() - 1);
            }
        }

        // 4. Same drawing number + operation (and different operations/processes of same drawing)
        Map<String, List<CncProgram>> byDrawingAndOp = new LinkedHashMap<>();
        Map<String, List<CncProgram>> byDrawingOnly = new LinkedHashMap<>();
        for (CncProgram p : programs) {
            if (p.drawingDigits.length() >= 6) {
                String opKey = p.drawingDigits + "#" + p.operationTag;
                byDrawingAndOp.computeIfAbsent(opKey, k -> new ArrayList<>()).add(p);
                byDrawingOnly.computeIfAbsent(p.drawingDigits, k -> new ArrayList<>()).add(p);
            }
        }

        // Check pairs with same drawing digits + same operation
        for (List<CncProgram> group : byDrawingAndOp.values()) {
            if (group.size() < 2) continue;
            for (int i = 0; i < group.size(); i++) {
                for (int j = i + 1; j < group.size(); j++) {
                    CncProgram a = group.get(i);
                    CncProgram b = group.get(j);
                    String pk = pairKey(a, b);
                    if (reportedPairs.contains(pk)) continue;
                    reportedPairs.add(pk);

                    int sim = computeGeometrySimilarity(a, b);
                    boolean differentPrefix = !a.prefixFamily.isEmpty() && !b.prefixFamily.isEmpty()
                            && !a.prefixFamily.equals(b.prefixFamily);

                    if (differentPrefix && sim < 40) {
                        // Different part families sharing digits (e.g. ANTI vs VHLK) -> false duplicate warning
                        AuditFinding f = new AuditFinding(
                                AuditFinding.Category.FALSE_DUP_WARNING,
                                a.programId + " и " + b.programId + " — разные префиксы и код!",
                                "Похожие цифры чертежа (" + a.drawingDigits + "), но разные префиксы (" + a.prefixFamily + " / " + b.prefixFamily + ") и разная геометрия (" + sim + "%). Не удаляйте по имени.",
                                sim
                        );
                        f.programs.add(a);
                        f.programs.add(b);
                        report.findings.add(f);
                        continue;
                    }

                    if (sim < 22 && !a.isEmpty && !b.isEmpty && !a.isStubBeforeM30 && !b.isStubBeforeM30) {
                        // Same name & same op label, yet completely different geometry (e.g. O00147 vs O00191, O00128 vs O00231)
                        AuditFinding f = new AuditFinding(
                                AuditFinding.Category.FALSE_DUP_WARNING,
                                a.programId + " и " + b.programId + " — одинаковое название, РАЗНЫЙ код",
                                "Обе названы под одну операцию, но геометрия X/Z почти не совпадает (" + sim + "%). Вероятно, это разные стороны детали.",
                                sim
                        );
                        f.programs.add(a);
                        f.programs.add(b);
                        report.findings.add(f);
                    } else {
                        String reason;
                        CncProgram suggestedDelete = null;
                        if (b.isNewVariant && !a.isNewVariant) {
                            reason = b.programId + " помечена как новая версия (NOV/NOVAJ). Старую " + a.programId + " можно удалить.";
                            suggestedDelete = a;
                        } else if (a.isNewVariant && !b.isNewVariant) {
                            reason = a.programId + " помечена как новая версия (NOV/NOVAJ). Старую " + b.programId + " можно удалить.";
                            suggestedDelete = b;
                        } else if (a.tailCodeLines > 15 && b.tailCodeLines == 0) {
                            reason = "Одинаковая деталь и операция. В " + a.programId + " часть кода сброшена после M30 — вероятно, актуальна " + b.programId + ".";
                            suggestedDelete = a;
                        } else {
                            reason = "Одинаковый чертёж и операция (схожесть геометрии " + sim + "%). Сверьте код и удалите старую версию.";
                            suggestedDelete = a.programNumber < b.programNumber ? a : b;
                        }

                        AuditFinding f = new AuditFinding(
                                AuditFinding.Category.SAME_PART_DUP,
                                a.programId + " ↔ " + b.programId + " (" + a.getDisplayTitle() + ")",
                                reason,
                                sim
                        );
                        f.programs.add(a);
                        f.programs.add(b);
                        if (suggestedDelete != null && !suggestedDelete.isProtected) {
                            f.recommendedDeleteIds.add(suggestedDelete.programId);
                        }
                        report.duplicateProgramIds.add(a.programId);
                        report.duplicateProgramIds.add(b.programId);
                        report.findings.add(f);
                        report.countPartDups++;
                    }
                }
            }
        }

        // Check same drawing with bar-feed 1-setup vs multi-op versions (e.g., S PRUTKA vs 1OP/2OP/3OP)
        for (Map.Entry<String, List<CncProgram>> e : byDrawingOnly.entrySet()) {
            List<CncProgram> group = e.getValue();
            if (group.size() < 2) continue;
            boolean hasSingleBar = false;
            boolean hasMultiOp = false;
            for (CncProgram p : group) {
                if (p.isBarFeed && p.operationTag.isEmpty()) hasSingleBar = true;
                if (!p.operationTag.isEmpty()) hasMultiOp = true;
            }
            if (hasSingleBar && hasMultiOp && group.size() >= 3) {
                AuditFinding f = new AuditFinding(
                        AuditFinding.Category.SAME_PART_DUP,
                        "Чертёж " + e.getKey() + " — пруток и заготовки (" + group.size() + " прогр.)",
                        "Одна деталь записана и под работу с прутка, и отдельными операциями (1OP/2OP…). Оставьте актуальный техпроцесс.",
                        -1
                );
                f.programs.addAll(group);
                report.findings.add(f);
            }
        }

        // 5. Hidden duplicates: typo in drawing digits (Levenshtein == 1) OR high geometry overlap (>= 72%)
        int n = programs.size();
        for (int i = 0; i < n; i++) {
            CncProgram a = programs.get(i);
            if (a.isEmpty || a.isStubBeforeM30 || a.geometryTokens.size() < 5) continue;

            for (int j = i + 1; j < n; j++) {
                CncProgram b = programs.get(j);
                if (b.isEmpty || b.isStubBeforeM30 || b.geometryTokens.size() < 5) continue;
                String pk = pairKey(a, b);
                if (reportedPairs.contains(pk)) continue;

                boolean typoMatch = false;
                if (a.drawingDigits.length() >= 6 && a.drawingDigits.length() == b.drawingDigits.length()
                        && !a.drawingDigits.equals(b.drawingDigits)) {
                    // Check Levenshtein == 1 AND same prefix (ignoring last digit execution differences like .001 vs .002)
                    if (levenshtein(a.drawingDigits, b.drawingDigits) == 1) {
                        boolean diffOnlyLastChar = a.drawingDigits.substring(0, a.drawingDigits.length() - 1)
                                .equals(b.drawingDigits.substring(0, b.drawingDigits.length() - 1));
                        if (!diffOnlyLastChar && (a.prefixFamily.equals(b.prefixFamily) || a.prefixFamily.isEmpty() || b.prefixFamily.isEmpty())) {
                            typoMatch = true;
                        }
                    }
                }

                int sim = computeGeometrySimilarity(a, b);
                if (typoMatch && sim >= 35) {
                    reportedPairs.add(pk);
                    AuditFinding f = new AuditFinding(
                            AuditFinding.Category.TYPO_OR_GEOMETRY_DUP,
                            a.programId + " ↔ " + b.programId + " — опечатка в номере чертежа?",
                            "Номера отличаются на 1 цифру (" + a.getDisplayTitle() + " / " + b.getDisplayTitle() + "), при этом схожесть геометрии " + sim + "%.",
                            sim
                    );
                    f.programs.add(a);
                    f.programs.add(b);
                    report.duplicateProgramIds.add(a.programId);
                    report.duplicateProgramIds.add(b.programId);
                    report.findings.add(f);
                    report.countPartDups++;
                } else if (sim >= 76 && !a.drawingDigits.equals(b.drawingDigits)) {
                    reportedPairs.add(pk);
                    AuditFinding f = new AuditFinding(
                            AuditFinding.Category.TYPO_OR_GEOMETRY_DUP,
                            a.programId + " ↔ " + b.programId + " — очень похожий контур",
                            "Разные названия (" + a.getDisplayTitle() + " / " + b.getDisplayTitle() + "), но совпадение координат X/Z и резьб составляет " + sim + "%.",
                            sim
                    );
                    f.programs.add(a);
                    f.programs.add(b);
                    report.duplicateProgramIds.add(a.programId);
                    report.duplicateProgramIds.add(b.programId);
                    report.findings.add(f);
                }
            }
        }

        // 6. Service / Jaws / Unnamed programs
        for (CncProgram p : programs) {
            if (p.isEmpty || p.isStubBeforeM30 || p.isProtected) continue;
            String ut = p.title != null ? p.title.toUpperCase(Locale.US) : "";
            if (ut.contains("KULACH") || ut.contains("КУЛАЧ")) {
                AuditFinding f = new AuditFinding(
                        AuditFinding.Category.SERVICE_OR_TEMP,
                        p.programId + " — расточка кулачков",
                        "Разовая сервисная программа (" + p.getDisplayTitle() + "). Обычно можно удалить.",
                        -1
                );
                f.programs.add(p);
                f.recommendedDeleteIds.add(p.programId);
                report.findings.add(f);
            } else if (ut.isEmpty()) {
                AuditFinding f = new AuditFinding(
                        AuditFinding.Category.SERVICE_OR_TEMP,
                        p.programId + " — программа без названия",
                        "Нет комментария с номером чертежа (" + p.activeCodeLines + " раб. стр.). Проверьте, актуальна ли она.",
                        -1
                );
                f.programs.add(p);
                report.findings.add(f);
            }
        }

        // 7. Protected info summary
        if (!protectedList.isEmpty()) {
            AuditFinding f = new AuditFinding(
                    AuditFinding.Category.PROTECTED_INFO,
                    "Защищённые программы и макросы (" + protectedList.size() + " шт.)",
                    "Эти программы вызываются через G65/M98, находятся в диапазоне O9xxx или помечены как системные. Они защищены от случайного удаления.",
                    -1
            );
            f.programs.addAll(protectedList);
            report.findings.add(f);
        }

        return report;
    }

    public static int computeGeometrySimilarity(CncProgram a, CncProgram b) {
        if (a.geometryTokens.isEmpty() || b.geometryTokens.isEmpty()) return 0;
        int intersection = 0;
        for (String tok : a.geometryTokens) {
            if (b.geometryTokens.contains(tok)) intersection++;
        }
        int union = a.geometryTokens.size() + b.geometryTokens.size() - intersection;
        if (union == 0) return 0;
        return (int) Math.round((intersection * 100.0) / union);
    }

    private static String pairKey(CncProgram a, CncProgram b) {
        return a.programId.compareTo(b.programId) < 0
                ? a.programId + "|" + b.programId
                : b.programId + "|" + a.programId;
    }

    private static int levenshtein(String s1, String s2) {
        int m = s1.length();
        int n = s2.length();
        int[] prev = new int[n + 1];
        int[] curr = new int[n + 1];
        for (int j = 0; j <= n; j++) prev[j] = j;
        for (int i = 1; i <= m; i++) {
            curr[0] = i;
            for (int j = 1; j <= n; j++) {
                int cost = s1.charAt(i - 1) == s2.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[n];
    }
}
