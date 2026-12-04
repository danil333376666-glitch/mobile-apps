package com.cnc.calculator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.R
import com.cnc.calculator.revisor.engine.CncCodeBlock
import com.cnc.calculator.revisor.engine.CncMotion
import com.cnc.calculator.revisor.engine.CncProgramInsights
import com.cnc.calculator.revisor.engine.ExportManager
import com.cnc.calculator.revisor.engine.analyzeCncCode
import com.cnc.calculator.revisor.engine.librarySearchRank
import com.cnc.calculator.revisor.engine.LineDiffEngine
import com.cnc.calculator.revisor.engine.MachineCompareEngine
import com.cnc.calculator.revisor.model.CncProgram
import com.cnc.calculator.revisor.model.DiffLine
import com.cnc.calculator.ui.screens.workshop.WorkshopPalette
import com.cnc.calculator.ui.screens.workshop.WsCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal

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
    val info by produceState<CncProgramInsights?>(null, program) {
        value = withContext(Dispatchers.Default) { analyzeCncCode(program.rawText) }
    }
    val analysis = info
    val operation = program.operationTag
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
        WsCard(palette, modifier = Modifier.padding(horizontal = CncLibraryGutter, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    LibraryTitle(program.displayTitle, palette)
                    val tools = analysis?.tools ?: program.tools
                    val work = if (tools.isEmpty()) "" else "${tools.joinToString(" ")} · "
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
        Row(Modifier.padding(horizontal = CncLibraryGutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        when {
            analysis == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            showInfo -> LibraryList(12.dp, palette) {
                item {
                    ProgramFacts("Деталь и траектория", palette, buildList {
                        if (program.drawingDigits.isNotEmpty()) add("Чертёж" to program.drawingDigits)
                        if (!operation.isNullOrEmpty()) add("Операция из подписи" to operation)
                        if (analysis.workOffsets.isNotEmpty()) add("Рабочие смещения" to analysis.workOffsets.joinToString())
                        if (analysis.units.isNotEmpty()) add("Единицы по коду" to analysis.units.joinToString())
                        if (analysis.planes.isNotEmpty()) add("Плоскости" to analysis.planes.joinToString())
                        if (analysis.axes.isNotEmpty()) add("Оси в перемещениях" to analysis.axes.joinToString())
                        add("Диапазоны X/Z по коду" to program.dimensionsSummary)
                        add("Кадры с ускоренными ходами" to analysis.rapidBlocks.toString())
                        add("Кадры с рабочими ходами" to analysis.feedBlocks.toString())
                    })
                }
                item {
                    ProgramFacts("Инструмент и режимы", palette, buildList {
                        add("Инструменты T" to analysis.tools.joinToString().ifBlank { "Не указаны" })
                        if (program.cycles.isNotEmpty()) add("Циклы" to program.cyclesSummary)
                        if (program.threadPitches.isNotEmpty()) add("Шаг резьбы по коду" to program.threadPitches.joinToString())
                        if (analysis.feedValues.isNotEmpty()) add("Заданные F" to formatValues(analysis.feedValues))
                        if (analysis.feedModes.isNotEmpty()) add("Команды режима подачи" to analysis.feedModes.joinToString())
                        if (analysis.spindleValues.isNotEmpty()) add("Заданные S" to formatValues(analysis.spindleValues))
                        if (analysis.spindleModes.isNotEmpty()) add("Режимы шпинделя" to analysis.spindleModes.joinToString())
                        if (analysis.coolant.isNotEmpty()) add("Команды СОЖ" to analysis.coolant.joinToString())
                    })
                }
                item {
                    ProgramFacts("Структура программы", palette, buildList {
                        add("Всего строк" to program.totalLines.toString())
                        if (analysis.endCodes.isNotEmpty()) add("Завершение" to analysis.endCodes.joinToString())
                        if (analysis.pauses.isNotEmpty()) add("Остановы" to analysis.pauses.joinToString())
                        if (program.tailCodeLines > 0) add("Строки после завершения" to program.tailCodeLines.toString())
                        if (program.callsPrograms.isNotEmpty()) add("Вызывает" to program.callsPrograms.joinToString { "O$it" })
                        if (program.calledByPrograms.isNotEmpty()) add("Вызывается из" to program.calledByPrograms.joinToString { "O$it" })
                    })
                }
                if (program.isProtected || selection.machine == 1) {
                    item {
                        WsCard(palette) {
                            if (program.isProtected) {
                                LibraryNote(program.protectedReason.orEmpty().ifBlank { "Защищённая программа" }, palette)
                            } else if (program.programId in state.eligibleMarks) {
                                TextButton(enabled = !busy, onClick = onMark) {
                                    Text(if (isMarked) "Снять отметку для экспорта" else "Исключить из экспортной копии")
                                }
                            } else {
                                LibraryNote("Этот номер встречается несколько раз в резервной копии.", palette)
                            }
                        }
                    }
                }
            }
            else -> SelectionContainer(Modifier.weight(1f)) {
                CncFastScrollColumn(
                    palette = palette,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = CncLibraryGutter, end = CncLibraryGutter, bottom = 12.dp)
                ) {
                    itemsIndexed(analysis.blocks) { index, block ->
                        LibraryCodeLine((index + 1).toString(), block, palette, palette.card)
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
        choices.mapNotNull { choice -> choice.program.librarySearchRank(query)?.let { it to choice } }
            .sortedBy { it.first }.map { it.second }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Выбрать программу") },
        text = {
            Column {
                LibrarySearch(query, { query = it }, "Номер или чертёж", palette)
                if (shown.isEmpty()) Text("Ничего не найдено", Modifier.padding(vertical = 12.dp))
                CncFastScrollColumn(palette, Modifier.heightIn(max = 280.dp)) {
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
private fun ProgramFacts(title: String, palette: WorkshopPalette, fields: List<Pair<String, String>>) {
    WsCard(palette) {
        LibraryTitle(title, palette)
        fields.forEach { (label, value) ->
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(label, color = palette.textSecondary, fontSize = 12.sp)
                Text(value, color = palette.textPrimary, fontSize = 15.sp)
            }
        }
    }
}

private fun formatValues(values: Set<Double>): String {
    val sorted = values.sorted()
    fun display(value: Double) = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    return if (sorted.size <= 6) sorted.joinToString(transform = ::display)
    else "${display(sorted.first())}–${display(sorted.last())} · значений: ${sorted.size}"
}

private data class StyledComparison(
    val changes: List<DiffLine>,
    val left: List<CncCodeBlock>,
    val right: List<CncCodeBlock>,
    val similarity: Int
)

private fun List<DiffLine>.groupAdjacentChanges(): List<List<DiffLine>> {
    val sections = mutableListOf<MutableList<DiffLine>>()
    for (line in this) {
        val last = sections.lastOrNull()
        if (last == null || (last.first().type == DiffLine.Type.SAME) != (line.type == DiffLine.Type.SAME)) {
            sections.add(mutableListOf(line))
        } else {
            last.add(line)
        }
    }
    return sections
}

@Composable
internal fun CncLineComparison(pair: ProgramPair, state: CncLibraryState, palette: WorkshopPalette) {
    val analysis by produceState<StyledComparison?>(null, pair) {
        value = withContext(Dispatchers.Default) {
            val left = pair.left.program.rawText
            val right = pair.right.program.rawText
            StyledComparison(
                LineDiffEngine.diff(left, right),
                analyzeCncCode(left).blocks,
                analyzeCncCode(right).blocks,
                MachineCompareEngine.computeCodeSimilarity(pair.left.program, pair.right.program)
            )
        }
    }
    var onlyChanges by rememberSaveable { mutableStateOf(true) }
    val diff = analysis
    val sections = remember(diff, onlyChanges) {
        diff?.changes.orEmpty().groupAdjacentChanges().filter { !onlyChanges || it.first().type != DiffLine.Type.SAME }
    }
    val beforeColor = if (palette.isDark) Color(0xFF40292C) else Color(0xFFF9E5E7)
    val afterColor = if (palette.isDark) Color(0xFF1F362E) else Color(0xFFE0F3E9)

    Column(Modifier.fillMaxSize()) {
        WsCard(palette, modifier = Modifier.padding(horizontal = CncLibraryGutter, vertical = 4.dp)) {
            LibraryNote("Было · ${state.machineNames[pair.left.machine - 1]} · ${pair.left.program.displayTitle}", palette)
            LibraryNote("Стало · ${state.machineNames[pair.right.machine - 1]} · ${pair.right.program.displayTitle}", palette)
            if (diff != null) {
                val removed = diff.changes.count { it.type == DiffLine.Type.REMOVED }
                val added = diff.changes.count { it.type == DiffLine.Type.ADDED }
                LibraryTitle("Схожесть рабочего кода: ${diff.similarity}%", palette)
                LibraryNote("Строк удалено: $removed · добавлено: $added", palette)
            }
            FilterChip(
                selected = onlyChanges,
                onClick = { onlyChanges = !onlyChanges },
                label = { Text("Только изменения") }
            )
        }

        when {
            diff == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            sections.isEmpty() -> Box(Modifier.padding(CncLibraryGutter)) { LibraryEmpty("Различий по строкам нет.", palette) }
            else -> SelectionContainer(Modifier.weight(1f)) {
                CncFastScrollColumn(
                    palette = palette,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = CncLibraryGutter, end = CncLibraryGutter, bottom = 12.dp)
                ) {
                    var changeNumber = 0
                    sections.forEach { section ->
                        if (section.first().type == DiffLine.Type.SAME) {
                            items(section) { line ->
                                val block = diff.left.getOrNull(line.lineA - 1)
                                LibraryCodeLine("${line.lineA} / ${line.lineB}",
                                    block ?: CncCodeBlock(line.text, null, emptyList(), emptyList()), palette, palette.card)
                            }
                        } else {
                            val number = ++changeNumber
                            item {
                                Text("Изменение $number", fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary, modifier = Modifier.padding(vertical = 8.dp))
                            }
                            for (type in listOf(DiffLine.Type.REMOVED, DiffLine.Type.ADDED)) {
                                val lines = section.filter { it.type == type }
                                if (lines.isEmpty()) continue
                                val before = type == DiffLine.Type.REMOVED
                                val background = if (before) beforeColor else afterColor
                                item {
                                    Text(if (before) "− Было" else "+ Стало", fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary,
                                        modifier = Modifier.fillMaxWidth().background(background).padding(horizontal = 9.dp, vertical = 4.dp))
                                }
                                items(lines) { line ->
                                    val lineNumber = if (before) line.lineA else line.lineB
                                    val block = (if (before) diff.left else diff.right).getOrNull(lineNumber - 1)
                                    LibraryCodeLine(lineNumber.toString(),
                                        block ?: CncCodeBlock(line.text, null, emptyList(), emptyList()), palette, background)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCodeLine(number: String, block: CncCodeBlock, palette: WorkshopPalette, background: Color) {
    val code = remember(block, palette.isDark) {
        val tool = if (palette.isDark) Color(0xFF8FBBFF) else Color(0xFF164EB0)
        val green = if (palette.isDark) Color(0xFF6ADC90) else Color(0xFF08773F)
        val motion = when (block.motion) {
            CncMotion.FEED -> green
            CncMotion.RAPID -> if (palette.isDark) Color(0xFFFF8390) else Color(0xFFB7222B)
            null -> null
        }
        buildAnnotatedString {
            append(block.text)
            if (motion != null) {
                block.codeRanges.forEach { addStyle(SpanStyle(color = motion), it.first, it.last + 1) }
            }
            block.greenRanges.forEach { addStyle(SpanStyle(color = green), it.first, it.last + 1) }
            (block.toolRanges + block.commentRanges).forEach { addStyle(SpanStyle(color = tool), it.first, it.last + 1) }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().background(background).padding(horizontal = 9.dp, vertical = 2.dp)
    ) {
        Text(number, modifier = Modifier.widthIn(min = 45.dp).padding(end = 5.dp),
            color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        Text(code, modifier = Modifier.weight(1f), color = if (palette.isDark) palette.textPrimary else Color.Black,
            fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)
    }
}
