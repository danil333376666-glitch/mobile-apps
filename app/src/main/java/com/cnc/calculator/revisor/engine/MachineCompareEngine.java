package com.cnc.calculator.revisor.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.function.Function;

import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.model.MachineComparison;
import com.cnc.calculator.revisor.model.MachineComparison.Status;

public final class MachineCompareEngine {

    private MachineCompareEngine() {}

    public static MachineComparison compare(AnalysisReport m1, AnalysisReport m2) {
        MachineComparison comparison = new MachineComparison();
        if (m1 == null || m2 == null) return comparison;

        List<CncProgram> left = new ArrayList<>(m1.programs);
        List<CncProgram> right = new ArrayList<>(m2.programs);

        matchUnique(left, right, MachineCompareEngine::numberAndHash, (a, b) ->
                add(comparison, Status.IDENTICAL_SAME_O, a, b, 100));
        matchUnique(left, right, p -> Integer.toString(p.programNumber), (a, b) ->
                add(comparison, Status.CONFLICT_SAME_O_DIFF_CODE, a, b, computeCodeSimilarity(a, b)));

        matchUnique(left, right, MachineCompareEngine::activeCodeHash, (a, b) ->
                add(comparison, Status.IDENTICAL_DIFF_O, a, b, 100));
        matchUnique(left, right, MachineCompareEngine::drawingAndOperation, (a, b) ->
                add(comparison, Status.SAME_PART_DIFF_O, a, b, computeCodeSimilarity(a, b)));

        Set<String> rightNumbers = group(right, MachineCompareEngine::number).keySet();
        Set<String> leftNumbers = group(left, MachineCompareEngine::number).keySet();
        left.forEach(p -> add(comparison, rightNumbers.contains(number(p)) ?
                Status.AMBIGUOUS_O : Status.ONLY_IN_MACHINE_1, p, null, -1));
        right.forEach(p -> add(comparison, leftNumbers.contains(number(p)) ?
                Status.AMBIGUOUS_O : Status.ONLY_IN_MACHINE_2, null, p, -1));
        return comparison;
    }

    public static int computeCodeSimilarity(CncProgram a, CncProgram b) {
        if (a.normalizedCodeLines.equals(b.normalizedCodeLines)) return 100;
        int lineCount = a.normalizedCodeLines.size() + b.normalizedCodeLines.size();
        if (lineCount == 0) return 0;
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String line : a.normalizedCodeLines) counts.merge(line, 1, Integer::sum);
        int matched = 0;
        for (String line : b.normalizedCodeLines) {
            int remaining = counts.getOrDefault(line, 0);
            if (remaining > 0) {
                matched++;
                counts.put(line, remaining - 1);
            }
        }
        // Reordered blocks can have full overlap without being identical programs.
        return Math.min(99, (int) Math.round(200.0 * matched / lineCount));
    }

    private static String number(CncProgram program) {
        return Integer.toString(program.programNumber);
    }

    private static String numberAndHash(CncProgram program) {
        return program.programNumber + "#" + program.normalizedCodeHash;
    }

    private static String activeCodeHash(CncProgram program) {
        return program.isEmpty || program.isStubBeforeM30 ? null : program.normalizedCodeHash;
    }

    private static String drawingAndOperation(CncProgram program) {
        if (program.isEmpty || program.isStubBeforeM30 || program.drawingDigits.length() < 5
                || program.operationTag.isEmpty()) return null;
        return program.drawingDigits + "#" + program.operationTag;
    }

    private interface MatchConsumer {
        void accept(CncProgram first, CncProgram second);
    }

    private static void matchUnique(
            List<CncProgram> left,
            List<CncProgram> right,
            Function<CncProgram, String> key,
            MatchConsumer match
    ) {
        Map<String, List<CncProgram>> leftGroups = group(left, key);
        Map<String, List<CncProgram>> rightGroups = group(right, key);
        List<CncProgram> matchedLeft = new ArrayList<>();
        List<CncProgram> matchedRight = new ArrayList<>();
        for (Map.Entry<String, List<CncProgram>> entry : leftGroups.entrySet()) {
            List<CncProgram> first = entry.getValue();
            List<CncProgram> second = rightGroups.get(entry.getKey());
            if (first.size() != 1 || second == null || second.size() != 1) continue;
            matchedLeft.add(first.get(0));
            matchedRight.add(second.get(0));
            match.accept(first.get(0), second.get(0));
        }
        left.removeAll(matchedLeft);
        right.removeAll(matchedRight);
    }

    private static Map<String, List<CncProgram>> group(
            List<CncProgram> programs, Function<CncProgram, String> key
    ) {
        Map<String, List<CncProgram>> groups = new LinkedHashMap<>();
        for (CncProgram program : programs) {
            String id = key.apply(program);
            if (id != null) groups.computeIfAbsent(id, ignored -> new ArrayList<>()).add(program);
        }
        return groups;
    }

    private static void add(MachineComparison result, Status status, CncProgram a, CncProgram b, int similarity) {
        result.entries.add(new MachineComparison.Entry(status, a, b, similarity));
        switch (status) {
            case CONFLICT_SAME_O_DIFF_CODE: result.countConflicts++; break;
            case IDENTICAL_SAME_O: result.countIdentical++; break;
            case IDENTICAL_DIFF_O: result.countRenumbered++; break;
            case SAME_PART_DIFF_O: result.countSamePartDiffO++; break;
            case ONLY_IN_MACHINE_1: result.countOnly1++; break;
            case ONLY_IN_MACHINE_2: result.countOnly2++; break;
        }
    }
}
