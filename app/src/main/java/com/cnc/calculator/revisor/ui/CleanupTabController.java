package com.cnc.calculator.revisor.ui;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.engine.ExportManager;
import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.AuditFinding;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.storage.AppStateStore;

public class CleanupTabController {

    private final RevisorMainActivity activity;
    private final AppStateStore store;
    private final View rootView;
    private final TextView tvForecast;
    private final TextView tvListHeader;
    private final CleanupAdapter adapter;

    public CleanupTabController(RevisorMainActivity activity, AppStateStore store, ViewGroup parent) {
        this.activity = activity;
        this.store = store;
        this.rootView = LayoutInflater.from(activity).inflate(R.layout.rev_fragment_cleanup, parent, false);

        tvForecast = rootView.findViewById(R.id.rev_tvCleanupForecast);
        tvListHeader = rootView.findViewById(R.id.rev_tvCleanupListHeader);

        ListView lv = rootView.findViewById(R.id.rev_lvCleanupList);
        adapter = new CleanupAdapter(store, p -> activity.openProgramDetail(p.programId));
        lv.setAdapter(adapter);

        rootView.findViewById(R.id.rev_btnExportCleanNc).setOnClickListener(v -> exportCleanNc());
        rootView.findViewById(R.id.rev_btnCopyChecklist).setOnClickListener(v -> copyChecklist());
        rootView.findViewById(R.id.rev_btnSelectAutoTrash).setOnClickListener(v -> autoSelectRecommended());
        rootView.findViewById(R.id.rev_btnMoreExports).setOnClickListener(v -> showMoreExportsDialog());
        rootView.findViewById(R.id.rev_btnClearAllMarks).setOnClickListener(v -> {
            if (store.getMarkedCount() == 0) return;
            new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Снять все отметки?")
                    .setMessage("Список программ на удаление будет очищен.")
                    .setPositiveButton("Сбросить", (d, w) -> store.clearAllDeletionMarks())
                    .setNegativeButton("Отмена", null)
                    .show();
        });
    }

    public View getView() {
        return rootView;
    }

    public void render() {
        AnalysisReport rep = store.getMachine1Report();
        int limit = store.getProgramLimit();
        if (rep == null) {
            tvForecast.setText("Файл не загружен");
            tvListHeader.setText("Чек-лист удаления (0)");
            adapter.setItems(new ArrayList<>());
            return;
        }

        List<CncProgram> marked = store.getMarkedProgramsOrdered();
        int total = rep.programs.size();
        int del = marked.size();
        int remain = total - del;
        int freeAfter = limit - remain;
        int done = store.getDoneOnMachine().size();

        tvForecast.setText("Было: " + total + "  →  Удалить: " + del
                + "  →  Останется: " + remain + " / " + limit + " (свободно " + freeAfter + ")");
        tvListHeader.setText("Чек-лист удаления на стойке: отмечено " + del + " (удалено: " + done + ")");
        adapter.setItems(marked);
    }

    private void exportCleanNc() {
        AnalysisReport rep = store.getMachine1Report();
        if (rep == null) {
            Toast.makeText(activity, "Сначала откройте файл .nc", Toast.LENGTH_SHORT).show();
            return;
        }
        String cleanContent = ExportManager.buildCleanNc(rep, store.getMarkedForDeletion());
        String baseName = stripExt(rep.fileName) + "_clean.nc";
        activity.requestSaveFile(baseName, cleanContent);
    }

    private void copyChecklist() {
        AnalysisReport rep = store.getMachine1Report();
        if (rep == null || store.getMarkedCount() == 0) {
            Toast.makeText(activity, "Список на удаление пуст", Toast.LENGTH_SHORT).show();
            return;
        }
        String text = ExportManager.buildDeletionChecklist(rep, store.getMarkedForDeletion(), store.getDoneOnMachine());
        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Чек-лист ЧПУ", text));
            Toast.makeText(activity, "Чек-лист скопирован в буфер", Toast.LENGTH_SHORT).show();
        }
    }

    private void autoSelectRecommended() {
        AnalysisReport rep = store.getMachine1Report();
        if (rep == null) return;
        Set<String> rec = new LinkedHashSet<>();
        for (AuditFinding f : rep.findings) {
            for (String id : f.recommendedDeleteIds) {
                CncProgram p = rep.byId.get(id);
                if (p != null && !p.isProtected) {
                    rec.add(id);
                }
            }
        }
        if (rec.isEmpty()) {
            Toast.makeText(activity, "Автоматических кандидатов не найдено", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Отметить безопасный мусор и дубли?")
                .setMessage("Будет отмечено " + rec.size() + " программ (пустые, заглушки M30, кулачки и очевидные старые дубли). Защищённые макросы не трогаются.")
                .setPositiveButton("Отметить (" + rec.size() + ")", (d, w) ->
                        store.markMultipleForDeletion(new ArrayList<>(rec)))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showMoreExportsDialog() {
        AnalysisReport rep = store.getMachine1Report();
        if (rep == null) {
            Toast.makeText(activity, "Сначала откройте файл .nc", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] opts = new String[]{
                "Сохранить компактную выжимку .txt (~30 КБ)",
                "Разрезать пополам: сохранить Часть 1 из 2 (.nc)",
                "Разрезать пополам: сохранить Часть 2 из 2 (.nc)",
                "Сохранить чек-лист удаления (.txt)"
        };
        new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Дополнительный экспорт")
                .setItems(opts, (d, which) -> {
                    String base = stripExt(rep.fileName);
                    if (which == 0) {
                        activity.requestSaveFile(base + "_digest.txt", ExportManager.buildCompactDigest(rep));
                    } else if (which == 1) {
                        List<String> parts = ExportManager.splitIntoParts(rep, 2);
                        activity.requestSaveFile(base + "_part1.nc", parts.get(0));
                    } else if (which == 2) {
                        List<String> parts = ExportManager.splitIntoParts(rep, 2);
                        String p2 = parts.size() > 1 ? parts.get(1) : parts.get(0);
                        activity.requestSaveFile(base + "_part2.nc", p2);
                    } else if (which == 3) {
                        activity.requestSaveFile(base + "_checklist.txt",
                                ExportManager.buildDeletionChecklist(rep, store.getMarkedForDeletion(), store.getDoneOnMachine()));
                    }
                })
                .show();
    }

    private String stripExt(String name) {
        if (name == null) return "backup";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
