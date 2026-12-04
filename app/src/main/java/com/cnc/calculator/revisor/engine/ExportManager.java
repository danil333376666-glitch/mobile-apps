package com.cnc.calculator.revisor.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.CncProgram;

public final class ExportManager {

    private static final Pattern COMMENT_PAT = Pattern.compile("\\([^)]*\\)");
    private static final Pattern END_PAT = Pattern.compile(".*\\bM(30|02)\\b.*");

    private ExportManager() {}

    public static String buildCleanNc(AnalysisReport report, Set<String> deleteIds) {
        StringBuilder sb = new StringBuilder();
        sb.append("%\r\n");
        for (CncProgram p : report.programs) {
            if (deleteIds.contains(p.programId)) continue;
            sb.append(p.rawText.replace("\n", "\r\n"));
            if (!p.rawText.endsWith("\n")) {
                sb.append("\r\n");
            }
            sb.append("\r\n");
        }
        sb.append("%\r\n");
        return sb.toString();
    }

    public static String buildDeletionChecklist(AnalysisReport report, Set<String> deleteIds, Set<String> doneIds) {
        StringBuilder sb = new StringBuilder();
        sb.append("ЧЕК-ЛИСТ УДАЛЕНИЯ ПРОГРАММ — ").append(report.fileName).append("\n");
        sb.append("Всего в файле: ").append(report.programs.size())
                .append(" | К удалению: ").append(deleteIds.size())
                .append(" | Останется: ").append(report.programs.size() - deleteIds.size()).append("\n");
        sb.append("--------------------------------------------------\n");
        int idx = 1;
        for (CncProgram p : report.programs) {
            if (!deleteIds.contains(p.programId)) continue;
            String mark = doneIds.contains(p.programId) ? "[X]" : "[ ]";
            sb.append(mark).append(" ").append(idx++).append(". ")
                    .append(p.programId).append(" — ").append(p.getDisplayTitle());
            if (p.isEmpty) sb.append(" [ПУСТАЯ]");
            else if (p.isStubBeforeM30) sb.append(" [M30 В НАЧАЛЕ]");
            sb.append("\n");
        }
        return sb.toString();
    }

    public static String buildCompactDigest(AnalysisReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== СВОДКА ПО ПРОГРАММАМ ЧПУ ===\n");
        sb.append("Файл: ").append(report.fileName).append("\n");
        sb.append("Программ: ").append(report.programs.size()).append("\n\n");
        for (CncProgram p : report.programs) {
            sb.append(p.programId)
                    .append(" | ").append(p.getDisplayTitle())
                    .append(" | T:").append(p.getToolsSummary())
                    .append(" | C:").append(p.getCyclesSummary())
                    .append(" | ").append(p.getDimensionsSummary())
                    .append(" | L:").append(p.activeCodeLines);
            if (p.tailCodeLines > 0) sb.append("+").append(p.tailCodeLines).append("tail");
            if (p.isProtected) sb.append(" | [LOCK]");
            sb.append(" | #").append(p.normalizedCodeHash).append("\n");
        }
        return sb.toString();
    }

    public static List<String> splitIntoParts(AnalysisReport report, int partsCount) {
        List<String> out = new ArrayList<>();
        int total = report.programs.size();
        if (total == 0 || partsCount <= 1) {
            out.add(buildCleanNc(report, Collections.emptySet()));
            return out;
        }
        int chunk = (int) Math.ceil(total / (double) partsCount);
        for (int start = 0; start < total; start += chunk) {
            int end = Math.min(total, start + chunk);
            StringBuilder sb = new StringBuilder();
            sb.append("%\r\n");
            for (int i = start; i < end; i++) {
                CncProgram p = report.programs.get(i);
                sb.append(p.rawText.replace("\n", "\r\n"));
                if (!p.rawText.endsWith("\n")) sb.append("\r\n");
                sb.append("\r\n");
            }
            sb.append("%\r\n");
            out.add(sb.toString());
        }
        return out;
    }

    public static String stripDeadTail(CncProgram p) {
        String[] lines = p.rawText.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line).append("\n");
            String code = COMMENT_PAT.matcher(line).replaceAll("").toUpperCase(Locale.US);
            if (END_PAT.matcher(code).matches()) {
                break;
            }
        }
        return sb.toString();
    }
}
