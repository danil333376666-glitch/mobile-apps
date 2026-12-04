package com.cnc.calculator.revisor.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class CncProgram {
    public String programId;          // e.g. "O00014"
    public int programNumber;         // e.g. 14
    public String title;              // e.g. "RBM-K7.236-141 OPER.2"
    public String rawText;            // Exact original G-code block for lossless export

    public String prefixFamily;       // e.g. "GH", "KMSI", "ABLK", "TNAI", "CU", "RBMK"
    public String drawingDigits;      // e.g. "8930394" or "713763014"
    public String operationTag;       // e.g. "1", "2", "3", ""
    public boolean isNewVariant;      // title mentions NOV / NOVAJ / NOVAIJ
    public boolean isBarFeed;         // S PRUTKA / M99 / UPOR
    public boolean isAutoLoop;        // ends with M99

    public int totalLines;
    public int activeCodeLines;       // meaningful motion/tool lines before first M30
    public int tailCodeLines;         // meaningful lines after first M30
    public boolean isEmpty;           // no tools/motion/subprograms at all
    public boolean isStubBeforeM30;   // M30 appears before any motion/tool code

    public final List<String> tools = new ArrayList<>();
    public final List<String> cycles = new ArrayList<>();
    public final List<String> threadPitches = new ArrayList<>();
    public final Set<Integer> callsPrograms = new LinkedHashSet<>();   // G65 P..., M98 P...
    public final Set<Integer> calledByPrograms = new LinkedHashSet<>(); // populated by analyzer

    public double minX = Double.NaN;
    public double maxX = Double.NaN;
    public double minZ = Double.NaN;
    public double maxZ = Double.NaN;

    public String normalizedCodeHash;
    public final List<String> normalizedCodeLines = new ArrayList<>();
    public final Set<String> geometryTokens = new LinkedHashSet<>();

    public boolean isProtected;
    public String protectedReason;

    public String getDisplayTitle() {
        if (title == null || title.trim().isEmpty()) {
            return "(без названия)";
        }
        return title.trim();
    }

    public String getToolsSummary() {
        if (tools.isEmpty()) return "—";
        return String.join(" ", tools);
    }

    public String getCyclesSummary() {
        if (cycles.isEmpty()) return "—";
        return String.join(" ", cycles);
    }

    public String getDimensionsSummary() {
        if (Double.isNaN(maxX) && Double.isNaN(minZ)) {
            return "габариты н/д";
        }
        StringBuilder sb = new StringBuilder();
        if (!Double.isNaN(minX) && !Double.isNaN(maxX)) {
            sb.append(String.format("X:%.1f..%.1f", minX, maxX));
        }
        if (!Double.isNaN(minZ) && !Double.isNaN(maxZ)) {
            if (sb.length() > 0) sb.append("  ");
            sb.append(String.format("Z:%.1f..%.1f", minZ, maxZ));
        }
        return sb.toString();
    }

    public String getCompactMeta() {
        StringBuilder sb = new StringBuilder();
        sb.append("T: ").append(getToolsSummary());
        if (!cycles.isEmpty()) {
            sb.append(" | ").append(getCyclesSummary());
        }
        if (!threadPitches.isEmpty()) {
            sb.append(" (шаг ").append(String.join(",", threadPitches)).append(")");
        }
        sb.append(" | ").append(activeCodeLines).append(" раб.стр.");
        if (tailCodeLines > 0) {
            sb.append(" (+").append(tailCodeLines).append(" за M30)");
        }
        return sb.toString();
    }
}
