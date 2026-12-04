package com.cnc.calculator.revisor.storage;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AtomicFile;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.cnc.calculator.revisor.engine.MachineCompareEngine;
import com.cnc.calculator.revisor.engine.NcAnalyzer;
import com.cnc.calculator.revisor.engine.NcParser;
import com.cnc.calculator.revisor.model.AnalysisReport;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.model.MachineComparison;

public class AppStateStore {

    private static final String PREFS = "revizor_prefs";
    private static final String KEY_LIMIT = "program_limit";
    private static final String KEY_M1_NAME = "m1_name";
    private static final String KEY_M2_NAME = "m2_name";
    private static final String KEY_MARKED_DELETE = "marked_delete_ids";
    private static final String KEY_DONE_ON_MACHINE = "done_on_machine_ids";
    private static final String KEY_FAVORITES = "library_favorites";
    private static final String FILE_M1_CACHE = "cached_machine1.nc";
    private static final String FILE_M2_CACHE = "cached_machine2.nc";

    private final Context appContext;
    private final SharedPreferences prefs;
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

    public synchronized void restoreCachedBackupsSync() {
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

    public synchronized AnalysisReport loadMachine1Sync(String fileName, String content) throws IOException {
        List<CncProgram> progs = NcParser.parse(content);
        AnalysisReport rep = NcAnalyzer.analyze(fileName, progs);
        if (progs.isEmpty()) return rep;
        writeCacheFile(FILE_M1_CACHE, content);
        this.machine1Report = rep;
        markedForDeletion.clear();
        doneOnMachine.clear();
        saveSets();
        prefs.edit().putString(KEY_M1_NAME, fileName).apply();
        rebuildComparison();
        return rep;
    }

    public synchronized AnalysisReport loadMachine2Sync(String fileName, String content) throws IOException {
        List<CncProgram> progs = NcParser.parse(content);
        AnalysisReport rep = NcAnalyzer.analyze(fileName, progs);
        if (progs.isEmpty()) return rep;
        writeCacheFile(FILE_M2_CACHE, content);
        this.machine2Report = rep;
        prefs.edit().putString(KEY_M2_NAME, fileName).apply();
        rebuildComparison();
        return rep;
    }

    public synchronized void clearMachine2() {
        this.machine2Report = null;
        this.comparison = null;
        prefs.edit().remove(KEY_M2_NAME).apply();
        cacheFile(FILE_M2_CACHE).delete();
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

    public String getMachineName(int machine) {
        return prefs.getString("machine_name_" + machine, "Станок " + machine);
    }

    public void setMachineName(int machine, String name) {
        prefs.edit().putString("machine_name_" + machine, name).apply();
    }

    public Set<String> getFavorites() {
        return new HashSet<>(prefs.getStringSet(KEY_FAVORITES, Collections.emptySet()));
    }

    public void toggleFavorite(String key) {
        Set<String> favorites = getFavorites();
        if (!favorites.add(key)) favorites.remove(key);
        prefs.edit().putStringSet(KEY_FAVORITES, favorites).apply();
    }

    public void setProgramLimit(int limit) {
        if (limit < 50) limit = 50;
        if (limit > 9999) limit = 9999;
        this.programLimit = limit;
        prefs.edit().putInt(KEY_LIMIT, limit).apply();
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
    }

    public void markMultipleForDeletion(List<String> ids) {
        markedForDeletion.addAll(ids);
        saveSets();
    }

    public void clearAllDeletionMarks() {
        markedForDeletion.clear();
        doneOnMachine.clear();
        saveSets();
    }

    public Set<String> getMarkedForDeletion() {
        return new HashSet<>(markedForDeletion);
    }

    public void setDoneOnMachine(String programId, boolean done) {
        if (done) doneOnMachine.add(programId);
        else doneOnMachine.remove(programId);
        saveSets();
    }

    public Set<String> getDoneOnMachine() {
        return new HashSet<>(doneOnMachine);
    }

    private void saveSets() {
        prefs.edit()
                .putStringSet(KEY_MARKED_DELETE, new HashSet<>(markedForDeletion))
                .putStringSet(KEY_DONE_ON_MACHINE, new HashSet<>(doneOnMachine))
                .apply();
    }

    private void writeCacheFile(String name, String text) throws IOException {
        AtomicFile file = cacheFile(name);
        FileOutputStream stream = file.startWrite();
        try {
            stream.write(text.getBytes(StandardCharsets.UTF_8));
            file.finishWrite(stream);
        } catch (IOException e) {
            file.failWrite(stream);
            throw e;
        }
    }

    private String readCacheFile(String name) {
        try {
            return new String(cacheFile(name).readFully(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    private AtomicFile cacheFile(String name) {
        return new AtomicFile(appContext.getFileStreamPath(name));
    }
}
