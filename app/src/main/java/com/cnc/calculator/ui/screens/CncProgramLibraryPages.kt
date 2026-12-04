package com.cnc.calculator.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.R
import com.cnc.calculator.revisor.model.CncProgram
import com.cnc.calculator.revisor.model.MachineComparison
import com.cnc.calculator.ui.components.SearchLoupeIcon
import com.cnc.calculator.ui.screens.workshop.WorkshopPalette
import com.cnc.calculator.ui.screens.workshop.WsCard
import com.cnc.calculator.ui.screens.workshop.clearFocusOnKeyboardDismiss

internal enum class ProgramFilter(val label: String, val hint: String, @DrawableRes val icon: Int) {
    ALL("Все", "Номер O, название, чертёж, инструмент", R.drawable.rev_ic_tab_programs),
    FAVORITES("Избранное", "Поиск в избранном", R.drawable.ic_program_star),
    DRAWING("Чертёж", "Номер чертежа", R.drawable.ic_program_drawing),
    TOOL("Инструмент", "Номер инструмента, например T1212", R.drawable.ic_program_tool),
    OPERATION("Операция", "Номер операции, например 2", R.drawable.rev_ic_tab_audit)
}

internal fun CncProgram.matchesLibraryFilter(filter: ProgramFilter, query: String, favorite: Boolean): Boolean {
    val term = query.trim()
    return when (filter) {
        ProgramFilter.ALL, ProgramFilter.FAVORITES -> {
            val include = filter != ProgramFilter.FAVORITES || favorite
            include && (term.isEmpty() || programId.contains(term, ignoreCase = true) ||
                programNumber.toString().startsWith(term) || displayTitle.contains(term, ignoreCase = true) ||
                matchesDrawing(term) || tools.any { it.contains(term, ignoreCase = true) } ||
                cycles.any { it.contains(term, ignoreCase = true) })
        }
        ProgramFilter.DRAWING -> drawingDigits.isNotEmpty() && (term.isEmpty() || matchesDrawing(term))
        ProgramFilter.TOOL -> tools.any { it.contains(term, ignoreCase = true) }
        ProgramFilter.OPERATION -> operationTag.isNotEmpty() && (term.isEmpty() || operationTag == term)
    }
}

private fun CncProgram.matchesDrawing(query: String): Boolean {
    val digits = query.filter(Char::isDigit)
    val drawingQuery = query.all { it.isDigit() || it == '.' || it == '-' || it.isWhitespace() }
    return drawingQuery && digits.isNotEmpty() && drawingDigits.contains(digits)
}

@Composable
internal fun CncProgramsPage(
    state: CncLibraryState,
    machine: Int,
    palette: WorkshopPalette,
    busy: Boolean,
    bottom: Dp,
    onMachine: (Int) -> Unit,
    onImport: () -> Unit,
    onDemo: () -> Unit,
    onOpen: (LibraryProgram) -> Unit,
    onFavorite: (LibraryProgram) -> Unit
) {
    var filter by rememberSaveable { mutableStateOf(ProgramFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var descending by rememberSaveable { mutableStateOf(false) }
    val report = state.reports[machine - 1]
    val programs = remember(report, filter, query, state.favorites, machine, descending) {
        report?.programs.orEmpty()
            .filter { it.matchesLibraryFilter(filter, query, cncFavoriteKey(machine, it) in state.favorites) }
            .sortedBy { it.programNumber }
            .let { if (descending) it.asReversed() else it }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.machineNames.forEachIndexed { index, name ->
                FilterChip(
                    selected = machine == index + 1,
                    onClick = {
                        if (machine != index + 1) query = ""
                        onMachine(index + 1)
                    },
                    label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { LibraryIcon(R.drawable.rev_ic_folder, null, palette.accent, Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (report != null) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProgramFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = {
                            if (filter != option) query = ""
                            filter = option
                        },
                        label = { Text(option.label, maxLines = 1, fontSize = 12.sp) },
                        leadingIcon = { LibraryIcon(option.icon, null, palette.textSecondary, Modifier.size(15.dp)) }
                    )
                }
            }
            LibrarySearch(query, { query = it }, filter.hint, palette, Modifier.padding(horizontal = 12.dp))
        }

        key(machine, filter) {
            LibraryList(bottom) {
                item {
                    WsCard(palette) {
                        LibraryTitle(report?.fileName ?: "Импорт со стойки", palette)
                        if (report == null) {
                            LibraryNote("Выберите резервную копию .nc для станка «${state.machineNames[machine - 1]}».", palette)
                        } else {
                            val capacity = if (machine == 1) " · лимит ${state.programLimit}" else ""
                            LibraryNote("Программ в файле: ${report.programs.size}$capacity", palette)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(enabled = !busy, onClick = onImport) {
                                Text(if (report == null) "Открыть файл" else "Заменить копию")
                            }
                            if (report == null) {
                                TextButton(enabled = !busy, onClick = onDemo) { Text("Демо") }
                            }
                        }
                    }
                }
                if (report != null) {
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LibraryNote("Показано ${programs.size} из ${report.programs.size}", palette)
                            TextButton(onClick = { descending = !descending }) {
                                Text(if (descending) "Номер O ↓" else "Номер O ↑")
                            }
                        }
                    }
                    if (programs.isEmpty()) {
                        item {
                            val text = if (filter == ProgramFilter.FAVORITES && query.isBlank()) {
                                "Нажмите звезду рядом с программой, чтобы добавить её в избранное."
                            } else {
                                "По выбранному фильтру ничего не найдено."
                            }
                            LibraryEmpty(text, palette)
                        }
                    }
                    items(programs) { program ->
                        val selection = LibraryProgram(machine, program)
                        CncProgramRow(
                            program, palette, cncFavoriteKey(machine, program) in state.favorites,
                            onClick = { onOpen(selection) },
                            onFavorite = { onFavorite(selection) },
                            favoriteEnabled = !busy
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CncAuditPage(
    state: CncLibraryState,
    machine: Int,
    palette: WorkshopPalette,
    bottom: Dp,
    onOpen: (LibraryProgram) -> Unit,
    onCompare: (ProgramPair) -> Unit
) {
    val report = state.reports[machine - 1]
    LibraryList(bottom) {
        item {
            WsCard(palette) {
                LibraryTitle("Аудит · ${state.machineNames[machine - 1]}", palette)
                LibraryNote(
                    if (report == null) "Загрузите резервную копию на вкладке «Программы»."
                    else "${report.fileName} · замечаний: ${report.findings.size}",
                    palette
                )
            }
        }
        if (report != null && report.findings.isEmpty()) {
            item { LibraryEmpty("При проверке замечаний не найдено.", palette) }
        }
        items(report?.findings.orEmpty()) { finding ->
            WsCard(palette) {
                LibraryTitle(finding.title, palette)
                LibraryNote(finding.reason, palette)
                finding.programs.forEach { program ->
                    TextButton(onClick = { onOpen(LibraryProgram(machine, program)) }) {
                        Text("${program.programId} · ${program.displayTitle}", maxLines = 2)
                    }
                }
                if (finding.programs.size > 1) {
                    TextButton(onClick = {
                        onCompare(ProgramPair(LibraryProgram(machine, finding.programs[0]), LibraryProgram(machine, finding.programs[1])))
                    }) { Text("Сравнить первые две программы") }
                }
            }
        }
    }
}

@Composable
internal fun CncComparePage(
    state: CncLibraryState,
    palette: WorkshopPalette,
    busy: Boolean,
    bottom: Dp,
    onImport: (Int) -> Unit,
    onRemoveSecond: () -> Unit,
    onOpen: (LibraryProgram) -> Unit,
    onCompare: (ProgramPair) -> Unit
) {
    val comparison = state.comparison
    var hideIdentical by rememberSaveable { mutableStateOf(true) }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val entries = remember(comparison, hideIdentical) {
        comparison?.entries.orEmpty().filter {
            !hideIdentical || it.status != MachineComparison.Status.IDENTICAL_SAME_O
        }
    }
    LibraryList(bottom) {
        item {
            WsCard(palette) {
                LibraryTitle("Сравнение резервных копий", palette)
                state.machineNames.forEachIndexed { index, name ->
                    val report = state.reports[index]
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.SemiBold, color = palette.textPrimary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            LibraryNote(report?.fileName ?: "Копия не загружена", palette)
                        }
                        TextButton(enabled = !busy, onClick = { onImport(index + 1) }) {
                            Text(if (report == null) "Открыть" else "Заменить")
                        }
                        if (index == 1 && report != null) {
                            IconButton(enabled = !busy, onClick = { confirmRemove = true }) {
                                LibraryIcon(R.drawable.rev_ic_delete, "Убрать вторую копию", palette.textSecondary)
                            }
                        }
                    }
                }
                if (comparison != null) {
                    LibraryNote(
                        "Совпадений: ${comparison.countIdentical} · расхождений под одним номером: ${comparison.countConflicts}",
                        palette
                    )
                    FilterChip(
                        selected = hideIdentical,
                        onClick = { hideIdentical = !hideIdentical },
                        label = { Text("Скрыть совпадения") }
                    )
                }
            }
        }
        if (comparison != null && entries.isEmpty()) {
            item { LibraryEmpty("Между загруженными копиями различий не найдено.", palette) }
        }
        items(entries) { entry ->
            val left = entry.left?.let { LibraryProgram(1, it) }
            val right = entry.right?.let { LibraryProgram(2, it) }
            WsCard(
                palette,
                Modifier.clickable {
                    if (left != null && right != null) onCompare(ProgramPair(left, right))
                    else (left ?: right)?.let(onOpen)
                }
            ) {
                LibraryTitle(entry.status.label(state.machineNames), palette)
                val names = listOfNotNull(left?.program, right?.program)
                    .joinToString(" ↔ ") { "${it.programId} · ${it.displayTitle}" }
                LibraryNote(names, palette)
            }
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Убрать вторую копию?") },
            text = { Text("Сохранённая копия будет убрана из библиотеки. Исходный файл останется на месте.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveSecond()
                    confirmRemove = false
                }) { Text("Убрать") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Отмена") } }
        )
    }
}

private fun MachineComparison.Status.label(machineNames: List<String>): String = when (this) {
    MachineComparison.Status.CONFLICT_SAME_O_DIFF_CODE -> "Один номер, разный код"
    MachineComparison.Status.IDENTICAL_SAME_O -> "Одинаковый код"
    MachineComparison.Status.SAME_PART_DIFF_O -> "Одна деталь, разные номера"
    MachineComparison.Status.ONLY_IN_MACHINE_1 -> "Только на станке «${machineNames[0]}»"
    MachineComparison.Status.ONLY_IN_MACHINE_2 -> "Только на станке «${machineNames[1]}»"
}

@Composable
internal fun CncExportPage(
    state: CncLibraryState,
    palette: WorkshopPalette,
    busy: Boolean,
    bottom: Dp,
    onOpen: (LibraryProgram) -> Unit,
    onDone: (CncProgram, Boolean) -> Unit,
    onMark: (CncProgram) -> Unit,
    onRecommended: () -> Unit,
    onClearMarks: () -> Unit,
    onCopyChecklist: () -> Unit,
    onExport: (CncExport) -> Unit
) {
    val report = state.reports[0]
    val marked = remember(report, state.marked) { report?.programs.orEmpty().filter { it.programId in state.marked } }
    var showExports by rememberSaveable { mutableStateOf(false) }
    LibraryList(bottom) {
        item {
            WsCard(palette) {
                LibraryTitle("Экспорт · ${state.machineNames[0]}", palette)
                if (report == null) {
                    LibraryNote("Сначала загрузите резервную копию первого станка.", palette)
                } else {
                    LibraryNote("${report.fileName} · отмечено: ${marked.size} из ${report.programs.size}", palette)
                    LibraryNote("Исходный файл сохраняется. Экспорт создаёт отдельную копию.", palette)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = !busy, onClick = { showExports = true }) { Text("Сохранить файл") }
                        TextButton(enabled = !busy && marked.isNotEmpty(), onClick = onCopyChecklist) {
                            Text("Копировать список")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = !busy, onClick = onRecommended) { Text("Отметить по аудиту") }
                        TextButton(enabled = !busy && marked.isNotEmpty(), onClick = onClearMarks) { Text("Снять все") }
                    }
                }
            }
        }
        items(marked) { program ->
            WsCard(palette) {
                TextButton(onClick = { onOpen(LibraryProgram(1, program)) }) {
                    Text("${program.programId} · ${program.displayTitle}")
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = program.programId in state.done,
                        enabled = !busy,
                        onCheckedChange = { onDone(program, it) }
                    )
                    Text("Выполнено", color = palette.textSecondary, modifier = Modifier.weight(1f))
                    TextButton(enabled = !busy, onClick = { onMark(program) }) { Text("Снять отметку") }
                }
            }
        }
    }
    if (showExports) {
        AlertDialog(
            onDismissRequest = { showExports = false },
            title = { Text("Формат экспорта") },
            text = {
                Column {
                    CncExport.entries.filter {
                        report != null && (report.programs.size >= 2 ||
                            it !in listOf(CncExport.FIRST_PART, CncExport.SECOND_PART))
                    }.forEach { export ->
                        TextButton(onClick = {
                            showExports = false
                            onExport(export)
                        }) { Text(export.label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showExports = false }) { Text("Отмена") } }
        )
    }
}

@Composable
internal fun CncProgramRow(
    program: CncProgram,
    palette: WorkshopPalette,
    favorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    favoriteEnabled: Boolean = true
) {
    WsCard(palette, Modifier.clickable(onClick = onClick), PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(program.programId, fontFamily = FontFamily.Monospace, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, color = palette.accent)
                Text(program.displayTitle, color = palette.textPrimary, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                val facts = buildList {
                    if (program.operationTag.isNotEmpty()) add("Операция ${program.operationTag}")
                    if (program.tools.isNotEmpty()) add(program.toolsSummary)
                    add("Строк: ${program.totalLines}")
                }
                LibraryNote(facts.joinToString(" · "), palette)
            }
            IconButton(onClick = onFavorite, enabled = favoriteEnabled) {
                LibraryIcon(
                    if (favorite) R.drawable.ic_program_star_filled else R.drawable.ic_program_star,
                    if (favorite) "Убрать из избранного" else "В избранное",
                    if (favorite) palette.accent else palette.textSecondary
                )
            }
        }
    }
}

@Composable
internal fun LibraryList(bottom: Dp, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
internal fun LibraryTitle(text: String, palette: WorkshopPalette) {
    Text(text, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun LibraryNote(text: String, palette: WorkshopPalette) {
    Text(text, color = palette.textSecondary, fontSize = 13.sp, lineHeight = 18.sp,
        maxLines = 4, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun LibraryEmpty(text: String, palette: WorkshopPalette) {
    WsCard(palette) { LibraryNote(text, palette) }
}

@Composable
internal fun LibrarySearch(
    query: String, onQuery: (String) -> Unit, hint: String, palette: WorkshopPalette, modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = modifier.fillMaxWidth().clearFocusOnKeyboardDismiss(),
        singleLine = true,
        placeholder = { Text(hint, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { SearchLoupeIcon(palette.textSecondary, Modifier.size(18.dp)) },
        trailingIcon = if (query.isEmpty()) null else {
            {
                IconButton(onClick = { onQuery("") }) {
                    LibraryIcon(R.drawable.ic_program_close, "Очистить поиск", palette.textSecondary)
                }
            }
        }
    )
}
