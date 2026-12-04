package com.cnc.calculator.revisor.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.MachineComparison;
import com.cnc.calculator.revisor.storage.AppStateStore;

public class CompareTabController {

    private static final String F_ALL = "ALL";
    private static final String F_CONFLICT = "CONFLICT";
    private static final String F_IDENTICAL = "IDENTICAL";
    private static final String F_SAME_PART = "SAME_PART";
    private static final String F_ONLY1 = "ONLY1";
    private static final String F_ONLY2 = "ONLY2";

    private final RevisorMainActivity activity;
    private final AppStateStore store;
    private final View rootView;
    private final TextView tvM1;
    private final TextView tvM2;
    private final TextView tvSummary;
    private final LinearLayout layoutFilters;
    private final MachineCompareAdapter adapter;
    private String activeFilter = F_CONFLICT;

    public CompareTabController(RevisorMainActivity activity, AppStateStore store, ViewGroup parent) {
        this.activity = activity;
        this.store = store;
        this.rootView = LayoutInflater.from(activity).inflate(R.layout.rev_fragment_compare, parent, false);

        tvM1 = rootView.findViewById(R.id.rev_tvCompareMachine1);
        tvM2 = rootView.findViewById(R.id.rev_tvCompareMachine2);
        tvSummary = rootView.findViewById(R.id.rev_tvCompareSummary);
        layoutFilters = rootView.findViewById(R.id.rev_layoutCompareFilters);

        ListView lv = rootView.findViewById(R.id.rev_lvCompareList);
        adapter = new MachineCompareAdapter(entry -> {
            if (entry.left != null && entry.right != null) {
                activity.openDiffCrossMachine(entry.left.programId, entry.right.programId);
            }
        });
        lv.setAdapter(adapter);

        rootView.findViewById(R.id.rev_btnLoadMachine2).setOnClickListener(v -> activity.openMachine2File());
        rootView.findViewById(R.id.rev_btnClearMachine2).setOnClickListener(v -> store.clearMachine2());
    }

    public View getView() {
        return rootView;
    }

    public void render() {
        AnalysisReport m1 = store.getMachine1Report();
        AnalysisReport m2 = store.getMachine2Report();
        MachineComparison cmp = store.getComparison();

        tvM1.setText(m1 != null
                ? ("Станок 1: " + m1.fileName + " (" + m1.programs.size() + " прогр.)")
                : "Станок 1: не загружен (откройте вверху)");
        tvM2.setText(m2 != null
                ? ("Станок 2: " + m2.fileName + " (" + m2.programs.size() + " прогр.)")
                : "Станок 2: не загружен");

        buildChips(cmp);

        if (cmp == null) {
            adapter.setItems(new ArrayList<>());
            tvSummary.setText("Загрузите оба бэкапа (Станок 1 и Станок 2), чтобы найти конфликты O-номеров и общие детали.");
            return;
        }

        List<MachineComparison.Entry> out = new ArrayList<>();
        for (MachineComparison.Entry e : cmp.entries) {
            if (matches(e)) out.add(e);
        }
        adapter.setItems(out);
        tvSummary.setText("Конфликтов O-номера: " + cmp.countConflicts
                + " | Идентичных: " + cmp.countIdentical
                + " | Разные O: " + cmp.countSamePartDiffO
                + " | Уникальных: " + cmp.countOnly1 + " / " + cmp.countOnly2);
    }

    private boolean matches(MachineComparison.Entry e) {
        switch (activeFilter) {
            case F_CONFLICT: return e.status == MachineComparison.Status.CONFLICT_SAME_O_DIFF_CODE;
            case F_IDENTICAL: return e.status == MachineComparison.Status.IDENTICAL_SAME_O;
            case F_SAME_PART: return e.status == MachineComparison.Status.SAME_PART_DIFF_O;
            case F_ONLY1: return e.status == MachineComparison.Status.ONLY_IN_MACHINE_1;
            case F_ONLY2: return e.status == MachineComparison.Status.ONLY_IN_MACHINE_2;
            default: return true;
        }
    }

    private void buildChips(MachineComparison cmp) {
        layoutFilters.removeAllViews();
        String[][] defs = new String[][]{
                {F_CONFLICT, "Конфликты" + (cmp != null ? " (" + cmp.countConflicts + ")" : "")},
                {F_SAME_PART, "Разные O" + (cmp != null ? " (" + cmp.countSamePartDiffO + ")" : "")},
                {F_IDENTICAL, "Идентичные" + (cmp != null ? " (" + cmp.countIdentical + ")" : "")},
                {F_ONLY1, "Только Ст.1"},
                {F_ONLY2, "Только Ст.2"},
                {F_ALL, "Все"}
        };
        float d = activity.getResources().getDisplayMetrics().density;
        for (String[] def : defs) {
            TextView chip = new TextView(activity);
            chip.setText(def[1]);
            chip.setTextSize(12f);
            boolean sel = activeFilter.equals(def[0]);
            chip.setBackgroundResource(sel ? R.drawable.rev_bg_chip_info : R.drawable.rev_bg_chip_neutral);
            chip.setTextColor(activity.getColor(sel ? R.color.rev_accent_blue : R.color.rev_text_secondary));
            chip.setPadding(Math.round(10 * d), Math.round(5 * d), Math.round(10 * d), Math.round(5 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(Math.round(6 * d));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                activeFilter = def[0];
                render();
            });
            layoutFilters.addView(chip);
        }
    }
}
