package com.cnc.calculator.revisor.model;

import java.util.ArrayList;
import java.util.List;

public class MachineComparison {

    public enum Status {
        CONFLICT_SAME_O_DIFF_CODE,
        IDENTICAL_SAME_O,
        IDENTICAL_DIFF_O,
        SAME_PART_DIFF_O,
        AMBIGUOUS_O,
        ONLY_IN_MACHINE_1,
        ONLY_IN_MACHINE_2
    }

    public static class Entry {
        public final Status status;
        public final CncProgram left;   // Machine 1 (nullable)
        public final CncProgram right;  // Machine 2 (nullable)
        public final int similarity;    // 0..100 or -1

        public Entry(Status status, CncProgram left, CncProgram right, int similarity) {
            this.status = status;
            this.left = left;
            this.right = right;
            this.similarity = similarity;
        }
    }

    public final List<Entry> entries = new ArrayList<>();
    public int countConflicts;
    public int countIdentical;
    public int countRenumbered;
    public int countSamePartDiffO;
    public int countOnly1;
    public int countOnly2;
}
