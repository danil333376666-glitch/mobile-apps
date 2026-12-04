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
import com.cnc.calculator.revisor.model.AuditFinding;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.storage.AppStateStore;

public class AuditTabController {

    private static final String FILTER_ALL = "ALL";
    private static final String FILTER_EMPTY = "EMPTY";
    private static final String FILTER_DUPS = "DUPS";
    private static final String FILTER_HIDDEN = "HIDDEN";
    private static final String FILTER_FALSE = "FALSE";
    private static final String FILTER_SERVICE = "SERVICE";
    private static final String FILTER_PROTECTED = "PROTECTED";

    private final RevisorMainActivity activity;
    private final AppStateStore store;
    private final View rootView;
    private final View layoutEmpty;
    private final View layoutContent;
    private final LinearLayout layoutChips;
    private final TextView tvSummary;
    private final AuditAdapter adapter;
    private String activeFilter = FILTER_ALL;

    public AuditTabController(RevisorMainActivity activity, AppStateStore store, ViewGroup parent) {
        this.activity = activity;
        this.store = store;
        this.rootView = LayoutInflater.from(activity).inflate(R.layout.rev_fragment_audit, parent, false);

        layoutEmpty = rootView.findViewById(R.id.rev_layoutEmptyAudit);
        layoutContent = rootView.findViewById(R.id.rev_layoutAuditContent);
        layoutChips = rootView.findViewById(R.id.rev_layoutAuditFilterChips);
        tvSummary = rootView.findViewById(R.id.rev_tvAuditSummary);

        ListView lv = rootView.findViewById(R.id.rev_lvAuditFindings);
        adapter = new AuditAdapter(store, new AuditAdapter.Callbacks() {
            @Override
            public void onOpenProgram(CncProgram program) {
                activity.openProgramDetail(program.programId);
            }

            @Override
            public void onComparePrograms(CncProgram a, CncProgram b) {
                activity.openDiffSameMachine(a.programId, b.programId);
            }
        });
        lv.setAdapter(adapter);

        rootView.findViewById(R.id.rev_btnAuditOpenFile).setOnClickListener(v -> activity.openMachine1File());
        rootView.findViewById(R.id.rev_btnAuditLoadDemo).setOnClickListener(v -> activity.loadDemoBackup());
    }

    public View getView() {
        return rootView;
    }

    public void render() {
        AnalysisReport rep = store.getMachine1Report();
        if (rep == null) {
            layoutEmpty.setVisibility(View.VISIBLE);
            layoutContent.setVisibility(View.GONE);
            return;
        }
        layoutEmpty.setVisibility(View.GONE);
        layoutContent.setVisibility(View.VISIBLE);

        buildFilterChips(rep);

        List<AuditFinding> filtered = new ArrayList<>();
        for (AuditFinding f : rep.findings) {
            if (matchesFilter(f)) filtered.add(f);
        }
        adapter.setItems(filtered);

        tvSummary.setText("Находок: " + filtered.size()
                + " | Пустые/заглушки: " + rep.countEmptyOrStub
                + " | Дубли: " + (rep.countExactDups + rep.countPartDups)
                + " | Защита: " + rep.countProtected
                + " | Хвост за M30: " + rep.countWithDeadTail);
    }

    private boolean matchesFilter(AuditFinding f) {
        switch (activeFilter) {
            case FILTER_EMPTY:
                return f.category == AuditFinding.Category.EMPTY_OR_STUB;
            case FILTER_DUPS:
                return f.category == AuditFinding.Category.EXACT_CODE_DUP
                        || f.category == AuditFinding.Category.SAME_PART_DUP;
            case FILTER_HIDDEN:
                return f.category == AuditFinding.Category.TYPO_OR_GEOMETRY_DUP;
            case FILTER_FALSE:
                return f.category == AuditFinding.Category.FALSE_DUP_WARNING;
            case FILTER_SERVICE:
                return f.category == AuditFinding.Category.SERVICE_OR_TEMP;
            case FILTER_PROTECTED:
                return f.category == AuditFinding.Category.PROTECTED_INFO;
            default:
                return true;
        }
    }

    private void buildFilterChips(AnalysisReport rep) {
        layoutChips.removeAllViews();
        String[][] defs = new String[][]{
                {FILTER_ALL, "Все (" + rep.findings.size() + ")"},
                {FILTER_EMPTY, "Пустые/M30"},
                {FILTER_DUPS, "Дубли"},
                {FILTER_HIDDEN, "Скрытые"},
                {FILTER_FALSE, "Ложные дубли"},
                {FILTER_SERVICE, "Сервис"},
                {FILTER_PROTECTED, "Защита"}
        };
        float d = activity.getResources().getDisplayMetrics().density;
        for (String[] def : defs) {
            TextView chip = new TextView(activity);
            chip.setText(def[1]);
            chip.setTextSize(12f);
            boolean selected = activeFilter.equals(def[0]);
            chip.setBackgroundResource(selected ? R.drawable.rev_bg_chip_accent : R.drawable.rev_bg_chip_neutral);
            chip.setTextColor(activity.getColor(selected ? R.color.rev_accent_amber : R.color.rev_text_secondary));
            chip.setPadding(Math.round(11 * d), Math.round(6 * d), Math.round(11 * d), Math.round(6 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(Math.round(6 * d));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                activeFilter = def[0];
                render();
            });
            layoutChips.addView(chip);
        }
    }
}
