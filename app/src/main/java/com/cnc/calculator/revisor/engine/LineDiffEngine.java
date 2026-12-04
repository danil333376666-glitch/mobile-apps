package com.cnc.calculator.revisor.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.cnc.calculator.revisor.model.DiffLine;

public final class LineDiffEngine {

    private LineDiffEngine() {}

    private static final class SourceLine {
        final int number;
        final String text;

        SourceLine(int number, String text) {
            this.number = number;
            this.text = text;
        }
    }

    public static List<DiffLine> diff(String textA, String textB) {
        List<SourceLine> left = nonEmptyLines(textA);
        List<SourceLine> right = nonEmptyLines(textB);
        List<DiffLine> result = new ArrayList<>();
        int first = 0;
        int endA = left.size();
        int endB = right.size();
        while (first < endA && first < endB && same(left.get(first), right.get(first))) {
            appendSame(result, left.get(first), right.get(first));
            first++;
        }

        // Match unchanged tails before deciding how much work the middle requires.
        while (endA > first && endB > first && same(left.get(endA - 1), right.get(endB - 1))) {
            endA--;
            endB--;
        }

        appendMiddle(result, left.subList(first, endA), right.subList(first, endB));
        while (endA < left.size()) {
            appendSame(result, left.get(endA++), right.get(endB++));
        }
        return result;
    }

    private static void appendMiddle(List<DiffLine> result, List<SourceLine> left, List<SourceLine> right) {
        int m = left.size();
        int n = right.size();
        if (m == 0 || n == 0 || (long) m * n > 900_000) {
            appendSequential(result, left, right);
            return;
        }

        int[][] lengths = new int[m + 1][n + 1];
        for (int i = m - 1; i >= 0; i--) {
            for (int j = n - 1; j >= 0; j--) {
                lengths[i][j] = same(left.get(i), right.get(j))
                        ? lengths[i + 1][j + 1] + 1
                        : Math.max(lengths[i + 1][j], lengths[i][j + 1]);
            }
        }

        int i = 0;
        int j = 0;
        while (i < m && j < n) {
            if (same(left.get(i), right.get(j))) {
                appendSame(result, left.get(i++), right.get(j++));
            } else if (lengths[i + 1][j] >= lengths[i][j + 1]) {
                appendRemoved(result, left.get(i++));
            } else {
                appendAdded(result, right.get(j++));
            }
        }
        while (i < m) appendRemoved(result, left.get(i++));
        while (j < n) appendAdded(result, right.get(j++));
    }

    private static void appendSequential(List<DiffLine> result, List<SourceLine> left, List<SourceLine> right) {
        int max = Math.max(left.size(), right.size());
        for (int i = 0; i < max; i++) {
            SourceLine a = i < left.size() ? left.get(i) : null;
            SourceLine b = i < right.size() ? right.get(i) : null;
            if (a != null && b != null && same(a, b)) {
                appendSame(result, a, b);
            } else {
                if (a != null) appendRemoved(result, a);
                if (b != null) appendAdded(result, b);
            }
        }
    }

    private static boolean same(SourceLine a, SourceLine b) {
        return a.text.equals(b.text);
    }

    private static void appendSame(List<DiffLine> result, SourceLine a, SourceLine b) {
        result.add(new DiffLine(DiffLine.Type.SAME, a.number, b.number, a.text));
    }

    private static void appendRemoved(List<DiffLine> result, SourceLine line) {
        result.add(new DiffLine(DiffLine.Type.REMOVED, line.number, -1, line.text));
    }

    private static void appendAdded(List<DiffLine> result, SourceLine line) {
        result.add(new DiffLine(DiffLine.Type.ADDED, -1, line.number, line.text));
    }

    private static List<SourceLine> nonEmptyLines(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyList();
        String[] raw = text.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        List<SourceLine> lines = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            String trimmed = raw[i].trim();
            if (!trimmed.isEmpty()) lines.add(new SourceLine(i + 1, trimmed));
        }
        return lines;
    }
}
