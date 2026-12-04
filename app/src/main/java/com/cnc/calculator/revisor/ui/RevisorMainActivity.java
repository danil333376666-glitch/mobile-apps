package com.cnc.calculator.revisor.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.engine.DemoBackupProvider;
import com.cnc.calculator.revisor.engine.NcParser;
import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.storage.AppStateStore;
import com.cnc.calculator.revisor.storage.RevisorStoreProvider;

public class RevisorMainActivity extends Activity implements AppStateStore.Listener {

    private static final int REQ_OPEN_M1 = 1001;
    private static final int REQ_OPEN_M2 = 1002;
    private static final int REQ_SAVE_EXPORT = 1003;

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AppStateStore store;
    private TextView tvFileName;
    private TextView tvCapacityStats;
    private TextView tvMarkedBadge;
    private ProgressBar progressCapacity;
    private ProgressBar progressLoading;
    private FrameLayout tabContainer;

    private AuditTabController auditTab;
    private ProgramsTabController programsTab;
    private CompareTabController compareTab;
    private CleanupTabController cleanupTab;

    private ImageView[] tabIcons;
    private TextView[] tabTexts;
    private int currentTab = 0;

    private String pendingExportContent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.rev_activity_main);

        store = RevisorStoreProvider.get(this);
        tvFileName = findViewById(R.id.rev_tvFileName);
        tvCapacityStats = findViewById(R.id.rev_tvCapacityStats);
        tvMarkedBadge = findViewById(R.id.rev_tvMarkedBadge);
        progressCapacity = findViewById(R.id.rev_progressCapacity);
        progressLoading = findViewById(R.id.rev_progressLoading);
        tabContainer = findViewById(R.id.rev_tabContainer);

        Button btnOpenFile = findViewById(R.id.rev_btnOpenFile);
        ImageButton btnSettings = findViewById(R.id.rev_btnSettings);
        btnOpenFile.setOnClickListener(v -> openMachine1File());
        btnSettings.setOnClickListener(v -> showSettingsDialog());
        findViewById(R.id.rev_btnMainBack).setOnClickListener(v -> finish());

        auditTab = new AuditTabController(this, store, tabContainer);
        programsTab = new ProgramsTabController(this, store, tabContainer);
        compareTab = new CompareTabController(this, store, tabContainer);
        cleanupTab = new CleanupTabController(this, store, tabContainer);

        tabContainer.addView(auditTab.getView());
        tabContainer.addView(programsTab.getView());
        tabContainer.addView(compareTab.getView());
        tabContainer.addView(cleanupTab.getView());

        tabIcons = new ImageView[]{
                findViewById(R.id.rev_tabIconAudit),
                findViewById(R.id.rev_tabIconPrograms),
                findViewById(R.id.rev_tabIconCompare),
                findViewById(R.id.rev_tabIconCleanup)
        };
        tabTexts = new TextView[]{
                findViewById(R.id.rev_tabTextAudit),
                findViewById(R.id.rev_tabTextPrograms),
                findViewById(R.id.rev_tabTextCompare),
                findViewById(R.id.rev_tabTextCleanup)
        };

        findViewById(R.id.rev_tabBtnAudit).setOnClickListener(v -> selectTab(0));
        findViewById(R.id.rev_tabBtnPrograms).setOnClickListener(v -> selectTab(1));
        findViewById(R.id.rev_tabBtnCompare).setOnClickListener(v -> selectTab(2));
        findViewById(R.id.rev_tabBtnCleanup).setOnClickListener(v -> selectTab(3));

        selectTab(0);

        if (store.getMachine1Report() == null) {
            setLoading(true);
            ioExecutor.execute(() -> {
                store.restoreCachedBackupsSync();
                mainHandler.post(() -> {
                    setLoading(false);
                    store.notifyListeners();
                });
            });
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        store.addListener(this);
        renderAll();
    }

    @Override
    protected void onStop() {
        store.removeListener(this);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        ioExecutor.shutdown();
        super.onDestroy();
    }

    @Override
    public void onStateUpdated() {
        mainHandler.post(this::renderAll);
    }

    private void selectTab(int index) {
        currentTab = index;
        auditTab.getView().setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        programsTab.getView().setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        compareTab.getView().setVisibility(index == 2 ? View.VISIBLE : View.GONE);
        cleanupTab.getView().setVisibility(index == 3 ? View.VISIBLE : View.GONE);

        int activeCol = getColor(R.color.rev_accent_amber);
        int idleCol = getColor(R.color.rev_text_secondary);
        for (int i = 0; i < 4; i++) {
            boolean sel = (i == index);
            tabIcons[i].setColorFilter(sel ? activeCol : idleCol);
            tabTexts[i].setTextColor(sel ? activeCol : idleCol);
            tabTexts[i].setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
        }
        renderCurrentTab();
    }

    private void renderAll() {
        updateHeader();
        renderCurrentTab();
    }

    private void renderCurrentTab() {
        if (currentTab == 0) auditTab.render();
        else if (currentTab == 1) programsTab.render();
        else if (currentTab == 2) compareTab.render();
        else if (currentTab == 3) cleanupTab.render();
    }

    public void openMachine1File() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_OPEN_M1);
    }

    public void openMachine2File() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_OPEN_M2);
    }

    public void requestSaveFile(String suggestedFileName, String content) {
        this.pendingExportContent = content;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, suggestedFileName);
        startActivityForResult(intent, REQ_SAVE_EXPORT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_OPEN_M1) {
            loadUriIntoMachine(uri, 1);
        } else if (requestCode == REQ_OPEN_M2) {
            loadUriIntoMachine(uri, 2);
        } else if (requestCode == REQ_SAVE_EXPORT && pendingExportContent != null) {
            writeExportToUri(uri, pendingExportContent);
            pendingExportContent = null;
        }
    }

    public void loadDemoBackup() {
        setLoading(true);
        ioExecutor.execute(() -> {
            AnalysisReport rep = store.loadMachine1Sync("demo_haas_st10.nc", DemoBackupProvider.getDemoBackup());
            mainHandler.post(() -> {
                setLoading(false);
                store.notifyListeners();
                Toast.makeText(this, "Загружено демо: " + rep.programs.size() + " программ", Toast.LENGTH_SHORT).show();
            });
        });
    }

    public void openProgramDetail(String programId) {
        Intent i = new Intent(this, RevisorProgramDetailActivity.class);
        i.putExtra(RevisorProgramDetailActivity.EXTRA_PROGRAM_ID, programId);
        startActivity(i);
    }

    public void openDiffSameMachine(String idA, String idB) {
        Intent i = new Intent(this, RevisorDiffActivity.class);
        i.putExtra(RevisorDiffActivity.EXTRA_ID_A, idA);
        i.putExtra(RevisorDiffActivity.EXTRA_ID_B, idB);
        i.putExtra(RevisorDiffActivity.EXTRA_CROSS_MACHINE, false);
        startActivity(i);
    }

    public void openDiffCrossMachine(String idM1, String idM2) {
        Intent i = new Intent(this, RevisorDiffActivity.class);
        i.putExtra(RevisorDiffActivity.EXTRA_ID_A, idM1);
        i.putExtra(RevisorDiffActivity.EXTRA_ID_B, idM2);
        i.putExtra(RevisorDiffActivity.EXTRA_CROSS_MACHINE, true);
        startActivity(i);
    }

    private void loadUriIntoMachine(Uri uri, int machineIndex) {
        setLoading(true);
        ioExecutor.execute(() -> {
            try {
                String name = resolveFileName(uri);
                byte[] bytes = readAllBytes(uri);
                String text = NcParser.decodeSmart(bytes);
                AnalysisReport rep = (machineIndex == 1)
                        ? store.loadMachine1Sync(name, text)
                        : store.loadMachine2Sync(name, text);

                mainHandler.post(() -> {
                    setLoading(false);
                    store.notifyListeners();
                    if (rep.programs.isEmpty()) {
                        Toast.makeText(this, "В файле не найдено программ формата Oxxxxx", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Станок " + machineIndex + ": загружено " + rep.programs.size() + " программ", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setLoading(false);
                    Toast.makeText(this, "Ошибка чтения файла: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void writeExportToUri(Uri uri, String content) {
        setLoading(true);
        ioExecutor.execute(() -> {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os != null) {
                    os.write(content.getBytes(StandardCharsets.UTF_8));
                    os.flush();
                }
                mainHandler.post(() -> {
                    setLoading(false);
                    Toast.makeText(this, "Файл успешно сохранён", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setLoading(false);
                    Toast.makeText(this, "Ошибка сохранения: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private byte[] readAllBytes(Uri uri) throws Exception {
        try (InputStream is = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            if (is == null) return new byte[0];
            byte[] buf = new byte[16384];
            int n;
            while ((n = is.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        }
    }

    private String resolveFileName(Uri uri) {
        String result = "backup.nc";
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String n = cursor.getString(idx);
                    if (n != null && !n.trim().isEmpty()) result = n;
                }
            }
        } catch (Exception ignored) {}
        return result;
    }

    private void setLoading(boolean loading) {
        progressLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void updateHeader() {
        AnalysisReport rep = store.getMachine1Report();
        int limit = store.getProgramLimit();
        progressCapacity.setMax(limit);

        if (rep == null) {
            tvFileName.setText("Файл не загружен (автономный режим)");
            tvCapacityStats.setText("Память станка: 0 / " + limit);
            progressCapacity.setProgress(0);
            tvMarkedBadge.setVisibility(View.GONE);
            return;
        }

        int total = rep.programs.size();
        int marked = store.getMarkedCount();
        int free = limit - total;

        tvFileName.setText(rep.fileName + " • оффлайн");
        String freeLabel = free >= 0
                ? ("свободно " + free)
                : ("ПРЕВЫШЕНИЕ на " + Math.abs(free));
        tvCapacityStats.setText("Память: " + total + " / " + limit + " (" + freeLabel + ")");
        progressCapacity.setProgress(Math.min(total, limit));

        double ratio = limit > 0 ? (total / (double) limit) : 0;
        int barColor;
        if (ratio >= 0.92) barColor = getColor(R.color.rev_accent_red);
        else if (ratio >= 0.80) barColor = getColor(R.color.rev_accent_amber);
        else barColor = getColor(R.color.rev_accent_green);
        progressCapacity.setProgressTintList(ColorStateList.valueOf(barColor));

        if (marked > 0) {
            tvMarkedBadge.setVisibility(View.VISIBLE);
            tvMarkedBadge.setText("К удалению: " + marked);
        } else {
            tvMarkedBadge.setVisibility(View.GONE);
        }
    }

    private void showSettingsDialog() {
        String[] options = new String[]{
                "Изменить лимит памяти станка (сейчас: " + store.getProgramLimit() + ")",
                "Загрузить тестовый бэкап (демо)",
                "О приложении (Ревизор ЧПУ v1.1)"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Настройки станка")
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        showLimitInputDialog();
                    } else if (which == 1) {
                        loadDemoBackup();
                    } else if (which == 2) {
                        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                                .setTitle("Ревизор ЧПУ v1.1")
                                .setMessage("Автономный анализатор бэкапов ЧПУ (Haas / Fanuc).\n\n"
                                        + "• Работает на 100% без интернета\n"
                                        + "• Поиск дублей кода, версий и опечаток чертежей\n"
                                        + "• Защита макросов G65 / M98 и системных O9xxx\n"
                                        + "• Сравнение кода (Diff) и сверка 2 станков\n"
                                        + "• Экспорт очищенного .nc без потерь")
                                .setPositiveButton("ОК", null)
                                .show();
                    }
                })
                .show();
    }

    private void showLimitInputDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 24, 48, 8);

        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setText(String.valueOf(store.getProgramLimit()));
        et.setHint("Например: 500");
        box.addView(et);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Лимит программ в памяти станка")
                .setMessage("Для Haas Classic Control стандартный лимит — 500 программ.")
                .setView(box)
                .setPositiveButton("Сохранить", (d, w) -> {
                    try {
                        int val = Integer.parseInt(et.getText().toString().trim());
                        store.setProgramLimit(val);
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Отмена", null)
                .show();
    }
}
