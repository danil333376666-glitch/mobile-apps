package com.cnc.calculator.revisor.engine;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.model.MachineComparison;

public final class MachineCompareEngine {

    private MachineCompareEngine() {}

    public static MachineComparison compare(AnalysisReport m1, AnalysisReport m2) {
        MachineComparison cmp = new MachineComparison();
        if (m1 == null || m2 == null) return cmp;

        Set<Integer> matched1 = new HashSet<>();
        Set<Integer> matched2 = new HashSet<>();

        // 1. Same O-number
        for (CncProgram p1 : m1.programs) {
            CncProgram p2 = m2.byNumber.get(p1.programNumber);
            if (p2 != null) {
                matched1.add(p1.programNumber);
                matched2.add(p2.programNumber);
                boolean sameCode = p1.normalizedCodeHash.equals(p2.normalizedCodeHash);
                if (sameCode) {
                    cmp.entries.add(new MachineComparison.Entry(
                            MachineComparison.Status.IDENTICAL_SAME_O, p1, p2, 100));
                    cmp.countIdentical++;
                } else {
                    int sim = NcAnalyzer.computeGeometrySimilarity(p1, p2);
                    cmp.entries.add(new MachineComparison.Entry(
                            MachineComparison.Status.CONFLICT_SAME_O_DIFF_CODE, p1, p2, sim));
                    cmp.countConflicts++;
                }
            }
        }

        // 2. Same drawing + op under DIFFERENT O-numbers
        Map<String, CncProgram> m2ByDrawing = new HashMap<>();
        for (CncProgram p2 : m2.programs) {
            if (!matched2.contains(p2.programNumber) && p2.drawingDigits.length() >= 6) {
                m2ByDrawing.putIfAbsent(p2.drawingDigits + "#" + p2.operationTag, p2);
            }
        }

        for (CncProgram p1 : m1.programs) {
            if (matched1.contains(p1.programNumber)) continue;
            if (p1.drawingDigits.length() >= 6) {
                String key = p1.drawingDigits + "#" + p1.operationTag;
                CncProgram p2 = m2ByDrawing.get(key);
                if (p2 != null && !matched2.contains(p2.programNumber)) {
                    matched1.add(p1.programNumber);
                    matched2.add(p2.programNumber);
                    int sim = NcAnalyzer.computeGeometrySimilarity(p1, p2);
                    cmp.entries.add(new MachineComparison.Entry(
                            MachineComparison.Status.SAME_PART_DIFF_O, p1, p2, sim));
                    cmp.countSamePartDiffO++;
                }
            }
        }

        // 3. Unique programs
        for (CncProgram p1 : m1.programs) {
            if (!matched1.contains(p1.programNumber)) {
                cmp.entries.add(new MachineComparison.Entry(
                        MachineComparison.Status.ONLY_IN_MACHINE_1, p1, null, -1));
                cmp.countOnly1++;
            }
        }
        for (CncProgram p2 : m2.programs) {
            if (!matched2.contains(p2.programNumber)) {
                cmp.entries.add(new MachineComparison.Entry(
                        MachineComparison.Status.ONLY_IN_MACHINE_2, null, p2, -1));
                cmp.countOnly2++;
            }
        }

        return cmp;
    }
}
