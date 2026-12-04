package com.cnc.calculator.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.R
import com.cnc.calculator.revisor.engine.CncSetupGroup
import com.cnc.calculator.revisor.engine.findCncSetupGroups
import com.cnc.calculator.revisor.engine.librarySearchRank
import com.cnc.calculator.revisor.model.AuditFinding
import com.cnc.calculator.revisor.model.CncProgram
import com.cnc.calculator.revisor.model.MachineComparison
import com.cnc.calculator.ui.components.SearchLoupeIcon
import com.cnc.calculator.ui.screens.workshop.WorkshopPalette
import com.cnc.calculator.ui.screens.workshop.WsCard
import com.cnc.calculator.ui.screens.workshop.clearFocusOnKeyboardDismiss
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class ProgramFilter(val label: String, @DrawableRes val icon: Int) {
    ALL("Все", R.drawable.rev_ic_tab_programs),
    SETUPS("Установки", R.drawable.ic_program_drawing),
    FAVORITES("Избранное", R.drawable.ic_program_star)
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
    val listState = key(machine, filter) { rememberLazyListState() }
    val programs = remember(report, filter, query, state.favorites, machine, descending) {
        val byNumber = if (descending) compareByDescending<CncProgram> { it.programNumber }
            else compareBy<CncProgram> { it.programNumber }
        report?.programs.orEmpty().asSequence()
            .filter { filter != ProgramFilter.FAVORITES || cncFavoriteKey(machine, it) in state.favorites }
            .mapNotNull { program -> program.librarySearchRank(query)?.let { it to program } }
            .sortedWith(compareBy<Pair<Int, CncProgram>> { it.first }.thenComparator { a, b -> byNumber.compare(a.second, b.second) })
            .map { it.second }.toList()
    }
    val setupSource = report?.takeIf { filter == ProgramFilter.SETUPS }
    val setups = key(setupSource) {
        produceState<List<CncSetupGroup>?>(null) {
            if (setupSource != null) {
                value = withContext(Dispatchers.Default) { findCncSetupGroups(setupSource.programs) }
            }
        }
    }.value

    Column(Modifier.fillMaxSize()) {
        val machineNames = state.machineNames
        Row(
            Modifier.fillMaxWidth().padding(horizontal = CncLibraryGutter, vertical = 4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            machineNames.forEachIndexed { index, name ->
                val selected = machine == index + 1
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier.weight(1f).clip(shape).background(if (selected) palette.accentSoft else palette.card)
                        .border(if (selected) 1.5.dp else 1.dp, if (selected) palette.accent else palette.border, shape)
                        .selectable(selected = selected, role = Role.Tab) { onMachine(index + 1) }
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        LibraryIcon(if (selected) R.drawable.ic_program_selected else R.drawable.rev_ic_folder,
                            null, if (selected) palette.accent else palette.textSecondary, Modifier.size(16.dp))
                        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.textPrimary,
                            fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                    val count = state.reports[index]?.programs?.size
                    Text(if (count == null) "Копия не загружена" else "Программ: $count",
                        fontSize = 11.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (report != null) {
            TabRow(
                selectedTabIndex = filter.ordinal,
                modifier = Modifier.padding(horizontal = CncLibraryGutter),
                containerColor = palette.bg,
                contentColor = palette.accent,
                divider = { HorizontalDivider(color = palette.border) }
            ) {
                ProgramFilter.entries.forEach { option ->
                    Tab(
                        selected = filter == option,
                        onClick = { filter = option },
                        modifier = Modifier.height(44.dp),
                        selectedContentColor = palette.accent,
                        unselectedContentColor = palette.textSecondary
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            LibraryIcon(option.icon, null, LocalContentColor.current, Modifier.size(14.dp))
                            Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                        }
                    }
                }
            }
            LibrarySearch(query, {
                query = it
                listState.requestScrollToItem(0)
            }, "Номер O, чертёж или название", palette,
                Modifier.padding(horizontal = CncLibraryGutter, vertical = 6.dp))
        }

        key(machine, filter) {
            LibraryList(bottom, palette, listState) {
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
                if (report != null && filter == ProgramFilter.SETUPS) {
                    val groups = setups
                    val visible = groups?.filter { group ->
                        query.isBlank() || group.stages.any { it.program.librarySearchRank(query) != null }
                    }
                    if (visible == null) {
                        item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    } else {
                        item {
                            LibraryNote("Групп: ${visible.size}. Предполагаемые установки требуют сверки.", palette)
                        }
                        if (visible.isEmpty()) {
                            item { LibraryEmpty("Связанные установки по этим данным не найдены.", palette) }
                        }
                        items(visible) { group ->
                            WsCard(palette) {
                                LibraryTitle(group.title, palette)
                                LibraryNote(if (group.confirmedByLabels) group.reason else "Возможная связь · ${group.reason}", palette)
                                group.stages.forEach { stage ->
                                    TextButton(onClick = { onOpen(LibraryProgram(machine, stage.program)) }) {
                                        Column(Modifier.fillMaxWidth()) {
                                            Text("${stage.program.programId} · ${stage.program.displayTitle}")
                                            LibraryNote(listOfNotNull(
                                                stage.operation?.let { "Операция $it" },
                                                stage.offsets.takeIf { it.isNotEmpty() }?.joinToString()
                                            ).joinToString(" · ").ifBlank { "Порядок не указан" }, palette)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (report != null) {
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LibraryNote("Показано ${programs.size} из ${report.programs.size}", palette)
                            TextButton(onClick = {
                                descending = !descending
                                listState.requestScrollToItem(0)
                            }) {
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

private enum class AuditFilter(val label: String, vararg val categories: AuditFinding.Category) {
    ALL("Все"),
    EMPTY("Пустые / M30", AuditFinding.Category.EMPTY_OR_STUB),
    DUPLICATES("Дубли", AuditFinding.Category.EXACT_CODE_DUP, AuditFinding.Category.SAME_PART_DUP),
    HIDDEN("Скрытые", AuditFinding.Category.TYPO_OR_GEOMETRY_DUP),
    FALSE_MATCH("Ложные дубли", AuditFinding.Category.FALSE_DUP_WARNING),
    SERVICE("Сервис", AuditFinding.Category.SERVICE_OR_TEMP),
    PROTECTED("Защита", AuditFinding.Category.PROTECTED_INFO);

    fun accepts(finding: AuditFinding): Boolean = categories.isEmpty() || finding.category in categories
}

@Composable
internal fun CncAuditPage(
    state: CncLibraryState,
    machine: Int,
    palette: WorkshopPalette,
    bottom: Dp,
    busy: Boolean,
    onImport: () -> Unit,
    onDemo: () -> Unit,
    onOpen: (LibraryProgram) -> Unit,
    onCompare: (ProgramPair) -> Unit
) {
    val report = state.reports[machine - 1]
    var filter by rememberSaveable { mutableStateOf(AuditFilter.ALL) }
    val findings = remember(report, filter) { report?.findings.orEmpty().filter(filter::accepts) }
    val listState = rememberLazyListState()
    LibraryList(bottom, palette, listState) {
        item {
            WsCard(palette) {
                LibraryTitle("Аудит · ${state.machineNames[machine - 1]}", palette)
                if (report != null) {
                    LibraryNote("${report.fileName} · находок: ${report.findings.size}", palette)
                    Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuditMetric("Пустые / M30", report.countEmptyOrStub, palette, Modifier.weight(1f))
                        AuditMetric("Дубли", report.countExactDups + report.countPartDups, palette, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuditMetric("Защита", report.countProtected, palette, Modifier.weight(1f))
                        AuditMetric("Хвост за M30", report.countWithDeadTail, palette, Modifier.weight(1f))
                    }
                } else {
                    LibraryNote("Выберите резервную копию для проверки.", palette)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(enabled = !busy, onClick = onImport) { Text("Открыть файл") }
                        TextButton(enabled = !busy, onClick = onDemo) { Text("Демо") }
                    }
                }
            }
        }
        if (report != null) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AuditFilter.entries.forEach { option ->
                        val count = report.findings.count(option::accepts)
                        FilterChip(
                            selected = filter == option,
                            onClick = {
                                filter = option
                                listState.requestScrollToItem(0)
                            },
                            label = { Text("${option.label} · $count", maxLines = 1) }
                        )
                    }
                }
            }
            if (findings.isEmpty()) {
                item { LibraryEmpty("В этой категории замечаний нет.", palette) }
            }
        }

        items(findings) { finding ->
            val tone = when (finding.category) {
                AuditFinding.Category.EXACT_CODE_DUP, AuditFinding.Category.EMPTY_OR_STUB ->
                    MaterialTheme.colorScheme.error
                AuditFinding.Category.SAME_PART_DUP, AuditFinding.Category.TYPO_OR_GEOMETRY_DUP -> palette.orange
                AuditFinding.Category.FALSE_DUP_WARNING, AuditFinding.Category.PROTECTED_INFO -> palette.blue
                else -> palette.textSecondary
            }
            WsCard(
                palette,
                Modifier.border(1.dp, tone.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Text(finding.badgeText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tone)
                LibraryTitle(finding.title, palette)
                LibraryNote(finding.reason, palette)
                val similarity = if (finding.similarityPercent >= 0) " · схожесть: ${finding.similarityPercent}%" else ""
                LibraryNote("Программ: ${finding.programs.size}$similarity", palette)
                var expanded by rememberSaveable(finding.title, finding.programs.firstOrNull()?.programId) { mutableStateOf(false) }
                val listed = if (expanded) finding.programs else finding.programs.take(3)
                listed.forEach { program ->
                    TextButton(onClick = { onOpen(LibraryProgram(machine, program)) }) {
                        Column(Modifier.fillMaxWidth()) {
                            Text("${program.programId} · ${program.displayTitle}", maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            val recommendation = when {
                                program.isProtected -> "Защищена"
                                program.programId in finding.recommendedDeleteIds -> "К проверке перед экспортом"
                                else -> ""
                            }
                            LibraryNote(listOf(program.compactMeta, recommendation).filter(String::isNotEmpty).joinToString(" · "), palette)
                        }
                    }
                }
                if (finding.programs.size > 3) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) "Свернуть" else "Ещё ${finding.programs.size - 3}")
                    }
                }
                if (finding.programs.size > 1 && finding.category in listOf(
                        AuditFinding.Category.EXACT_CODE_DUP, AuditFinding.Category.SAME_PART_DUP,
                        AuditFinding.Category.TYPO_OR_GEOMETRY_DUP, AuditFinding.Category.FALSE_DUP_WARNING
                    )) {
                    TextButton(onClick = {
                        onCompare(ProgramPair(LibraryProgram(machine, finding.programs[0]), LibraryProgram(machine, finding.programs[1])))
                    }) { Text("Сравнить первые две программы") }
                }
            }
        }
    }
}

@Composable
private fun AuditMetric(label: String, count: Int, palette: WorkshopPalette, modifier: Modifier) {
    Row(
        modifier.background(palette.cardAlt, RoundedCornerShape(9.dp)).padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(count.toString(), color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

private enum class ComparisonFilter(val label: String, vararg val statuses: MachineComparison.Status) {
    DIFFERENCES("Различия", MachineComparison.Status.CONFLICT_SAME_O_DIFF_CODE,
        MachineComparison.Status.SAME_PART_DIFF_O, MachineComparison.Status.IDENTICAL_DIFF_O,
        MachineComparison.Status.AMBIGUOUS_O, MachineComparison.Status.ONLY_IN_MACHINE_1, MachineComparison.Status.ONLY_IN_MACHINE_2),
    CONFLICTS("Разный код", MachineComparison.Status.CONFLICT_SAME_O_DIFF_CODE,
        MachineComparison.Status.SAME_PART_DIFF_O, MachineComparison.Status.AMBIGUOUS_O),
    RENUMBERED("Другой номер", MachineComparison.Status.IDENTICAL_DIFF_O),
    SINGLE("Только в одной", MachineComparison.Status.ONLY_IN_MACHINE_1, MachineComparison.Status.ONLY_IN_MACHINE_2),
    IDENTICAL("Совпадения", MachineComparison.Status.IDENTICAL_SAME_O);

    fun accepts(entry: MachineComparison.Entry): Boolean = entry.status in statuses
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
    val allEntries = comparison?.entries.orEmpty()
    val listState = rememberLazyListState()
    var filter by rememberSaveable { mutableStateOf(ComparisonFilter.DIFFERENCES) }
    var query by rememberSaveable { mutableStateOf("") }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val entries = remember(comparison, filter, query) {
        allEntries.filter { entry ->
            filter.accepts(entry) && (query.isBlank() ||
                listOfNotNull(entry.left, entry.right).any { it.librarySearchRank(query) != null })
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (comparison != null) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CncLibraryGutter),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ComparisonFilter.entries.forEach { option ->
                    val count = allEntries.count(option::accepts)
                    FilterChip(
                        selected = filter == option,
                        onClick = {
                            filter = option
                            listState.requestScrollToItem(0)
                        },
                        label = { Text("${option.label} · $count", maxLines = 1) }
                    )
                }
            }
            LibrarySearch(query, {
                query = it
                listState.requestScrollToItem(0)
            }, "Номер или чертёж в обеих копиях", palette,
                Modifier.padding(horizontal = CncLibraryGutter, vertical = 5.dp))
        }
        LibraryList(bottom, palette, listState) {
            item {
                WsCard(palette) {
                    LibraryTitle("Резервные копии", palette)
                    state.machineNames.forEachIndexed { index, name ->
                        val report = state.reports[index]
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold, color = palette.textPrimary,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                LibraryNote(if (report == null) "Копия не загружена"
                                    else "${report.fileName} · ${report.programs.size} прогр.", palette)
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
                        LibraryNote("Сначала сопоставляются номера O, затем одинаковый рабочий код и чертёж с той же операцией.", palette)
                    }
                }
            }
            if (comparison != null && entries.isEmpty()) {
                item { LibraryEmpty("В этой категории ничего не найдено.", palette) }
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
                    listOfNotNull(left, right).forEach { selection ->
                        val program = selection.program
                        LibraryNote("${state.machineNames[selection.machine - 1]} · ${program.programId} · ${program.displayTitle}", palette)
                    }
                    when {
                        entry.status == MachineComparison.Status.AMBIGUOUS_O ->
                            LibraryNote("Номер повторяется. Однозначную пару определить не удалось.", palette)
                        left != null && right != null ->
                            LibraryNote("Открыть построчное сравнение", palette)
                    }
                }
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
    MachineComparison.Status.IDENTICAL_SAME_O -> "Совпадает рабочий код"
    MachineComparison.Status.IDENTICAL_DIFF_O -> "Одинаковый код, разные номера"
    MachineComparison.Status.SAME_PART_DIFF_O -> "Один чертёж и операция, разные номера"
    MachineComparison.Status.AMBIGUOUS_O -> "Повторяющийся номер"
    MachineComparison.Status.ONLY_IN_MACHINE_1 -> "Только в копии «${machineNames[0]}»"
    MachineComparison.Status.ONLY_IN_MACHINE_2 -> "Только в копии «${machineNames[1]}»"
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
    LibraryList(bottom, palette) {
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
internal fun LibraryList(
    bottom: Dp,
    palette: WorkshopPalette,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    CncFastScrollColumn(
        palette = palette,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = CncLibraryGutter, end = CncLibraryGutter, top = 6.dp, bottom = bottom),
        state = state,
        spacedBy = Arrangement.spacedBy(8.dp),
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
        shape = RoundedCornerShape(13.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = palette.card, unfocusedContainerColor = palette.card,
            focusedBorderColor = palette.accent, unfocusedBorderColor = palette.border
        ),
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
