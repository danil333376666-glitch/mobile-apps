package com.cnc.calculator.revisor.storage;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import com.cnc.calculator.revisor.engine.MachineCompareEngine;
import com.cnc.calculator.revisor.engine.NcAnalyzer;
import com.cnc.calculator.revisor.engine.NcParser;
import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.model.MachineComparison;

public class AppStateStore {

    public interface Listener {
        void onStateUpdated();
    }

    private static final String PREFS = "revizor_prefs";
    private static final String KEY_LIMIT = "program_limit";
    private static final String KEY_M1_NAME = "m1_name";
    private static final String KEY_M2_NAME = "m2_name";
    private static final String KEY_MARKED_DELETE = "marked_delete_ids";
    private static final String KEY_DONE_ON_MACHINE = "done_on_machine_ids";
    private static final String FILE_M1_CACHE = "cached_machine1.nc";
    private static final String FILE_M2_CACHE = "cached_machine2.nc";

    private final Context appContext;
    private final SharedPreferences prefs;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    private AnalysisReport machine1Report;
    private AnalysisReport machine2Report;
    private MachineComparison comparison;

    private final Set<String> markedForDeletion = new HashSet<>();
    private final Set<String> doneOnMachine = new HashSet<>();
    private int programLimit = 500;

    public AppStateStore(Context context) {
        this.appContext = context.getApplicationContext();
        this.prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.programLimit = prefs.getInt(KEY_LIMIT, 500);
        this.markedForDeletion.addAll(prefs.getStringSet(KEY_MARKED_DELETE, Collections.emptySet()));
        this.doneOnMachine.addAll(prefs.getStringSet(KEY_DONE_ON_MACHINE, Collections.emptySet()));
    }

    public void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public void notifyListeners() {
        for (Listener l : listeners) {
            l.onStateUpdated();
        }
    }

    public void restoreCachedBackupsSync() {
        String m1Name = prefs.getString(KEY_M1_NAME, null);
        String m1Text = readCacheFile(FILE_M1_CACHE);
        if (m1Name != null && m1Text != null && !m1Text.isEmpty()) {
            List<CncProgram> progs = NcParser.parse(m1Text);
            if (!progs.isEmpty()) {
                machine1Report = NcAnalyzer.analyze(m1Name, progs);
            }
        }
        String m2Name = prefs.getString(KEY_M2_NAME, null);
        String m2Text = readCacheFile(FILE_M2_CACHE);
        if (m2Name != null && m2Text != null && !m2Text.isEmpty()) {
            List<CncProgram> progs2 = NcParser.parse(m2Text);
            if (!progs2.isEmpty()) {
                machine2Report = NcAnalyzer.analyze(m2Name, progs2);
            }
        }
        rebuildComparison();
    }

    public AnalysisReport loadMachine1Sync(String fileName, String content) {
        List<CncProgram> progs = NcParser.parse(content);
        AnalysisReport rep = NcAnalyzer.analyze(fileName, progs);
        this.machine1Report = rep;
        // Clean marks that no longer exist in newly loaded file
        markedForDeletion.clear();
        doneOnMachine.clear();
        saveSets();
        prefs.edit().putString(KEY_M1_NAME, fileName).apply();
        writeCacheFile(FILE_M1_CACHE, content);
        rebuildComparison();
        return rep;
    }

    public AnalysisReport loadMachine2Sync(String fileName, String content) {
        List<CncProgram> progs = NcParser.parse(content);
        AnalysisReport rep = NcAnalyzer.analyze(fileName, progs);
        this.machine2Report = rep;
        prefs.edit().putString(KEY_M2_NAME, fileName).apply();
        writeCacheFile(FILE_M2_CACHE, content);
        rebuildComparison();
        return rep;
    }

    public void clearMachine2() {
        this.machine2Report = null;
        this.comparison = null;
        prefs.edit().remove(KEY_M2_NAME).apply();
        File f = new File(appContext.getFilesDir(), FILE_M2_CACHE);
        if (f.exists()) f.delete();
        notifyListeners();
    }

    private void rebuildComparison() {
        if (machine1Report != null && machine2Report != null) {
            comparison = MachineCompareEngine.compare(machine1Report, machine2Report);
        } else {
            comparison = null;
        }
    }

    public AnalysisReport getMachine1Report() {
        return machine1Report;
    }

    public AnalysisReport getMachine2Report() {
        return machine2Report;
    }

    public MachineComparison getComparison() {
        return comparison;
    }

    public int getProgramLimit() {
        return programLimit;
    }

    public void setProgramLimit(int limit) {
        if (limit < 50) limit = 50;
        if (limit > 9999) limit = 9999;
        this.programLimit = limit;
        prefs.edit().putInt(KEY_LIMIT, limit).apply();
        notifyListeners();
    }

    public boolean isMarkedForDeletion(String programId) {
        return markedForDeletion.contains(programId);
    }

    public void setMarkedForDeletion(String programId, boolean marked) {
        if (marked) {
            markedForDeletion.add(programId);
        } else {
            markedForDeletion.remove(programId);
            doneOnMachine.remove(programId);
        }
        saveSets();
        notifyListeners();
    }

    public void markMultipleForDeletion(List<String> ids) {
        markedForDeletion.addAll(ids);
        saveSets();
        notifyListeners();
    }

    public void clearAllDeletionMarks() {
        markedForDeletion.clear();
        doneOnMachine.clear();
        saveSets();
        notifyListeners();
    }

    public Set<String> getMarkedForDeletion() {
        return new HashSet<>(markedForDeletion);
    }

    public int getMarkedCount() {
        return markedForDeletion.size();
    }

    public boolean isDoneOnMachine(String programId) {
        return doneOnMachine.contains(programId);
    }

    public void setDoneOnMachine(String programId, boolean done) {
        if (done) doneOnMachine.add(programId);
        else doneOnMachine.remove(programId);
        saveSets();
        notifyListeners();
    }

    public Set<String> getDoneOnMachine() {
        return new HashSet<>(doneOnMachine);
    }

    public List<CncProgram> getMarkedProgramsOrdered() {
        List<CncProgram> list = new ArrayList<>();
        if (machine1Report == null) return list;
        for (CncProgram p : machine1Report.programs) {
            if (markedForDeletion.contains(p.programId)) {
                list.add(p);
            }
        }
        return list;
    }

    private void saveSets() {
        prefs.edit()
                .putStringSet(KEY_MARKED_DELETE, new HashSet<>(markedForDeletion))
                .putStringSet(KEY_DONE_ON_MACHINE, new HashSet<>(doneOnMachine))
                .apply();
    }

    private void writeCacheFile(String name, String text) {
        try (FileOutputStream fos = new FileOutputStream(new File(appContext.getFilesDir(), name))) {
            fos.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    private String readCacheFile(String name) {
        File f = new File(appContext.getFilesDir(), name);
        if (!f.exists()) return null;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int read = fis.read(buf);
            if (read <= 0) return null;
            return new String(buf, 0, read, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }
}
