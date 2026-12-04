package com.cnc.calculator.revisor.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.cnc.calculator.revisor.model.DiffLine;

public final class LineDiffEngine {

    private LineDiffEngine() {}

    public static List<DiffLine> diff(String textA, String textB) {
        List<String> linesA = cleanNonEmptyLines(textA);
        List<String> linesB = cleanNonEmptyLines(textB);

        int m = linesA.size();
        int n = linesB.size();

        // Guard against huge programs for LCS memory (trim fallback if > 900 lines each)
        if ((long) m * n > 900_000) {
            return simpleSequentialDiff(linesA, linesB);
        }

        int[][] dp = new int[m + 1][n + 1];
        for (int i = m - 1; i >= 0; i--) {
            String a = linesA.get(i);
            for (int j = n - 1; j >= 0; j--) {
                if (a.equals(linesB.get(j))) {
                    dp[i][j] = dp[i + 1][j + 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i + 1][j], dp[i][j + 1]);
                }
            }
        }

        List<DiffLine> result = new ArrayList<>();
        int i = 0, j = 0;
        while (i < m && j < n) {
            if (linesA.get(i).equals(linesB.get(j))) {
                result.add(new DiffLine(DiffLine.Type.SAME, i + 1, j + 1, linesA.get(i)));
                i++;
                j++;
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                result.add(new DiffLine(DiffLine.Type.REMOVED, i + 1, -1, linesA.get(i)));
                i++;
            } else {
                result.add(new DiffLine(DiffLine.Type.ADDED, -1, j + 1, linesB.get(j)));
                j++;
            }
        }
        while (i < m) {
            result.add(new DiffLine(DiffLine.Type.REMOVED, i + 1, -1, linesA.get(i)));
            i++;
        }
        while (j < n) {
            result.add(new DiffLine(DiffLine.Type.ADDED, -1, j + 1, linesB.get(j)));
            j++;
        }
        return result;
    }

    private static List<DiffLine> simpleSequentialDiff(List<String> linesA, List<String> linesB) {
        List<DiffLine> result = new ArrayList<>();
        int max = Math.max(linesA.size(), linesB.size());
        for (int k = 0; k < max; k++) {
            String a = k < linesA.size() ? linesA.get(k) : null;
            String b = k < linesB.size() ? linesB.get(k) : null;
            if (a != null && a.equals(b)) {
                result.add(new DiffLine(DiffLine.Type.SAME, k + 1, k + 1, a));
            } else {
                if (a != null) result.add(new DiffLine(DiffLine.Type.REMOVED, k + 1, -1, a));
                if (b != null) result.add(new DiffLine(DiffLine.Type.ADDED, -1, k + 1, b));
            }
        }
        return result;
    }

    private static List<String> cleanNonEmptyLines(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyList();
        String[] raw = text.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        List<String> out = new ArrayList<>();
        for (String line : raw) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
        }
        return out;
    }
}
