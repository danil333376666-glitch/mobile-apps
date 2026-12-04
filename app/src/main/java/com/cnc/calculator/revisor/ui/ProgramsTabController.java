package com.cnc.calculator.revisor.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.storage.AppStateStore;

public class ProgramsTabController {

    private static final String F_ALL = "ALL";
    private static final String F_MARKED = "MARKED";
    private static final String F_PROTECTED = "PROTECTED";
    private static final String F_DUPS = "DUPS";
    private static final String F_THREAD = "THREAD";
    private static final String F_AUTO = "AUTO";
    private static final String F_TAIL = "TAIL";

    private final RevisorMainActivity activity;
    private final AppStateStore store;
    private final View rootView;
    private final LinearLayout layoutFilters;
    private final TextView tvCount;
    private final ProgramAdapter adapter;

    private String query = "";
    private String activeFilter = F_ALL;

    public ProgramsTabController(RevisorMainActivity activity, AppStateStore store, ViewGroup parent) {
        this.activity = activity;
        this.store = store;
        this.rootView = LayoutInflater.from(activity).inflate(R.layout.rev_fragment_programs, parent, false);

        EditText etSearch = rootView.findViewById(R.id.rev_etSearchPrograms);
        layoutFilters = rootView.findViewById(R.id.rev_layoutProgramFilters);
        tvCount = rootView.findViewById(R.id.rev_tvProgramsCount);

        ListView lv = rootView.findViewById(R.id.rev_lvPrograms);
        adapter = new ProgramAdapter(store, p -> activity.openProgramDetail(p.programId));
        lv.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim().toUpperCase(Locale.US);
                render();
            }
        });
    }

    public View getView() {
        return rootView;
    }

    public void render() {
        buildChips();
        AnalysisReport rep = store.getMachine1Report();
        if (rep == null) {
            adapter.setItems(new ArrayList<>());
            tvCount.setText("Откройте файл .nc для просмотра программ");
            return;
        }

        List<CncProgram> out = new ArrayList<>();
        for (CncProgram p : rep.programs) {
            if (!matchesChip(rep, p)) continue;
            if (!query.isEmpty() && !matchesQuery(p, query)) continue;
            out.add(p);
        }
        adapter.setItems(out);
        tvCount.setText("Показано: " + out.size() + " из " + rep.programs.size());
    }

    private boolean matchesChip(AnalysisReport rep, CncProgram p) {
        switch (activeFilter) {
            case F_MARKED: return store.isMarkedForDeletion(p.programId);
            case F_PROTECTED: return p.isProtected;
            case F_DUPS: return rep.duplicateProgramIds.contains(p.programId);
            case F_THREAD: return !p.threadPitches.isEmpty() || p.cycles.contains("G76") || p.cycles.contains("G32");
            case F_AUTO: return p.isAutoLoop;
            case F_TAIL: return p.tailCodeLines > 0;
            default: return true;
        }
    }

    private boolean matchesQuery(CncProgram p, String q) {
        if (p.programId.toUpperCase(Locale.US).contains(q)) return true;
        if (p.title != null && p.title.toUpperCase(Locale.US).contains(q)) return true;
        if (p.drawingDigits.contains(q)) return true;
        return p.rawText.toUpperCase(Locale.US).contains(q);
    }

    private void buildChips() {
        layoutFilters.removeAllViews();
        String[][] defs = new String[][]{
                {F_ALL, "Все"},
                {F_MARKED, "К удалению"},
                {F_DUPS, "Дубли"},
                {F_PROTECTED, "Защита"},
                {F_THREAD, "С резьбой"},
                {F_AUTO, "Автомат M99"},
                {F_TAIL, "Хвост за M30"}
        };
        float d = activity.getResources().getDisplayMetrics().density;
        for (String[] def : defs) {
            TextView chip = new TextView(activity);
            chip.setText(def[1]);
            chip.setTextSize(12f);
            boolean sel = activeFilter.equals(def[0]);
            chip.setBackgroundResource(sel ? R.drawable.rev_bg_chip_accent : R.drawable.rev_bg_chip_neutral);
            chip.setTextColor(activity.getColor(sel ? R.color.rev_accent_amber : R.color.rev_text_secondary));
            chip.setPadding(Math.round(11 * d), Math.round(6 * d), Math.round(11 * d), Math.round(6 * d));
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
