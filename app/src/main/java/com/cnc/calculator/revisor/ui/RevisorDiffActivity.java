package com.cnc.calculator.revisor.ui;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.engine.LineDiffEngine;
import com.cnc.calculator.revisor.engine.NcAnalyzer;
import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.model.DiffLine;
import com.cnc.calculator.revisor.storage.AppStateStore;
import com.cnc.calculator.revisor.storage.RevisorStoreProvider;

public class RevisorDiffActivity extends Activity {

    public static final String EXTRA_ID_A = "extra_id_a";
    public static final String EXTRA_ID_B = "extra_id_b";
    public static final String EXTRA_CROSS_MACHINE = "extra_cross_machine";

    private AppStateStore store;
    private CncProgram progA;
    private CncProgram progB;
    private boolean crossMachine;

    private final List<DiffLine> allLines = new ArrayList<>();
    private DiffAdapter adapter;
    private CheckBox cbOnlyChanges;
    private Button btnMarkA;
    private Button btnMarkB;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.rev_activity_diff);

        store = RevisorStoreProvider.get(this);
        String idA = getIntent().getStringExtra(EXTRA_ID_A);
        String idB = getIntent().getStringExtra(EXTRA_ID_B);
        crossMachine = getIntent().getBooleanExtra(EXTRA_CROSS_MACHINE, false);

        AnalysisReport m1 = store.getMachine1Report();
        AnalysisReport m2 = store.getMachine2Report();
        if (m1 == null || idA == null || idB == null) {
            finish();
            return;
        }
        progA = m1.byId.get(idA);
        progB = crossMachine
                ? (m2 != null ? m2.byId.get(idB) : null)
                : m1.byId.get(idB);

        if (progA == null || progB == null) {
            finish();
            return;
        }

        TextView tvTitle = findViewById(R.id.rev_tvDiffTitle);
        TextView tvSummary = findViewById(R.id.rev_tvDiffSummary);
        cbOnlyChanges = findViewById(R.id.rev_cbOnlyChanges);
        btnMarkA = findViewById(R.id.rev_btnDiffMarkA);
        btnMarkB = findViewById(R.id.rev_btnDiffMarkB);

        tvTitle.setText((crossMachine ? "Ст.1 " : "A: ") + progA.programId
                + "  ↔  " + (crossMachine ? "Ст.2 " : "B: ") + progB.programId);

        int sim = NcAnalyzer.computeGeometrySimilarity(progA, progB);
        String summary = "A: " + progA.programId + " " + progA.getDisplayTitle() + " | T: " + progA.getToolsSummary()
                + "\nB: " + progB.programId + " " + progB.getDisplayTitle() + " | T: " + progB.getToolsSummary()
                + "\nСхожесть геометрии X/Z: " + sim + "%";
        tvSummary.setText(summary);

        ListView lv = findViewById(R.id.rev_lvDiffLines);
        adapter = new DiffAdapter();
        lv.setAdapter(adapter);

        findViewById(R.id.rev_btnDiffBack).setOnClickListener(v -> finish());
        cbOnlyChanges.setOnCheckedChangeListener((buttonView, isChecked) -> applyFilter());

        updateMarkButtons();
        btnMarkA.setOnClickListener(v -> {
            store.setMarkedForDeletion(progA.programId, !store.isMarkedForDeletion(progA.programId));
            updateMarkButtons();
        });
        if (crossMachine) {
            btnMarkB.setVisibility(View.GONE);
        } else {
            btnMarkB.setOnClickListener(v -> {
                store.setMarkedForDeletion(progB.programId, !store.isMarkedForDeletion(progB.programId));
                updateMarkButtons();
            });
        }

        Handler mainHandler = new Handler(Looper.getMainLooper());
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            List<DiffLine> diff = LineDiffEngine.diff(progA.rawText, progB.rawText);
            int added = 0, removed = 0;
            for (DiffLine dl : diff) {
                if (dl.type == DiffLine.Type.ADDED) added++;
                else if (dl.type == DiffLine.Type.REMOVED) removed++;
            }
            int finalAdded = added;
            int finalRemoved = removed;
            mainHandler.post(() -> {
                if (isDestroyed()) return;
                allLines.clear();
                allLines.addAll(diff);
                tvSummary.setText(summary + "  |  -" + finalRemoved + " / +" + finalAdded + " строк");
                applyFilter();
            });
        });
        executor.shutdown();
    }

    private void applyFilter() {
        if (!cbOnlyChanges.isChecked()) {
            adapter.setItems(allLines);
            return;
        }
        List<DiffLine> filtered = new ArrayList<>();
        for (DiffLine dl : allLines) {
            if (dl.type != DiffLine.Type.SAME) filtered.add(dl);
        }
        adapter.setItems(filtered);
    }

    private void updateMarkButtons() {
        boolean mA = store.isMarkedForDeletion(progA.programId);
        btnMarkA.setText(mA ? ("Снять: " + progA.programId) : ("Удалить " + progA.programId));
        if (!crossMachine) {
            boolean mB = store.isMarkedForDeletion(progB.programId);
            btnMarkB.setText(mB ? ("Снять: " + progB.programId) : ("Удалить " + progB.programId));
        }
    }
}
