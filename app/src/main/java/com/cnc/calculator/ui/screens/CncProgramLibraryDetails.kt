package com.cnc.calculator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.R
import com.cnc.calculator.revisor.engine.ExportManager
import com.cnc.calculator.revisor.engine.LineDiffEngine
import com.cnc.calculator.revisor.model.CncProgram
import com.cnc.calculator.revisor.model.DiffLine
import com.cnc.calculator.ui.screens.workshop.WorkshopPalette
import com.cnc.calculator.ui.screens.workshop.WsCard
import com.cnc.calculator.ui.screens.workshop.highlightGCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun CncProgramDetail(
    selection: LibraryProgram,
    state: CncLibraryState,
    palette: WorkshopPalette,
    busy: Boolean,
    onFavorite: () -> Unit,
    onMark: () -> Unit,
    onCopy: (String) -> Unit,
    onCompare: (LibraryProgram) -> Unit
) {
    val program = selection.program
    val isFavorite = cncFavoriteKey(selection.machine, program) in state.favorites
    val isMarked = program.programId in state.marked
    val lines = remember(program) { program.rawText.lines() }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var showCopy by rememberSaveable { mutableStateOf(false) }
    var showCompare by rememberSaveable { mutableStateOf(false) }
    val others = remember(selection, state.reports) {
        state.reports.flatMapIndexed { index, report ->
            report?.programs.orEmpty().filter { it !== program }.map { LibraryProgram(index + 1, it) }
        }.sortedWith(compareBy<LibraryProgram> { it.program.programNumber != program.programNumber }
            .thenBy { it.machine }.thenBy { it.program.programNumber })
    }

    Column(Modifier.fillMaxSize()) {
        WsCard(palette, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    LibraryTitle(program.displayTitle, palette)
                    val work = if (program.tools.isEmpty()) "" else "${program.toolsSummary} · "
                    LibraryNote("${work}строк: ${program.totalLines}", palette)
                }
                IconButton(enabled = !busy, onClick = onFavorite) {
                    LibraryIcon(
                        if (isFavorite) R.drawable.ic_program_star_filled else R.drawable.ic_program_star,
                        if (isFavorite) "Убрать из избранного" else "В избранное",
                        if (isFavorite) palette.accent else palette.textSecondary
                    )
                }
                IconButton(onClick = { showCopy = true }) {
                    LibraryIcon(R.drawable.rev_ic_copy, "Копировать код", palette.textSecondary)
                }
                IconButton(enabled = others.isNotEmpty(), onClick = { showCompare = true }) {
                    LibraryIcon(R.drawable.rev_ic_tab_compare, "Сравнить с программой", palette.textSecondary)
                }
            }
        }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !showInfo,
                onClick = { showInfo = false },
                label = { Text("Код") },
                leadingIcon = { LibraryIcon(R.drawable.rev_ic_tab_programs, null, palette.accent, Modifier.size(16.dp)) }
            )
            FilterChip(
                selected = showInfo,
                onClick = { showInfo = true },
                label = { Text("Сведения") },
                leadingIcon = { LibraryIcon(R.drawable.ic_program_drawing, null, palette.textSecondary, Modifier.size(16.dp)) }
            )
        }

        if (showInfo) {
            LibraryList(12.dp) {
                item {
                    WsCard(palette) {
                        val fields = buildList {
                            if (program.drawingDigits.isNotEmpty()) add("Чертёж" to program.drawingDigits)
                            if (program.operationTag.isNotEmpty()) add("Операция" to program.operationTag)
                            if (program.tools.isNotEmpty()) add("Инструменты" to program.toolsSummary)
                            if (program.cycles.isNotEmpty()) add("Циклы" to program.cyclesSummary)
                            if (program.threadPitches.isNotEmpty()) add("Шаг резьбы" to program.threadPitches.joinToString())
                            add("Габариты по коду" to program.dimensionsSummary)
                            add("Строки" to "${program.activeCodeLines} рабочих из ${program.totalLines}")
                            if (program.callsPrograms.isNotEmpty()) add("Вызывает" to program.callsPrograms.joinToString { "O$it" })
                            if (program.calledByPrograms.isNotEmpty()) add("Вызывается из" to program.calledByPrograms.joinToString { "O$it" })
                        }
                        fields.forEach { (label, value) ->
                            Text(label, color = palette.textSecondary, fontSize = 12.sp)
                            Text(value, color = palette.textPrimary, fontSize = 15.sp)
                            Spacer(Modifier.height(8.dp))
                        }
                        if (program.isProtected) {
                            LibraryNote(program.protectedReason.orEmpty().ifBlank { "Защищённая программа" }, palette)
                        } else if (selection.machine == 1 && program.programId in state.eligibleMarks) {
                            TextButton(enabled = !busy, onClick = onMark) {
                                Text(if (isMarked) "Снять отметку для экспорта" else "Исключить из экспортной копии")
                            }
                        } else if (selection.machine == 1) {
                            LibraryNote("Этот номер встречается несколько раз в резервной копии.", palette)
                        }
                    }
                }
            }
        } else {
            SelectionContainer(Modifier.weight(1f)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    itemsIndexed(lines) { index, line ->
                        LibraryCodeLine((index + 1).toString(), line, palette, palette.card)
                    }
                }
            }
        }
    }

    if (showCopy) {
        AlertDialog(
            onDismissRequest = { showCopy = false },
            title = { Text("Копировать программу") },
            text = {
                Column {
                    TextButton(onClick = {
                        onCopy(program.rawText)
                        showCopy = false
                    }) { Text("Весь код") }
                    if (program.tailCodeLines > 0) {
                        TextButton(onClick = {
                            onCopy(ExportManager.stripDeadTail(program))
                            showCopy = false
                        }) { Text("Код до конца программы") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showCopy = false }) { Text("Отмена") } }
        )
    }

    if (showCompare) {
        CompareProgramPicker(others, state.machineNames, palette, onDismiss = { showCompare = false }) {
            showCompare = false
            onCompare(it)
        }
    }
}

@Composable
private fun CompareProgramPicker(
    choices: List<LibraryProgram>,
    names: List<String>,
    palette: WorkshopPalette,
    onDismiss: () -> Unit,
    onSelect: (LibraryProgram) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(choices, query) {
        choices.filter { it.program.matchesLibraryFilter(ProgramFilter.ALL, query, false) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Выбрать программу") },
        text = {
            Column {
                LibrarySearch(query, { query = it }, "Номер или чертёж", palette)
                if (shown.isEmpty()) Text("Ничего не найдено", Modifier.padding(vertical = 12.dp))
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(shown) { choice ->
                        TextButton(onClick = { onSelect(choice) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text("${choice.program.programId} · ${choice.program.displayTitle}")
                                LibraryNote(names[choice.machine - 1], palette)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
internal fun CncLineComparison(pair: ProgramPair, state: CncLibraryState, palette: WorkshopPalette) {
    val lines by produceState<List<DiffLine>?>(null, pair) {
        value = withContext(Dispatchers.Default) { LineDiffEngine.diff(pair.left.program.rawText, pair.right.program.rawText) }
    }
    var onlyChanges by rememberSaveable { mutableStateOf(true) }
    val diff = lines
    val shown = remember(diff, onlyChanges) {
        diff.orEmpty().filter { !onlyChanges || it.type != DiffLine.Type.SAME }
    }

    Column(Modifier.fillMaxSize()) {
        WsCard(palette, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            LibraryNote("A · ${state.machineNames[pair.left.machine - 1]} · ${pair.left.program.displayTitle}", palette)
            LibraryNote("B · ${state.machineNames[pair.right.machine - 1]} · ${pair.right.program.displayTitle}", palette)
            FilterChip(
                selected = onlyChanges,
                onClick = { onlyChanges = !onlyChanges },
                label = { Text("Только изменения") }
            )
        }

        when {
            diff == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            shown.isEmpty() -> Box(Modifier.padding(12.dp)) { LibraryEmpty("Различий по строкам нет.", palette) }
            else -> SelectionContainer(Modifier.weight(1f)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(shown) { line ->
                        val (marker, background) = when (line.type) {
                            DiffLine.Type.ADDED -> "+ ${line.lineB}" to
                                if (palette.isDark) Color(0xFF1F362E) else Color(0xFFE0F3E9)
                            DiffLine.Type.REMOVED -> "− ${line.lineA}" to
                                if (palette.isDark) Color(0xFF40292C) else Color(0xFFF9E5E7)
                            else -> line.lineA.toString() to palette.card
                        }
                        LibraryCodeLine(marker, line.text, palette, background)
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCodeLine(number: String, line: String, palette: WorkshopPalette, background: Color) {
    val code = remember(line, palette.isDark) { highlightGCode(line, palette.isDark) }
    Row(
        modifier = Modifier.fillMaxWidth().background(background).padding(horizontal = 9.dp, vertical = 2.dp)
    ) {
        Text(number, modifier = Modifier.widthIn(min = 45.dp).padding(end = 5.dp),
            color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        Text(code, modifier = Modifier.weight(1f), color = palette.textPrimary,
            fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)
    }
}
