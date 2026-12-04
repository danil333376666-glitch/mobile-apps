package com.cnc.calculator.revisor.engine

import com.cnc.calculator.revisor.model.CncProgram
import java.util.Locale
import kotlin.math.abs

internal enum class CncMotion { RAPID, FEED }

internal data class CncCodeBlock(
    val text: String,
    val motion: CncMotion?,
    val toolRanges: List<IntRange>,
    val codeRanges: List<IntRange>,
    val greenRanges: List<IntRange> = emptyList(),
    val commentRanges: List<IntRange> = emptyList()
)

internal data class CncProgramInsights(
    val blocks: List<CncCodeBlock>,
    val workOffsets: Set<String>,
    val tools: Set<String>,
    val feedValues: Set<Double>,
    val spindleValues: Set<Double>,
    val spindleModes: Set<String>,
    val feedModes: Set<String>,
    val units: Set<String>,
    val planes: Set<String>,
    val pauses: Set<String>,
    val coolant: Set<String>,
    val axes: Set<Char>,
    val endCodes: Set<String>,
    val rapidBlocks: Int,
    val feedBlocks: Int,
    val feedProfile: Set<String>
)

private val cncToken = Regex("""[A-Z][+-]?(?:\d+(?:\.\d*)?|\.\d+)(?![\d.])""", RegexOption.IGNORE_CASE)
private val partMarker = Regex(
    """(?:ЧЕРТ[ЕЁ]Ж|DRAWING|PART(?:\s*(?:NO|№))?|ДЕТАЛЬ)[\s.№:=_-]+([\p{L}\d][\p{L}\d._-]*)""",
    RegexOption.IGNORE_CASE
)
private val partSeparators = Regex("""[\s._\-/]+""")
private val numberQuery = Regex("""[OО]?\s*(\d+)""", RegexOption.IGNORE_CASE)
private val numberRuns = Regex("""[0-9]+(?:[./_-][0-9]+)*""")
private val cncComment = Regex("""\(([^()]*)\)|;([^\r\n]*)""")
private val rapidCommands = setOf("G0", "G28", "G30")
private val modalFeeds = setOf("G1", "G2", "G3", "G32", "G33")
private val feedCommands = modalFeeds + setOf("G31", "G38.2", "G38.3", "G38.4", "G38.5")
private val coloredMotionCommands = rapidCommands + feedCommands + "G53"
private val feedModeCommands = setOf("G94", "G95", "G98", "G99")
private val nonMotionCommands = setOf("G4", "G10", "G50", "G52", "G65", "G66", "G68", "G69", "G92")
private val workOffsets = (54..59).map { "G$it" }.toSet() + setOf("G54.1", "G59.1", "G59.2", "G59.3")
private val endCodes = setOf("M2", "M30", "M99")
private const val motionAxes = "XYZUVWABCE"

internal fun analyzeCncCode(text: String): CncProgramInsights {
    val offsets = linkedSetOf<String>()
    val tools = linkedSetOf<String>()
    val feeds = linkedSetOf<Double>()
    val speeds = linkedSetOf<Double>()
    val spindles = linkedSetOf<String>()
    val feedModes = linkedSetOf<String>()
    val units = linkedSetOf<String>()
    val planes = linkedSetOf<String>()
    val pauses = linkedSetOf<String>()
    val coolant = linkedSetOf<String>()
    val axes = linkedSetOf<Char>()
    val endings = linkedSetOf<String>()
    val profile = linkedSetOf<String>()
    var modalMotion: CncMotion? = null
    var rapidBlocks = 0
    var feedBlocks = 0
    var commentDepth = 0
    var active = true

    val blocks = text.lineSequence().map { line ->
        // Keep the original positions, including nested or multi-line comments.
        val code = StringBuilder(line.length)
        var semicolonComment = false
        val comments = mutableListOf<IntRange>()
        var commentStart = -1
        for ((index, char) in line.withIndex()) {
            val isComment = semicolonComment || commentDepth > 0 || char == '(' || char == ';'
            if (isComment && commentStart < 0) commentStart = index
            if (!isComment && commentStart >= 0) {
                comments += commentStart until index
                commentStart = -1
            }
            when {
                semicolonComment -> code.append(' ')
                char == ';' && commentDepth == 0 -> { semicolonComment = true; code.append(' ') }
                char == '(' -> { commentDepth++; code.append(' ') }
                char == ')' && commentDepth > 0 -> { commentDepth--; code.append(' ') }
                commentDepth > 0 -> code.append(' ')
                else -> code.append(char)
            }
        }
        if (commentStart >= 0) comments += commentStart until line.length
        val words = cncToken.findAll(code).toList()
        val gCodes = words.filter { it.value.startsWith('G', ignoreCase = true) }.map { canonicalCommand(it.value) }
        val mCodes = words.filter { it.value.startsWith('M', ignoreCase = true) }.map { canonicalCommand(it.value) }
        val end = mCodes.firstOrNull { it in endCodes }
        val explicit = gCodes.lastOrNull { it == "G0" || it in modalFeeds || it == "G80" }
        val cycle = gCodes.any(::isCycleCommand)
        if (explicit != null) {
            modalMotion = when (explicit) {
                "G0" -> CncMotion.RAPID
                "G80" -> null
                else -> CncMotion.FEED
            }
        }
        if (cycle) modalMotion = null
        val movementAxes = words.map { it.value.first().uppercaseChar() }.filter { it in motionAxes }
        val motion = when {
            gCodes.any { it in rapidCommands } -> CncMotion.RAPID
            cycle || gCodes.any { it in feedCommands } -> CncMotion.FEED
            gCodes.any { it in nonMotionCommands } -> null
            movementAxes.isNotEmpty() -> modalMotion
            else -> null
        }
        val toolWords = words.filter { it.value.startsWith('T', ignoreCase = true) }

        if (active) {
            offsets += gCodes.filter { it in workOffsets }
            tools += toolWords.map { it.value.uppercase(Locale.ROOT) }
            spindles += gCodes.filter { it == "G96" || it == "G97" }
            feedModes += gCodes.filter { it in feedModeCommands }
            units += gCodes.filter { it == "G20" || it == "G21" }
            planes += gCodes.filter { it == "G17" || it == "G18" || it == "G19" }
            pauses += mCodes.filter { it == "M0" || it == "M1" }
            coolant += mCodes.filter { it == "M7" || it == "M8" || it == "M9" }
            if (motion != null && movementAxes.isNotEmpty()) {
                axes += movementAxes
                if (motion == CncMotion.RAPID) rapidBlocks++ else feedBlocks++
            }
            words.forEach { word ->
                val value = word.value.drop(1).toDoubleOrNull()?.takeIf(Double::isFinite) ?: return@forEach
                when (word.value.first().uppercaseChar()) {
                    'F' -> if (value > 0) feeds.add(value)
                    'S' -> if (value >= 0) speeds.add(value)
                    'X', 'Z' -> if (motion == CncMotion.FEED && !cycle && value != 0.0) {
                        profile.add("${word.value.first().uppercaseChar()}${kotlin.math.round(value * 5)}")
                    }
                }
            }
            if (end != null) {
                endings += end
                active = false
            }
        }
        if (end != null || line.trim() == "%") modalMotion = null
        val moveWords = words.filter {
            val letter = it.value.first().uppercaseChar()
            letter in motionAxes || letter == 'F' || (cycle && letter in "IPQKRDL") ||
                (letter == 'G' && canonicalCommand(it.value) in coloredMotionCommands)
        }
        val greenWords = words.filter {
            it.value.startsWith('N', ignoreCase = true) ||
                (it.value.startsWith('G', ignoreCase = true) && isCycleCommand(canonicalCommand(it.value)))
        }
        CncCodeBlock(line, motion, toolWords.map { it.range }, moveWords.map { it.range },
            greenWords.map { it.range }, comments)
    }.toList()

    return CncProgramInsights(
        blocks, offsets, tools, feeds, speeds, spindles, feedModes, units, planes, pauses, coolant, axes,
        endings, rapidBlocks, feedBlocks, profile
    )
}

private fun canonicalCommand(word: String): String {
    val numeric = word.drop(1).trimEnd('.').toDoubleOrNull() ?: return word.uppercase(Locale.ROOT)
    val part = if (numeric == numeric.toInt().toDouble()) numeric.toInt().toString() else numeric.toString()
    return word.first().uppercaseChar() + part
}

private fun isCycleCommand(command: String): Boolean =
    command != "G80" && (command.removePrefix("G").toIntOrNull() ?: -1) in 70..89

internal fun CncProgram.librarySearchRank(rawQuery: String): Int? {
    val query = rawQuery.trim()
    if (query.isEmpty()) return 0
    val number = numberQuery.matchEntire(query)?.groupValues?.get(1)
    if (number != null && sameNumericId(programNumber.toString(), number)) return 0
    if (number != null && !query.first().isDigit()) return null

    val digits = query.filter(Char::isDigit)
    val title = title.orEmpty()
    val drawingTitle = NcParser.stripOperationLabel(title)
    if (digits.isNotEmpty() && query.all { it.isDigit() || it in " ._/-" }) {
        val fields = sequenceOf(drawingDigits.orEmpty(), drawingTitle.filter(Char::isDigit), title.filter(Char::isDigit)) +
            numberRuns.findAll(title).flatMap { match ->
                sequenceOf(match.value.filter(Char::isDigit)) + match.value.split('.', '/', '_', '-').asSequence()
            }
        return when {
            fields.any { sameNumericId(it, digits) } -> 1
            fields.any { it.contains(digits) } -> 2
            else -> null
        }
    }

    val normalized = canonicalPart(query)
    return if (
        programId.contains(query, true) || title.contains(query, true) ||
        (normalized.isNotEmpty() && canonicalPart(title).contains(normalized)) ||
        tools.any { it.equals(query, true) } || cycles.any { it.equals(query, true) }
    ) 2 else null
}

private fun sameNumericId(first: String, second: String): Boolean =
    first.isNotEmpty() && first.trimStart('0') == second.trimStart('0')

private fun canonicalPart(value: String): String = partSeparators.replace(value.uppercase(Locale.ROOT), "")

private data class SetupEvidence(
    val program: CncProgram,
    val part: String?,
    val partDisplay: String?,
    val operation: Int?,
    val setupOffsets: Set<String>,
    val machiningTools: Set<String>,
    val profile: Set<String>
)

internal data class CncSetupGroup(
    val title: String,
    val reason: String,
    val confirmedByLabels: Boolean,
    val stages: List<CncProgram>
)

internal fun findCncSetupGroups(programs: List<CncProgram>): List<CncSetupGroup> {
    val evidence = programs.asSequence()
        .filter { it.rawText != null && !it.isEmpty && !it.isStubBeforeM30 && !it.isProtected && it.activeCodeLines > 0 }
        .map(::setupEvidence).toList()
    val result = mutableListOf<CncSetupGroup>()
    val grouped = mutableSetOf<CncProgram>()

    evidence.filter { it.part != null }.groupBy { it.part }.forEach { (part, candidates) ->
        val distinct = candidates.distinctBy { it.program.normalizedCodeHash }
        val labeled = distinct.mapNotNull { it.operation }.distinct().size > 1
        val differentSetup = distinct.any { first ->
            distinct.any { second ->
                first !== second && (differentOffsets(first, second) || distinctTooling(first, second))
            }
        }
        if (distinct.size > 1 && (labeled || differentSetup)) {
            grouped += distinct.map { it.program }
            val display = candidates.mapNotNull { it.partDisplay }.maxByOrNull { it.count { c -> c == '.' } } ?: part
            result += CncSetupGroup(
                "Деталь $display",
                if (labeled) "Обозначения операций в заголовках или комментариях" else "Общий идентификатор детали и разные привязки или инструменты",
                labeled,
                stages(distinct)
            )
        }
    }

    // Without a part identifier require corroborating evidence, and keep only unambiguous pairs.
    val remaining = evidence.filterNot { it.program in grouped }.sortedBy { it.program.programNumber }
    val neighbours = remaining.zipWithNext().filter { (first, second) ->
        abs(first.program.programNumber - second.program.programNumber) == 1 &&
            (first.part == null || second.part == null || first.part == second.part) &&
            first.program.normalizedCodeHash != second.program.normalizedCodeHash &&
            differentOffsets(first, second) &&
            matchesProfile(first.profile, second.profile)
    }
    val frequency = neighbours.flatMap { listOf(it.first.program, it.second.program) }.groupingBy { it }.eachCount()
    neighbours.filter { frequency[it.first.program] == 1 && frequency[it.second.program] == 1 }.forEach { (first, second) ->
        result += CncSetupGroup(
            "${first.program.programId} / ${second.program.programId}",
            "Соседние номера O, близкий профиль X/Z и разные рабочие смещения",
            false,
            stages(listOf(first, second))
        )
    }

    return result.sortedWith(compareByDescending<CncSetupGroup> { it.confirmedByLabels }.thenBy {
        it.stages.minOf { stage -> stage.programNumber }
    })
}

private fun setupEvidence(program: CncProgram): SetupEvidence {
    val labels = cncLabels(program)
    val operation = program.operationTag?.toIntOrNull()
    val explicitPart = labels.firstNotNullOfOrNull {
        partMarker.find(it)?.groupValues?.get(1)?.trimEnd('.', '-', '_')?.takeIf { it.length > 2 }
    }
    val titleWithoutOperation = NcParser.stripOperationLabel(program.title.orEmpty())
    val drawing = numberRuns.findAll(titleWithoutOperation).map { it.value }
        .maxByOrNull { it.count(Char::isDigit) }?.takeIf { it.count(Char::isDigit) >= 5 }
    val cleanTitle = titleWithoutOperation.trim().trimEnd('.', '-', '_')
    val partDisplay = explicitPart ?: drawing ?: cleanTitle.takeIf {
        operation != null && it.length >= 4 && it.any(Char::isLetter) && it.any(Char::isDigit)
    }
    val part = partDisplay?.let(::canonicalPart)
    val info = analyzeCncCode(program.rawText)
    return SetupEvidence(program, part, partDisplay, operation, info.workOffsets, info.tools, info.feedProfile)
}

private fun cncLabels(program: CncProgram): Sequence<String> =
    sequenceOf(program.title.orEmpty()) + program.rawText.orEmpty().lineSequence().flatMap { line ->
        cncComment.findAll(line).map { it.groupValues[1].ifBlank { it.groupValues[2] } }
    }

private fun matchesProfile(first: Set<String>, second: Set<String>): Boolean {
    val shared = first.intersect(second).size
    return shared >= 4 && shared * 100 >= 70 * (first.size + second.size - shared)
}

private fun differentOffsets(first: SetupEvidence, second: SetupEvidence): Boolean =
    first.setupOffsets.isNotEmpty() && second.setupOffsets.isNotEmpty() && first.setupOffsets.intersect(second.setupOffsets).isEmpty()

private fun distinctTooling(first: SetupEvidence, second: SetupEvidence): Boolean =
    first.machiningTools.isNotEmpty() && second.machiningTools.isNotEmpty() &&
        first.machiningTools.intersect(second.machiningTools).isEmpty()

private fun stages(evidence: List<SetupEvidence>): List<CncProgram> =
    evidence.sortedWith(compareBy<SetupEvidence> { it.operation ?: Int.MAX_VALUE }.thenBy { it.program.programNumber })
        .map { it.program }
