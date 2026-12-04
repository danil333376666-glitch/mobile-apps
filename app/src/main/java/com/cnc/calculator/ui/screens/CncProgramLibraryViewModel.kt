package com.cnc.calculator.ui.screens

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cnc.calculator.revisor.engine.DemoBackupProvider
import com.cnc.calculator.revisor.engine.ExportManager
import com.cnc.calculator.revisor.engine.NcParser
import com.cnc.calculator.revisor.model.AnalysisReport
import com.cnc.calculator.revisor.model.CncProgram
import com.cnc.calculator.revisor.model.MachineComparison
import com.cnc.calculator.revisor.storage.RevisorStoreProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

internal data class CncLibraryState(
    val reports: List<AnalysisReport?>,
    val machineNames: List<String>,
    val comparison: MachineComparison?,
    val favorites: Set<String>,
    val eligibleMarks: Set<String>,
    val marked: Set<String>,
    val done: Set<String>,
    val programLimit: Int
)

internal enum class CncExport(val label: String, val suffix: String) {
    CLEAN("Копия .nc без отмеченных", "_clean.nc"),
    CHECKLIST("Чек-лист", "_checklist.txt"),
    DIGEST("Сводка по программам", "_digest.txt"),
    FIRST_PART("Разделить копию · часть 1", "_part1.nc"),
    SECOND_PART("Разделить копию · часть 2", "_part2.nc")
}

internal class CncProgramLibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val store = RevisorStoreProvider.get(application)
    private val resolver = application.contentResolver
    private var pendingExport: Pair<CncExport, AnalysisReport>? = null

    var state by mutableStateOf(snapshot())
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    init {
        runOperation {
            store.restoreCachedBackupsSync()
            null
        }
    }

    fun importFile(machine: Int, uri: Uri) = runOperation {
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } ?: "backup.nc"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Не удалось открыть файл")
        loadBackup(machine, name, NcParser.decodeSmart(bytes))
    }

    fun loadDemo(machine: Int) = runOperation {
        loadBackup(machine, "demo_haas_st10.nc", DemoBackupProvider.getDemoBackup())
    }

    private fun loadBackup(machine: Int, name: String, text: String): String {
        val report = if (machine == 1) store.loadMachine1Sync(name, text) else store.loadMachine2Sync(name, text)
        return if (report.programs.isEmpty()) {
            "В файле нет программ с заголовком O. Выберите текстовую резервную копию ЧПУ."
        } else {
            "$name · программ: ${report.programs.size}"
        }
    }

    fun renameMachine(machine: Int, name: String) = update { store.setMachineName(machine, name) }

    fun setProgramLimit(limit: Int) = update { store.setProgramLimit(limit) }

    fun clearSecondMachine() = update { store.clearMachine2() }

    fun toggleFavorite(machine: Int, program: CncProgram) =
        update { store.toggleFavorite(cncFavoriteKey(machine, program)) }

    fun toggleMark(program: CncProgram) = update {
        if (program.programId in state.eligibleMarks) {
            store.setMarkedForDeletion(program.programId, !store.isMarkedForDeletion(program.programId))
        }
    }

    fun setDone(program: CncProgram, done: Boolean) = update {
        if (store.isMarkedForDeletion(program.programId)) store.setDoneOnMachine(program.programId, done)
    }

    fun markRecommended() = update {
        val report = store.machine1Report ?: return@update
        val candidates = report.findings.flatMap { it.recommendedDeleteIds }.distinct()
            .filter { it in state.eligibleMarks }
        store.markMultipleForDeletion(candidates)
    }

    fun clearMarks() = update { store.clearAllDeletionMarks() }

    fun prepareExport(export: CncExport): String? {
        val report = state.reports[0] ?: return null
        pendingExport = export to report
        return report.fileName.substringBeforeLast('.') + export.suffix
    }

    fun finishExport(uri: Uri?) {
        val (export, report) = pendingExport ?: return
        pendingExport = null
        if (uri == null) return
        val marked = state.marked
        val done = state.done
        runOperation {
            val text = when (export) {
                CncExport.CLEAN -> ExportManager.buildCleanNc(report, marked)
                CncExport.CHECKLIST -> ExportManager.buildDeletionChecklist(report, marked, done)
                CncExport.DIGEST -> ExportManager.buildCompactDigest(report)
                CncExport.FIRST_PART -> ExportManager.splitIntoParts(report, 2).first()
                CncExport.SECOND_PART -> ExportManager.splitIntoParts(report, 2).last()
            }
            val stream = resolver.openOutputStream(uri) ?: throw IOException("Не удалось создать файл")
            stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
            "Файл сохранён"
        }
    }

    fun checklist(): String? = state.reports[0]?.let {
        ExportManager.buildDeletionChecklist(it, state.marked, state.done)
    }

    fun dismissMessage() {
        message = null
    }

    private fun runOperation(operation: suspend () -> String?) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                message = withContext(Dispatchers.IO) { operation() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.localizedMessage ?: "Операция с файлом не выполнена"
            } finally {
                state = snapshot()
                busy = false
            }
        }
    }

    private inline fun update(action: () -> Unit) {
        if (busy) return
        action()
        state = snapshot()
    }

    private fun snapshot(): CncLibraryState {
        val first = store.machine1Report
        val eligible = cncExportEligibleIds(first?.programs.orEmpty())
        val marked = store.markedForDeletion intersect eligible
        return CncLibraryState(
            reports = listOf(first, store.machine2Report),
            machineNames = (1..2).map(store::getMachineName),
            comparison = store.comparison,
            favorites = store.favorites,
            eligibleMarks = eligible,
            marked = marked,
            done = store.doneOnMachine intersect marked,
            programLimit = store.programLimit
        )
    }
}

internal fun cncFavoriteKey(machine: Int, program: CncProgram): String =
    "$machine:${program.programId}:${program.normalizedCodeHash}"

internal fun cncExportEligibleIds(programs: List<CncProgram>): Set<String> {
    val counts = programs.groupingBy { it.programNumber }.eachCount()
    return programs.filter { !it.isProtected && counts[it.programNumber] == 1 }
        .mapTo(mutableSetOf()) { it.programId }
}
