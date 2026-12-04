package com.cnc.calculator.revisor.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.engine.ExportManager;
import com.cnc.calculator.revisor.engine.GCodeHighlighter;
import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.storage.AppStateStore;
import com.cnc.calculator.revisor.storage.RevisorStoreProvider;

public class RevisorProgramDetailActivity extends Activity {

    public static final String EXTRA_PROGRAM_ID = "extra_program_id";

    private AppStateStore store;
    private CncProgram program;
    private Button btnToggleDelete;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.rev_activity_program_detail);

        store = RevisorStoreProvider.get(this);
        String progId = getIntent().getStringExtra(EXTRA_PROGRAM_ID);
        AnalysisReport rep = store.getMachine1Report();
        if (rep == null || progId == null || !rep.byId.containsKey(progId)) {
            finish();
            return;
        }
        program = rep.byId.get(progId);

        TextView tvHeader = findViewById(R.id.rev_tvDetailHeader);
        TextView tvSubtitle = findViewById(R.id.rev_tvDetailSubtitle);
        TextView tvPassport = findViewById(R.id.rev_tvDetailPassport);
        TextView tvProtection = findViewById(R.id.rev_tvDetailProtection);
        TextView tvCode = findViewById(R.id.rev_tvDetailCode);
        btnToggleDelete = findViewById(R.id.rev_btnDetailToggleDelete);

        tvHeader.setText(program.programId);
        tvSubtitle.setText(program.getDisplayTitle());

        StringBuilder pass = new StringBuilder();
        pass.append("Инструменты: ").append(program.getToolsSummary()).append("\n");
        pass.append("Циклы: ").append(program.getCyclesSummary());
        if (!program.threadPitches.isEmpty()) {
            pass.append("  Резьба: ").append(String.join(", ", program.threadPitches));
        }
        pass.append("\nГабариты: ").append(program.getDimensionsSummary());
        pass.append("\nСтрок: ").append(program.activeCodeLines).append(" рабочих");
        if (program.tailCodeLines > 0) {
            pass.append(" + ").append(program.tailCodeLines).append(" за M30 (не исполн.)");
        }
        if (!program.callsPrograms.isEmpty()) {
            pass.append("\nВызывает подпрограммы: ").append(program.callsPrograms);
        }
        tvPassport.setText(pass.toString());

        if (program.isProtected) {
            tvProtection.setVisibility(View.VISIBLE);
            tvProtection.setText("ЗАЩИЩЕНО: " + program.protectedReason);
        } else {
            tvProtection.setVisibility(View.GONE);
        }

        tvCode.setText(GCodeHighlighter.highlight(this, program.rawText));
        updateDeleteButton();

        findViewById(R.id.rev_btnDetailBack).setOnClickListener(v -> finish());
        findViewById(R.id.rev_btnDetailCopy).setOnClickListener(v -> showCopyOptions());
        btnToggleDelete.setOnClickListener(v -> handleToggleDelete());
        findViewById(R.id.rev_btnDetailCompareWith).setOnClickListener(v -> showComparePicker(rep));
    }

    private void updateDeleteButton() {
        boolean marked = store.isMarkedForDeletion(program.programId);
        if (marked) {
            btnToggleDelete.setText("Снять пометку удаления");
            btnToggleDelete.setBackgroundResource(R.drawable.rev_bg_btn_neutral);
        } else {
            btnToggleDelete.setText("Пометить на удаление");
            btnToggleDelete.setBackgroundResource(R.drawable.rev_bg_btn_red);
        }
    }

    private void handleToggleDelete() {
        boolean currentlyMarked = store.isMarkedForDeletion(program.programId);
        if (!currentlyMarked && program.isProtected) {
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Программа защищена!")
                    .setMessage(program.programId + " защищена (" + program.protectedReason + "). Пометить на удаление?")
                    .setPositiveButton("Да, пометить", (d, w) -> {
                        store.setMarkedForDeletion(program.programId, true);
                        updateDeleteButton();
                    })
                    .setNegativeButton("Отмена", null)
                    .show();
        } else {
            store.setMarkedForDeletion(program.programId, !currentlyMarked);
            updateDeleteButton();
        }
    }

    private void showCopyOptions() {
        if (program.tailCodeLines > 0 && !program.isStubBeforeM30) {
            String[] opts = new String[]{
                    "Скопировать полный исходный код",
                    "Скопировать очищенный (без хвоста после M30)"
            };
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Копирование G-кода")
                    .setItems(opts, (d, which) -> {
                        String txt = which == 0 ? program.rawText : ExportManager.stripDeadTail(program);
                        copyToClipboard(txt);
                    })
                    .show();
        } else {
            copyToClipboard(program.rawText);
        }
    }

    private void copyToClipboard(String txt) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(program.programId, txt));
            Toast.makeText(this, "Код " + program.programId + " скопирован", Toast.LENGTH_SHORT).show();
        }
    }

    private void showComparePicker(AnalysisReport rep) {
        List<CncProgram> others = new ArrayList<>();
        for (CncProgram p : rep.programs) {
            if (!p.programId.equals(program.programId)) others.add(p);
        }
        String[] labels = new String[others.size()];
        for (int i = 0; i < others.size(); i++) {
            labels[i] = others.get(i).programId + " — " + others.get(i).getDisplayTitle();
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Сравнить " + program.programId + " с:")
                .setItems(labels, (d, which) -> {
                    Intent i = new Intent(this, RevisorDiffActivity.class);
                    i.putExtra(RevisorDiffActivity.EXTRA_ID_A, program.programId);
                    i.putExtra(RevisorDiffActivity.EXTRA_ID_B, others.get(which).programId);
                    i.putExtra(RevisorDiffActivity.EXTRA_CROSS_MACHINE, false);
                    startActivity(i);
                })
                .show();
    }
}
