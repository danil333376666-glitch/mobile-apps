package com.cnc.calculator.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cnc.calculator.audio.SoundManager
import com.cnc.calculator.data.HistoryStorage
import com.cnc.calculator.data.ToolsPrefsStorage
import com.cnc.calculator.logic.ConverterLogic
import com.cnc.calculator.logic.EvalResult
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalculatorUiState(
    val currentScreen: AppScreen = AppScreen.CALCULATOR,
    val expression: String = "",
    val expressionCursor: Int = 0,
    val previewResult: String = "",
    val errorMessage: String? = null,
    val limitNotice: String? = null,
    val limitNoticeTick: Int = 0,
    val isHistoryVisible: Boolean = false,
    val isScientificMode: Boolean = false,
    val isRadians: Boolean = false,
    val isSecondFunction: Boolean = false,
    val justEvaluated: Boolean = false,
    val evaluationTick: Int = 0,
    val history: List<HistoryItem> = emptyList(),
    val selectedHistoryId: Long? = null,
    // Converter state (raw strings without thousands spaces + exact raw cursors)
    val converterCategory: ConverterCategory = ConverterCategory.AREA,
    val topUnitIndex: Int = 0,
    val bottomUnitIndex: Int = 1,
    val topRawInput: String = "1",
    val topCursor: Int = 1,
    val bottomRawInput: String = "4046,8564224",
    val bottomCursor: Int = 12,
    val isTopFieldActive: Boolean = true,
    // Tips state (raw strings + exact raw cursors)
    val tipBillInput: String = "1000",
    val tipBillCursor: Int = 4,
    val tipPercentInput: String = "10",
    val tipPercentCursor: Int = 2,
    val tipPeopleInput: String = "1",
    val tipPeopleCursor: Int = 1,
    val activeTipField: TipField = TipField.BILL,
    // Multi-page Favorites & Recents for 2nd Converter tab
    val favoritePages: List<List<ToolId>> = listOf(ToolsPrefsStorage.DEFAULT_FAVORITES),
    val recentTools: List<ToolId> = emptyList(),
    // Workshop & App Theme settings
    val isDarkTheme: Boolean = false,
    val workshopFavorites: Set<WorkshopModuleId> = emptySet(),
    val favoriteThreads: List<String> = emptyList(),
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val liquidGlassEnabled: Boolean = true,
    val defaultPrecision: Int = 3,
    val accentColorId: Int = 0,
    val soundVolumeLevel: Int = 1,
    val charAnimationEnabled: Boolean = true,
    val highlightOperatorsEnabled: Boolean = true,
    val thousandsSeparatorEnabled: Boolean = true,
    val tooltipsEnabled: Boolean = true,
    val defaultCncBrandName: String = "HAAS",
    val defaultSpindleMaxRpm: Int = 4000
)

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {

    private val soundManager = SoundManager(application)
    private val historyStorage = HistoryStorage(application)
    private val toolsPrefsStorage = ToolsPrefsStorage(application)

    private val _uiState = MutableStateFlow(
        CalculatorUiState(
            isDarkTheme = toolsPrefsStorage.loadDarkTheme(),
            soundEnabled = toolsPrefsStorage.loadSoundEnabled(),
            hapticsEnabled = toolsPrefsStorage.loadHapticsEnabled(),
            keepScreenOn = toolsPrefsStorage.loadKeepScreenOn(),
            liquidGlassEnabled = toolsPrefsStorage.loadLiquidGlass(),
            defaultPrecision = toolsPrefsStorage.loadPrecision(),
            isRadians = toolsPrefsStorage.loadDefaultRadians(),
            accentColorId = toolsPrefsStorage.loadAccentColorId(),
            soundVolumeLevel = toolsPrefsStorage.loadSoundVolumeLevel(),
            charAnimationEnabled = toolsPrefsStorage.loadCharAnimation(),
            highlightOperatorsEnabled = toolsPrefsStorage.loadHighlightOperators(),
            thousandsSeparatorEnabled = toolsPrefsStorage.loadThousandsSeparator(),
            tooltipsEnabled = toolsPrefsStorage.loadTooltipsEnabled(),
            defaultCncBrandName = toolsPrefsStorage.loadDefaultCncBrand(),
            defaultSpindleMaxRpm = toolsPrefsStorage.loadDefaultSpindleMaxRpm()
        )
    )
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    init {
        soundManager.isEnabled = _uiState.value.soundEnabled
        soundManager.volumeLevel = _uiState.value.soundVolumeLevel
        viewModelScope.launch(Dispatchers.IO) {
            delay(40L)
            soundManager.initAsync()
            val savedHistory = historyStorage.loadHistory()
            val savedFavPages = toolsPrefsStorage.loadFavoritePages()
            val savedRecents = toolsPrefsStorage.loadRecents()
            val savedWsFavs = toolsPrefsStorage.loadWorkshopFavorites()
            val savedFavThreads = toolsPrefsStorage.loadFavoriteThreads()
            _uiState.update {
                it.copy(
                    history = savedHistory,
                    favoritePages = savedFavPages,
                    recentTools = savedRecents,
                    workshopFavorites = savedWsFavs,
                    favoriteThreads = savedFavThreads
                )
            }
        }
    }

    fun clearLimitNotice() {
        _uiState.update { it.copy(limitNotice = null) }
    }

    // ---------------- UI Navigation & Panel Toggles (NO SOUND) ----------------

    fun setConverterOpen(open: Boolean) {
        _uiState.update {
            it.copy(
                currentScreen = if (open) AppScreen.CONVERTER else AppScreen.CALCULATOR,
                isHistoryVisible = if (open) false else it.isHistoryVisible
            )
        }
    }

    fun setHistoryVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                isHistoryVisible = visible,
                isScientificMode = if (visible) false else it.isScientificMode,
                selectedHistoryId = if (!visible) null else it.selectedHistoryId
            )
        }
    }

    fun setScientificMode(active: Boolean) {
        _uiState.update {
            it.copy(
                isScientificMode = active,
                isHistoryVisible = if (active) false else it.isHistoryVisible
            )
        }
    }

    fun toggleAngleUnit() {
        var nextVal = false
        _uiState.update { state ->
            nextVal = !state.isRadians
            state.copy(isRadians = nextVal).withUpdatedPreview()
        }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveDefaultRadians(nextVal) }
    }

    fun toggleSecondFunctions() {
        _uiState.update { it.copy(isSecondFunction = !it.isSecondFunction) }
    }

    // ---------------- Main Calculator Virtual Cursor & Paste ----------------

    fun setExpressionCursor(rawOffset: Int) {
        _uiState.update { state ->
            val snapped = MathEvaluator.snapCursorOutOfFunctions(state.expression, rawOffset)
            state.copy(
                expressionCursor = snapped,
                justEvaluated = false,
                selectedHistoryId = null
            )
        }
    }

    fun onPasteExpression(clipboardText: String, replaceStart: Int = -1, replaceEnd: Int = -1) {
        val pasted = MathEvaluator.sanitizePastedExpression(clipboardText, MAX_DIGITS)
        if (pasted.isEmpty()) return
        _uiState.update { state ->
            val hasReplace = replaceStart >= 0 && replaceEnd > replaceStart
            val base = if (state.justEvaluated && !hasReplace) "" else state.expression
            val startIdx = if (hasReplace) replaceStart.coerceIn(0, base.length)
                else if (state.justEvaluated) 0
                else state.expressionCursor.coerceIn(0, base.length)
            val endIdx = if (hasReplace) replaceEnd.coerceIn(startIdx, base.length) else startIdx
            val left = base.substring(0, startIdx)
            val right = base.substring(endIdx)
            val cur = startIdx

            val candidate = left + pasted + right
            if (candidate.length > MathEvaluator.MAX_EXPRESSION_LENGTH) {
                return@update state.copy(limitNotice = "Слишком длинное выражение", limitNoticeTick = state.limitNoticeTick + 1)
            }
            val leftDigits = left.takeLastWhile { it.isDigit() || it == ',' }.count { it.isDigit() }
            val rightDigits = right.takeWhile { it.isDigit() || it == ',' }.count { it.isDigit() }
            val pastedLeadDigits = pasted.takeWhile { it.isDigit() || it == ',' }.count { it.isDigit() }
            val pastedIsSingleNum = pasted.all { it.isDigit() || it == ',' }

            val finalExpr: String
            val finalCur: Int
            if (pastedIsSingleNum && leftDigits + pastedLeadDigits + rightDigits > MAX_DIGITS) {
                val allowed = (MAX_DIGITS - leftDigits - rightDigits).coerceAtLeast(0)
                val trimmed = buildString {
                    var d = 0
                    for (c in pasted) {
                        if (c.isDigit()) {
                            if (d < allowed) {
                                append(c)
                                d++
                            }
                        } else if (c == ',' && !left.takeLastWhile { it.isDigit() || it == ',' }.contains(',') &&
                            !right.takeWhile { it.isDigit() || it == ',' }.contains(',')
                        ) {
                            append(c)
                        }
                    }
                }
                finalExpr = left + trimmed + right
                finalCur = left.length + trimmed.length
            } else {
                finalExpr = candidate
                finalCur = cur + pasted.length
            }

            state.copy(
                expression = finalExpr,
                expressionCursor = finalCur.coerceIn(0, finalExpr.length),
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false,
                selectedHistoryId = null
            ).withUpdatedPreview()
        }
    }

    // ---------------- Main Calculator Digits & Signs (WITH SOUND, CURSOR-AWARE) ----------------

    private fun tokenBoundsAround(expr: String, cursor: Int): Pair<Int, Int> {
        var start = cursor
        while (start > 0 && (expr[start - 1].isDigit() || expr[start - 1] == ',')) start--
        var end = cursor
        while (end < expr.length && (expr[end].isDigit() || expr[end] == ',')) end++
        return start to end
    }

    private fun isValueEndChar(ch: Char?): Boolean {
        return ch != null && (ch.isDigit() || ch == ')' || ch == 'π' || ch == 'e' || ch == '%' || ch == '!')
    }

    fun onDigit(digit: String) {
        val currentState = _uiState.value
        val base = if (currentState.justEvaluated) "" else currentState.expression
        val cur = if (currentState.justEvaluated) 0 else currentState.expressionCursor.coerceIn(0, base.length)

        val (tokStart, tokEnd) = tokenBoundsAround(base, cur)
        val token = base.substring(tokStart, tokEnd)
        val digitCount = token.count { it.isDigit() }
        val replacingSoleZero = token == "0" && cur == tokEnd && digit != ","

        if (digitCount >= MAX_DIGITS && !replacingSoleZero) {
            soundManager.play(KeySoundType.CLEAR)
            _uiState.update {
                it.copy(
                    limitNotice = "Максимум $MAX_DIGITS цифр",
                    limitNoticeTick = it.limitNoticeTick + 1
                )
            }
            return
        }

        soundManager.play(KeySoundType.DIGIT)
        _uiState.update { state ->
            val exprBase = if (state.justEvaluated) "" else state.expression
            val c = if (state.justEvaluated) 0 else state.expressionCursor.coerceIn(0, exprBase.length)
            val (tStart, tEnd) = tokenBoundsAround(exprBase, c)
            val tok = exprBase.substring(tStart, tEnd)

            val (next, nextCursor) = if (tok == "0" && c == tEnd) {
                val updated = exprBase.substring(0, tStart) + digit + exprBase.substring(tEnd)
                updated to (tStart + digit.length)
            } else {
                val updated = exprBase.substring(0, c) + digit + exprBase.substring(c)
                updated to (c + digit.length)
            }

            state.copy(
                expression = next,
                expressionCursor = nextCursor,
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false,
                selectedHistoryId = null
            ).withUpdatedPreview()
        }
    }

    fun onDecimalComma() {
        soundManager.play(KeySoundType.DIGIT)
        _uiState.update { state ->
            val base = if (state.justEvaluated) "0" else state.expression
            val cur = if (state.justEvaluated) 1 else state.expressionCursor.coerceIn(0, base.length)
            val (tokStart, tokEnd) = tokenBoundsAround(base, cur)
            val token = base.substring(tokStart, tokEnd)

            if (token.contains(',')) return@update state
            if (token.count { it.isDigit() } >= MAX_DIGITS) {
                return@update state.copy(
                    limitNotice = "Максимум $MAX_DIGITS цифр",
                    limitNoticeTick = state.limitNoticeTick + 1
                )
            }

            val left = base.substring(0, cur)
            val right = base.substring(cur)
            val prevChar = left.lastOrNull()

            val insert = when {
                prevChar == null -> "0,"
                prevChar.isDigit() -> ","
                prevChar in listOf(')', 'π', 'e', '%', '!') -> "×0,"
                else -> "0,"
            }
            val next = left + insert + right
            state.copy(
                expression = next,
                expressionCursor = cur + insert.length,
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false
            ).withUpdatedPreview()
        }
    }

    fun onOperator(op: String) {
        soundManager.play(KeySoundType.DIGIT)
        _uiState.update { state ->
            val expr = state.expression
            val cur = if (state.justEvaluated) expr.length else state.expressionCursor.coerceIn(0, expr.length)
            val left = expr.substring(0, cur)
            val right = expr.substring(cur)

            if (left.isEmpty()) {
                if (op == "−" || op == "-") {
                    val next = "−$right"
                    return@update state.copy(
                        expression = next,
                        expressionCursor = 1,
                        errorMessage = null,
                        limitNotice = null,
                        justEvaluated = false
                    ).withUpdatedPreview()
                }
                return@update state
            }

            val operators = setOf('+', '-', '−', '×', '÷', '^')
            val last = left.last()

            val (nextLeft, nextCur) = when {
                op == "%" -> {
                    if (isValueEndChar(last)) {
                        "$left%" to (cur + 1)
                    } else left to cur
                }
                last in operators -> {
                    if (left.length == 1 && (last == '−' || last == '-')) {
                        if (op == "−" || op == "-") left to cur else "" to 0
                    } else {
                        (left.dropLast(1) + op) to cur
                    }
                }
                last == '(' -> {
                    if (op == "−" || op == "-") "$left$op" to (cur + op.length) else left to cur
                }
                else -> "$left$op" to (cur + op.length)
            }

            val next = nextLeft + right
            state.copy(
                expression = next,
                expressionCursor = nextCur.coerceIn(0, next.length),
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false,
                selectedHistoryId = null
            ).withUpdatedPreview()
        }
    }

    fun onParentheses() {
        soundManager.play(KeySoundType.DIGIT)
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            val cur = if (state.justEvaluated) 0 else state.expressionCursor.coerceIn(0, base.length)
            val left = base.substring(0, cur)
            val right = base.substring(cur)

            val openCount = left.count { it == '(' }
            val closeCount = left.count { it == ')' }
            val last = left.lastOrNull()

            val insert = when {
                left.isEmpty() -> "("
                openCount > closeCount && isValueEndChar(last) -> ")"
                isValueEndChar(last) -> "×("
                else -> "("
            }
            val next = left + insert + right
            state.copy(
                expression = next,
                expressionCursor = cur + insert.length,
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false
            ).withUpdatedPreview()
        }
    }

    fun onToggleSign() {
        soundManager.play(KeySoundType.DIGIT)
        _uiState.update { state ->
            val expr = state.expression
            val cur = state.expressionCursor.coerceIn(0, expr.length)
            if (expr.isEmpty()) {
                return@update state.copy(expression = "(−", expressionCursor = 2, justEvaluated = false)
            }

            // Simple single number expression (positive or negative)
            val opSet = setOf('+', '−', '-', '×', '÷', '^', '(')
            if ((expr.startsWith("−") || expr.startsWith("-")) && !expr.drop(1).any { it in opSet }) {
                val next = expr.drop(1)
                return@update state.copy(
                    expression = next,
                    expressionCursor = (cur - 1).coerceIn(0, next.length),
                    errorMessage = null,
                    limitNotice = null,
                    justEvaluated = false
                ).withUpdatedPreview()
            }
            if (!expr.any { it in opSet }) {
                val next = "−$expr"
                return@update state.copy(
                    expression = next,
                    expressionCursor = (cur + 1).coerceIn(0, next.length),
                    errorMessage = null,
                    limitNotice = null,
                    justEvaluated = false
                ).withUpdatedPreview()
            }

            // Multi-part expression: negate/un-negate the number token around the cursor!
            val (tokStart, tokEnd) = tokenBoundsAround(expr, cur)
            val (next, nextCur) = if (tokStart < tokEnd) {
                val before = expr.substring(0, tokStart)
                val token = expr.substring(tokStart, tokEnd)
                val after = expr.substring(tokEnd)
                if (before.endsWith("(−")) {
                    // Unwrap "(−123)" or "(−123"
                    val trimmedBefore = before.dropLast(2)
                    if (after.startsWith(")")) {
                        (trimmedBefore + token + after.drop(1)) to (cur - 2)
                    } else {
                        (trimmedBefore + token + after) to (cur - 2)
                    }
                } else {
                    ("$before(−$token$after") to (cur + 2)
                }
            } else {
                val left = expr.substring(0, cur)
                val right = expr.substring(cur)
                if (left.endsWith("(−")) {
                    (left.dropLast(2) + right) to (cur - 2)
                } else {
                    ("$left(−$right") to (cur + 2)
                }
            }

            state.copy(
                expression = next,
                expressionCursor = nextCur.coerceIn(0, next.length),
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false
            ).withUpdatedPreview()
        }
    }

    fun onScientificFunction(token: String) {
        soundManager.play(KeySoundType.DIGIT)
        _uiState.update { state ->
            val base = if (state.justEvaluated && token in listOf("π", "e")) "" else state.expression
            val cur = if (state.justEvaluated) base.length else state.expressionCursor.coerceIn(0, base.length)
            val left = base.substring(0, cur)
            val right = base.substring(cur)
            val prev = left.lastOrNull()
            val needsMult = isValueEndChar(prev) || prev == ','

            val (next, nextCur) = when (token) {
                "x²" -> if (isValueEndChar(prev)) ("$left^2$right") to (cur + 2) else base to cur
                "x³" -> if (isValueEndChar(prev)) ("$left^3$right") to (cur + 2) else base to cur
                "xʸ" -> if (isValueEndChar(prev)) ("$left^$right") to (cur + 1) else base to cur
                "x!" -> if (isValueEndChar(prev)) ("$left!$right") to (cur + 1) else base to cur
                "1/x" -> {
                    if (state.justEvaluated && base.isNotEmpty()) {
                        val wrapped = "1÷($base)"
                        wrapped to wrapped.length
                    } else {
                        val ins = if (needsMult) "×1÷(" else "1÷("
                        ("$left$ins$right") to (cur + ins.length)
                    }
                }
                "eˣ" -> {
                    if (state.justEvaluated && base.isNotEmpty()) {
                        val wrapped = "e^($base)"
                        wrapped to wrapped.length
                    } else {
                        ("${left}e^($right") to (cur + 3)
                    }
                }
                "2ˣ" -> {
                    if (state.justEvaluated && base.isNotEmpty()) {
                        val wrapped = "2^($base)"
                        wrapped to wrapped.length
                    } else {
                        val ins = if (needsMult) "×2^(" else "2^("
                        ("$left$ins$right") to (cur + ins.length)
                    }
                }
                "10ˣ" -> {
                    if (state.justEvaluated && base.isNotEmpty()) {
                        val wrapped = "10^($base)"
                        wrapped to wrapped.length
                    } else {
                        val ins = if (needsMult) "×10^(" else "10^("
                        ("$left$ins$right") to (cur + ins.length)
                    }
                }
                "π", "e" -> ("$left$token$right") to (cur + token.length)
                else -> {
                    if (state.justEvaluated && base.isNotEmpty()) {
                        val wrapped = "$token$base)"
                        wrapped to wrapped.length
                    } else {
                        ("$left$token$right") to (cur + token.length)
                    }
                }
            }
            state.copy(
                expression = next,
                expressionCursor = nextCur.coerceIn(0, next.length),
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false
            ).withUpdatedPreview()
        }
    }

    fun onClear() {
        soundManager.play(KeySoundType.CLEAR)
        _uiState.update {
            it.copy(
                expression = "",
                expressionCursor = 0,
                previewResult = "",
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false,
                selectedHistoryId = null
            )
        }
    }

    fun onBackspace() {
        soundManager.play(KeySoundType.CLEAR)
        _uiState.update { state ->
            val expr = state.expression
            val cur = state.expressionCursor.coerceIn(0, expr.length)
            if (expr.isEmpty() || cur == 0) return@update state

            val left = expr.substring(0, cur)
            val right = expr.substring(cur)
            val matched = MathEvaluator.FUNCTION_TOKENS.firstOrNull { left.endsWith(it) }
            val newLeft = if (matched != null) {
                left.dropLast(matched.length)
            } else {
                left.dropLast(1)
            }
            val next = newLeft + right
            state.copy(
                expression = next,
                expressionCursor = newLeft.length,
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false
            ).withUpdatedPreview()
        }
    }

    fun onEquals() {
        soundManager.play(KeySoundType.EQUAL)
        var historyToPersist: List<HistoryItem>? = null

        _uiState.update { state ->
            if (state.expression.isEmpty()) return@update state
            when (val res = MathEvaluator.evaluate(state.expression, state.isRadians)) {
                is EvalResult.Success -> {
                    val rawResult = res.formatted.replace(" ", "").replace("-", "−")
                    val displayExpr = MathEvaluator.formatExpressionForDisplay(state.expression)
                    val now = System.currentTimeMillis()
                    val newHistory = if (MathEvaluator.hasOperatorsOrFunctions(state.expression)) {
                        val uniqueId = maxOf(now, (state.history.lastOrNull()?.id ?: 0L) + 1L)
                        val item = HistoryItem(
                            id = uniqueId,
                            expression = displayExpr,
                            result = res.formatted,
                            timestamp = now
                        )
                        val updated = (state.history + item).takeLast(100)
                        historyToPersist = updated
                        updated
                    } else {
                        state.history
                    }
                    state.copy(
                        expression = rawResult,
                        expressionCursor = rawResult.length,
                        previewResult = "",
                        errorMessage = null,
                        limitNotice = null,
                        justEvaluated = true,
                        evaluationTick = state.evaluationTick + 1,
                        history = newHistory
                    )
                }
                is EvalResult.Error -> {
                    state.copy(
                        errorMessage = res.message,
                        previewResult = ""
                    )
                }
                EvalResult.Empty -> state
            }
        }

        // Persist history strictly OUTSIDE _uiState.update to avoid duplicate IO launches
        historyToPersist?.let { toSave ->
            viewModelScope.launch(Dispatchers.IO) {
                historyStorage.saveHistory(toSave)
            }
        }
    }

    // ---------------- History Actions (NO SOUND) ----------------

    fun onHistoryItemClick(item: HistoryItem) {
        val cleanResult = item.result.replace(" ", "").replace("-", "−")
        _uiState.update { state ->
            val expr = state.expression
            val cur = state.expressionCursor.coerceIn(0, expr.length)
            val left = expr.substring(0, cur)
            val right = expr.substring(cur)
            val operators = setOf('+', '-', '−', '×', '÷', '^', '(')

            val (next, nextCur) = if (!state.justEvaluated && left.isNotEmpty() && left.last() in operators) {
                (left + cleanResult + right) to (cur + cleanResult.length)
            } else {
                cleanResult to cleanResult.length
            }
            state.copy(
                expression = next,
                expressionCursor = nextCur,
                errorMessage = null,
                limitNotice = null,
                justEvaluated = false,
                selectedHistoryId = item.id
            ).withUpdatedPreview()
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            historyStorage.clear()
        }
        _uiState.update {
            it.copy(
                history = emptyList(),
                selectedHistoryId = null
            )
        }
    }

    private fun CalculatorUiState.withUpdatedPreview(): CalculatorUiState {
        if (expression.isEmpty() || !MathEvaluator.hasOperatorsOrFunctions(expression)) {
            return copy(previewResult = "")
        }
        return when (val res = MathEvaluator.evaluate(expression, isRadians)) {
            is EvalResult.Success -> copy(previewResult = res.formatted)
            else -> copy(previewResult = "")
        }
    }

    // ---------------- Unit Converter UI, Cursor & Paste (NO SOUND) ----------------

    fun selectConverterCategory(category: ConverterCategory) {
        _uiState.update {
            it.copy(
                converterCategory = category,
                topUnitIndex = 0,
                bottomUnitIndex = 1,
                topRawInput = "1",
                topCursor = 1,
                isTopFieldActive = true
            )
        }
        if (category != ConverterCategory.TIPS) {
            recalculateConverter(fromTop = true)
        }
    }

    fun selectTopUnit(index: Int) {
        _uiState.update { it.copy(topUnitIndex = index) }
        recalculateConverter(fromTop = _uiState.value.isTopFieldActive)
    }

    fun selectBottomUnit(index: Int) {
        _uiState.update { it.copy(bottomUnitIndex = index) }
        recalculateConverter(fromTop = _uiState.value.isTopFieldActive)
    }

    fun setConverterActiveField(isTop: Boolean) {
        if (_uiState.value.converterCategory == ConverterCategory.TIPS) {
            val fields = TipField.entries
            val currentIdx = fields.indexOf(_uiState.value.activeTipField)
            val nextIdx = if (isTop) {
                (currentIdx - 1 + fields.size) % fields.size
            } else {
                (currentIdx + 1) % fields.size
            }
            _uiState.update { it.copy(activeTipField = fields[nextIdx]) }
        } else {
            _uiState.update { state ->
                state.copy(
                    isTopFieldActive = isTop,
                    topCursor = if (isTop) state.topRawInput.length else state.topCursor,
                    bottomCursor = if (!isTop) state.bottomRawInput.length else state.bottomCursor
                )
            }
        }
    }

    fun setConverterFieldAndCursor(isTop: Boolean, rawOffset: Int) {
        _uiState.update { state ->
            if (isTop) {
                state.copy(
                    isTopFieldActive = true,
                    topCursor = rawOffset.coerceIn(0, state.topRawInput.length)
                )
            } else {
                state.copy(
                    isTopFieldActive = false,
                    bottomCursor = rawOffset.coerceIn(0, state.bottomRawInput.length)
                )
            }
        }
    }

    fun onPasteConverter(
        isTop: Boolean,
        clipboardText: String,
        replaceStart: Int = -1,
        replaceEnd: Int = -1
    ) {
        val state = _uiState.value
        val allowNeg = state.converterCategory == ConverterCategory.TEMPERATURE
        val sanitized = MathEvaluator.sanitizePastedNumber(
            clipboardText = clipboardText,
            allowNegative = allowNeg,
            allowDecimal = true,
            maxDigits = MAX_DIGITS
        )
        if (sanitized.isEmpty()) return

        _uiState.update { s ->
            val existing = if (isTop) s.topRawInput else s.bottomRawInput
            val isPartialReplace = replaceStart >= 0 && replaceEnd > replaceStart &&
                !(replaceStart == 0 && replaceEnd >= existing.length) &&
                existing != "Ошибка" && !existing.contains('E')

            val (finalVal, finalCur) = if (isPartialReplace) {
                val st = replaceStart.coerceIn(0, existing.length)
                val en = replaceEnd.coerceIn(st, existing.length)
                val merged = existing.substring(0, st) + sanitized + existing.substring(en)
                val cleaned = MathEvaluator.sanitizePastedNumber(
                    clipboardText = merged,
                    allowNegative = allowNeg,
                    allowDecimal = true,
                    maxDigits = MAX_DIGITS
                ).ifEmpty { "0" }
                cleaned to (st + sanitized.length).coerceIn(0, cleaned.length)
            } else {
                sanitized to sanitized.length
            }

            if (isTop) {
                s.copy(
                    isTopFieldActive = true,
                    topRawInput = finalVal,
                    topCursor = finalCur
                )
            } else {
                s.copy(
                    isTopFieldActive = false,
                    bottomRawInput = finalVal,
                    bottomCursor = finalCur
                )
            }
        }
        recalculateConverter(fromTop = isTop)
    }

    fun selectTipField(field: TipField) {
        _uiState.update { state ->
            when (field) {
                TipField.BILL -> state.copy(activeTipField = field, tipBillCursor = state.tipBillInput.length)
                TipField.PERCENT -> state.copy(activeTipField = field, tipPercentCursor = state.tipPercentInput.length)
                TipField.PEOPLE -> state.copy(activeTipField = field, tipPeopleCursor = state.tipPeopleInput.length)
            }
        }
    }

    fun setTipFieldAndCursor(field: TipField, rawOffset: Int) {
        _uiState.update { state ->
            when (field) {
                TipField.BILL -> state.copy(
                    activeTipField = field,
                    tipBillCursor = rawOffset.coerceIn(0, state.tipBillInput.length)
                )
                TipField.PERCENT -> state.copy(
                    activeTipField = field,
                    tipPercentCursor = rawOffset.coerceIn(0, state.tipPercentInput.length)
                )
                TipField.PEOPLE -> state.copy(
                    activeTipField = field,
                    tipPeopleCursor = rawOffset.coerceIn(0, state.tipPeopleInput.length)
                )
            }
        }
    }

    fun onPasteTip(
        field: TipField,
        clipboardText: String,
        replaceStart: Int = -1,
        replaceEnd: Int = -1
    ) {
        val maxLen = if (field == TipField.BILL) 10 else 3
        val allowDecimal = field != TipField.PEOPLE
        val sanitized = MathEvaluator.sanitizePastedNumber(
            clipboardText = clipboardText,
            allowNegative = false,
            allowDecimal = allowDecimal,
            maxDigits = maxLen
        )
        if (sanitized.isEmpty()) return

        _uiState.update { state ->
            val existing = when (field) {
                TipField.BILL -> state.tipBillInput
                TipField.PERCENT -> state.tipPercentInput
                TipField.PEOPLE -> state.tipPeopleInput
            }
            val isPartialReplace = replaceStart >= 0 && replaceEnd > replaceStart &&
                !(replaceStart == 0 && replaceEnd >= existing.length)

            val rawMerged = if (isPartialReplace) {
                val st = replaceStart.coerceIn(0, existing.length)
                val en = replaceEnd.coerceIn(st, existing.length)
                MathEvaluator.sanitizePastedNumber(
                    clipboardText = existing.substring(0, st) + sanitized + existing.substring(en),
                    allowNegative = false,
                    allowDecimal = allowDecimal,
                    maxDigits = maxLen
                ).ifEmpty { if (field == TipField.PEOPLE) "1" else "0" }
            } else {
                sanitized
            }
            val normalized = if (field == TipField.PEOPLE && rawMerged == "0") "1" else rawMerged
            val cur = if (isPartialReplace) (replaceStart + sanitized.length).coerceIn(0, normalized.length) else normalized.length

            when (field) {
                TipField.BILL -> state.copy(activeTipField = field, tipBillInput = normalized, tipBillCursor = cur)
                TipField.PERCENT -> state.copy(activeTipField = field, tipPercentInput = normalized, tipPercentCursor = cur)
                TipField.PEOPLE -> state.copy(activeTipField = field, tipPeopleInput = normalized, tipPeopleCursor = cur)
            }
        }
    }

    fun setTipPercentPreset(percent: Int) {
        val pStr = percent.toString()
        _uiState.update { it.copy(tipPercentInput = pStr, tipPercentCursor = pStr.length) }
    }

    // ---------------- Unit Converter Digits & Signs (WITH SOUND, CURSOR-AWARE) ----------------

    fun onConverterKey(key: String) {
        val state = _uiState.value

        if (state.converterCategory == ConverterCategory.TIPS) {
            val soundType = if (key == "C" || key == "BS") KeySoundType.CLEAR else KeySoundType.DIGIT
            soundManager.play(soundType)
            handleTipKey(key)
            return
        }

        val rawCurrent = if (state.isTopFieldActive) state.topRawInput else state.bottomRawInput
        val cur = (if (state.isTopFieldActive) state.topCursor else state.bottomCursor)
            .coerceIn(0, rawCurrent.length)
        val isNonEditableFormat = rawCurrent == "Ошибка" || rawCurrent.contains('E')
        val digitCount = rawCurrent.count { it.isDigit() }

        // If hitting 15-digit limit on a normal digit, play clear thud
        val hitLimit = key != "C" && key != "BS" && key != "+/-" && key != "," &&
            !isNonEditableFormat &&
            !(rawCurrent == "0" && cur == 1) &&
            !(rawCurrent == "-0" && cur == 2) &&
            digitCount >= MAX_DIGITS

        val soundType = when {
            key == "C" || key == "BS" || hitLimit -> KeySoundType.CLEAR
            else -> KeySoundType.DIGIT
        }
        soundManager.play(soundType)

        if (hitLimit) return

        val (updated, nextCur) = when (key) {
            "C" -> "0" to 1
            "BS" -> {
                if (isNonEditableFormat) {
                    "0" to 1
                } else if (cur == 0) {
                    rawCurrent to 0
                } else {
                    val edited = rawCurrent.substring(0, cur - 1) + rawCurrent.substring(cur)
                    if (edited.isEmpty() || edited == "-") "0" to 1
                    else edited to (cur - 1)
                }
            }
            "+/-" -> {
                if (state.converterCategory != ConverterCategory.TEMPERATURE || rawCurrent == "0" || rawCurrent == "Ошибка") {
                    rawCurrent to cur
                } else if (rawCurrent.startsWith("-")) {
                    rawCurrent.drop(1) to (cur - 1).coerceAtLeast(0)
                } else {
                    "-$rawCurrent" to (cur + 1)
                }
            }
            "," -> {
                if (isNonEditableFormat) {
                    "0," to 2
                } else if (rawCurrent.contains(",") || digitCount >= MAX_DIGITS) {
                    rawCurrent to cur
                } else {
                    val left = rawCurrent.substring(0, cur)
                    val right = rawCurrent.substring(cur)
                    if (left.isEmpty() || left == "-") {
                        ("${left}0,$right") to (cur + 2)
                    } else {
                        ("$left,$right") to (cur + 1)
                    }
                }
            }
            else -> {
                if (isNonEditableFormat || (rawCurrent == "0" && cur == 1)) {
                    key to 1
                } else if (rawCurrent == "-0" && cur == 2) {
                    "-$key" to 2
                } else {
                    val safeCur = if (rawCurrent.startsWith("-") && cur == 0) 1 else cur
                    val edited = rawCurrent.substring(0, safeCur) + key + rawCurrent.substring(safeCur)
                    edited to (safeCur + 1)
                }
            }
        }

        _uiState.update { s ->
            if (s.isTopFieldActive) {
                s.copy(topRawInput = updated, topCursor = nextCur.coerceIn(0, updated.length))
            } else {
                s.copy(bottomRawInput = updated, bottomCursor = nextCur.coerceIn(0, updated.length))
            }
        }
        recalculateConverter(fromTop = state.isTopFieldActive)
    }

    private fun handleTipKey(key: String) {
        _uiState.update { state ->
            val (current, cur) = when (state.activeTipField) {
                TipField.BILL -> state.tipBillInput to state.tipBillCursor
                TipField.PERCENT -> state.tipPercentInput to state.tipPercentCursor
                TipField.PEOPLE -> state.tipPeopleInput to state.tipPeopleCursor
            }
            val safeCur = cur.coerceIn(0, current.length)
            val allowDecimal = state.activeTipField != TipField.PEOPLE
            val maxDigits = if (state.activeTipField == TipField.BILL) 10 else 3
            val digitCount = current.count { it.isDigit() }

            val (next, nextCur) = when (key) {
                "C" -> if (state.activeTipField == TipField.PEOPLE) "1" to 1 else "0" to 1
                "BS" -> {
                    if (safeCur == 0) {
                        current to 0
                    } else {
                        val edited = current.substring(0, safeCur - 1) + current.substring(safeCur)
                        if (edited.isEmpty()) {
                            if (state.activeTipField == TipField.PEOPLE) "1" to 1 else "0" to 1
                        } else {
                            edited to (safeCur - 1)
                        }
                    }
                }
                "," -> {
                    if (!allowDecimal || current.contains(",") || digitCount >= maxDigits) {
                        current to safeCur
                    } else if (safeCur == 0) {
                        "0,$current" to 2
                    } else {
                        (current.substring(0, safeCur) + "," + current.substring(safeCur)) to (safeCur + 1)
                    }
                }
                "+/-" -> current to safeCur
                else -> {
                    if (current == "0" && safeCur == 1) {
                        key to 1
                    } else if (digitCount >= maxDigits) {
                        current to safeCur
                    } else {
                        (current.substring(0, safeCur) + key + current.substring(safeCur)) to (safeCur + 1)
                    }
                }
            }

            val clampedCur = nextCur.coerceIn(0, next.length)
            when (state.activeTipField) {
                TipField.BILL -> state.copy(tipBillInput = next, tipBillCursor = clampedCur)
                TipField.PERCENT -> state.copy(tipPercentInput = next, tipPercentCursor = clampedCur)
                TipField.PEOPLE -> state.copy(tipPeopleInput = next, tipPeopleCursor = clampedCur)
            }
        }
    }

    private fun recalculateConverter(fromTop: Boolean) {
        _uiState.update { state ->
            val units = ConverterLogic.unitsFor(state.converterCategory)
            if (units.size < 2) return@update state
            val topUnit = units[state.topUnitIndex.coerceIn(units.indices)]
            val bottomUnit = units[state.bottomUnitIndex.coerceIn(units.indices)]

            if (fromTop) {
                val v = ConverterLogic.parseUserInput(state.topRawInput) ?: 0.0
                val converted = ConverterLogic.convert(state.converterCategory, v, topUnit, bottomUnit)
                val formattedRaw = MathEvaluator.formatNumber(converted, maxFractionDigits = 7).replace(" ", "")
                state.copy(
                    bottomRawInput = formattedRaw,
                    bottomCursor = formattedRaw.length
                )
            } else {
                val v = ConverterLogic.parseUserInput(state.bottomRawInput) ?: 0.0
                val converted = ConverterLogic.convert(state.converterCategory, v, bottomUnit, topUnit)
                val formattedRaw = MathEvaluator.formatNumber(converted, maxFractionDigits = 7).replace(" ", "")
                state.copy(
                    topRawInput = formattedRaw,
                    topCursor = formattedRaw.length
                )
            }
        }
    }


    // ---------------- Multi-Page Favorites & Recents ----------------

    fun isToolFavorite(id: ToolId): Boolean {
        return _uiState.value.favoritePages.any { id in it }
    }

    /**
     * Adds [id] to the preferred page if it has < 9 slots, otherwise finds/creates the next page with room.
     * Returns the page index where the tool was placed.
     */
    fun addFavorite(id: ToolId, preferredPage: Int = 0): Int {
        var placedPage = 0
        var pagesToSave: List<List<ToolId>>? = null

        _uiState.update { state ->
            // Already present?
            val existingPage = state.favoritePages.indexOfFirst { id in it }
            if (existingPage != -1) {
                placedPage = existingPage
                return@update state
            }

            val mutable = state.favoritePages.map { it.toMutableList() }.toMutableList()
            if (mutable.isEmpty()) mutable.add(mutableListOf())

            val targetPage = when {
                preferredPage in mutable.indices && mutable[preferredPage].size < ToolsPrefsStorage.ITEMS_PER_PAGE -> {
                    preferredPage
                }
                else -> {
                    val firstWithSpace = mutable.indexOfFirst { it.size < ToolsPrefsStorage.ITEMS_PER_PAGE }
                    if (firstWithSpace != -1) {
                        firstWithSpace
                    } else {
                        mutable.add(mutableListOf())
                        mutable.lastIndex
                    }
                }
            }

            mutable[targetPage].add(id)
            placedPage = targetPage
            val result = mutable.map { it.toList() }
            pagesToSave = result
            state.copy(favoritePages = result)
        }

        pagesToSave?.let { toSave ->
            viewModelScope.launch(Dispatchers.IO) {
                toolsPrefsStorage.saveFavoritePages(toSave)
            }
        }
        return placedPage
    }

    fun removeFavorite(id: ToolId) {
        var pagesToSave: List<List<ToolId>>? = null
        _uiState.update { state ->
            val updated = state.favoritePages
                .map { page -> page.filterNot { it == id } }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf(emptyList<ToolId>()) }
            pagesToSave = updated
            state.copy(favoritePages = updated)
        }
        pagesToSave?.let { toSave ->
            viewModelScope.launch(Dispatchers.IO) {
                toolsPrefsStorage.saveFavoritePages(toSave)
            }
        }
    }

    fun toggleFavorite(id: ToolId, preferredPage: Int = 0): Boolean {
        return if (isToolFavorite(id)) {
            removeFavorite(id)
            false
        } else {
            addFavorite(id, preferredPage)
            true
        }
    }

    /**
     * Reorders a favorite item smoothly within a page or across pages.
     * Automatically compacts empty intermediate pages when drag finishes if [compactEmpty] is true.
     */
    fun moveFavoriteItem(
        toolId: ToolId,
        targetPage: Int,
        targetSlotIndex: Int,
        compactEmpty: Boolean = false
    ) {
        var pagesToSave: List<List<ToolId>>? = null

        _uiState.update { state ->
            val mutable = state.favoritePages.map { it.toMutableList() }.toMutableList()
            while (mutable.size <= targetPage) {
                mutable.add(mutableListOf())
            }

            // Remove toolId from its current page
            var removed = false
            for (p in mutable) {
                if (p.remove(toolId)) {
                    removed = true
                    break
                }
            }
            if (!removed) return@update state

            val destPage = mutable[targetPage]
            val safeSlot = targetSlotIndex.coerceIn(0, destPage.size)
            destPage.add(safeSlot, toolId)

            // If destination page overflowed past 9 items, ripple the 10th item to the next page cleanly
            var pIdx = targetPage
            while (mutable[pIdx].size > ToolsPrefsStorage.ITEMS_PER_PAGE) {
                val overflow = mutable[pIdx].removeAt(mutable[pIdx].lastIndex)
                if (pIdx + 1 >= mutable.size) {
                    mutable.add(mutableListOf())
                }
                mutable[pIdx + 1].add(0, overflow)
                pIdx++
            }

            val finalPages: List<List<ToolId>> = if (compactEmpty) {
                mutable.filter { it.isNotEmpty() }.map { it.toList() }.ifEmpty { listOf(emptyList<ToolId>()) }
            } else {
                mutable.map { it.toList() }
            }
            pagesToSave = finalPages
            state.copy(favoritePages = finalPages)
        }

        pagesToSave?.let { toSave ->
            viewModelScope.launch(Dispatchers.IO) {
                toolsPrefsStorage.saveFavoritePages(toSave)
            }
        }
    }

    fun compactFavoritePages() {
        var pagesToSave: List<List<ToolId>>? = null
        _uiState.update { state ->
            val cleaned = state.favoritePages.filter { it.isNotEmpty() }.ifEmpty { listOf(emptyList<ToolId>()) }
            if (cleaned == state.favoritePages) return@update state
            pagesToSave = cleaned
            state.copy(favoritePages = cleaned)
        }
        pagesToSave?.let { toSave ->
            viewModelScope.launch(Dispatchers.IO) {
                toolsPrefsStorage.saveFavoritePages(toSave)
            }
        }
    }

    fun recordRecentTool(id: ToolId) {
        var toSave: List<ToolId>? = null
        _uiState.update { state ->
            val updated = (listOf(id) + state.recentTools.filterNot { it == id }).take(18)
            toSave = updated
            state.copy(recentTools = updated)
        }
        toSave?.let { list ->
            viewModelScope.launch(Dispatchers.IO) {
                toolsPrefsStorage.saveRecents(list)
            }
        }
    }


    // ---------------- Workshop Theme & Favorites ----------------

    fun setDarkTheme(enabled: Boolean) {
        _uiState.update { it.copy(isDarkTheme = enabled) }
        viewModelScope.launch(Dispatchers.IO) {
            toolsPrefsStorage.saveDarkTheme(enabled)
        }
    }

    fun toggleWorkshopFavorite(id: WorkshopModuleId): Boolean {
        var added = false
        var toSave: Set<WorkshopModuleId>? = null
        _uiState.update { state ->
            val updated = if (id in state.workshopFavorites) {
                added = false
                state.workshopFavorites - id
            } else {
                added = true
                state.workshopFavorites + id
            }
            toSave = updated
            state.copy(workshopFavorites = updated)
        }
        toSave?.let { set ->
            viewModelScope.launch(Dispatchers.IO) {
                toolsPrefsStorage.saveWorkshopFavorites(set)
            }
        }
        return added
    }


    fun toggleFavoriteThread(threadKey: String): Boolean {
        var added = false
        var toSave: List<String>? = null
        _uiState.update { state ->
            val updated = if (threadKey in state.favoriteThreads) {
                added = false
                state.favoriteThreads.filterNot { it == threadKey }
            } else {
                added = true
                listOf(threadKey) + state.favoriteThreads
            }
            toSave = updated
            state.copy(favoriteThreads = updated)
        }
        toSave?.let { list ->
            viewModelScope.launch(Dispatchers.IO) {
                toolsPrefsStorage.saveFavoriteThreads(list)
            }
        }
        return added
    }

    fun setSoundEnabled(enabled: Boolean) {
        soundManager.isEnabled = enabled
        _uiState.update { it.copy(soundEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveSoundEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(hapticsEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveHapticsEnabled(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        _uiState.update { it.copy(keepScreenOn = enabled) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveKeepScreenOn(enabled) }
    }

    fun setLiquidGlassEnabled(enabled: Boolean) {
        _uiState.update { it.copy(liquidGlassEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveLiquidGlass(enabled) }
    }

    fun setDefaultPrecision(digits: Int) {
        val clamped = digits.coerceIn(2, 4)
        _uiState.update { it.copy(defaultPrecision = clamped) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.savePrecision(clamped) }
    }

    fun setDefaultRadians(rad: Boolean) {
        _uiState.update { it.copy(isRadians = rad).withUpdatedPreview() }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveDefaultRadians(rad) }
    }

    fun setAccentColorId(id: Int) {
        val clamped = id.coerceIn(0, 4)
        _uiState.update { it.copy(accentColorId = clamped) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveAccentColorId(clamped) }
    }

    fun setSoundVolumeLevel(level: Int) {
        val clamped = level.coerceIn(0, 2)
        soundManager.volumeLevel = clamped
        _uiState.update { it.copy(soundVolumeLevel = clamped) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveSoundVolumeLevel(clamped) }
    }

    fun setCharAnimationEnabled(enabled: Boolean) {
        _uiState.update { it.copy(charAnimationEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveCharAnimation(enabled) }
    }

    fun setHighlightOperatorsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(highlightOperatorsEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveHighlightOperators(enabled) }
    }

    fun setThousandsSeparatorEnabled(enabled: Boolean) {
        _uiState.update { it.copy(thousandsSeparatorEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveThousandsSeparator(enabled) }
    }

    fun setTooltipsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(tooltipsEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveTooltipsEnabled(enabled) }
    }

    fun setDefaultCncBrandName(name: String) {
        _uiState.update { it.copy(defaultCncBrandName = name) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveDefaultCncBrand(name) }
    }

    fun setDefaultSpindleMaxRpm(rpm: Int) {
        val clamped = rpm.coerceIn(500, 12000)
        _uiState.update { it.copy(defaultSpindleMaxRpm = clamped) }
        viewModelScope.launch(Dispatchers.IO) { toolsPrefsStorage.saveDefaultSpindleMaxRpm(clamped) }
    }

    fun resetAllSettings() {
        setDarkTheme(false)
        setAccentColorId(0)
        setSoundEnabled(true)
        setSoundVolumeLevel(1)
        setHapticsEnabled(true)
        setKeepScreenOn(false)
        setLiquidGlassEnabled(true)
        setDefaultPrecision(3)
        setDefaultRadians(false)
        setCharAnimationEnabled(true)
        setHighlightOperatorsEnabled(true)
        setThousandsSeparatorEnabled(true)
        setTooltipsEnabled(true)
        setDefaultCncBrandName("HAAS")
        setDefaultSpindleMaxRpm(4000)
    }

    override fun onCleared() {
        super.onCleared()
        soundManager.release()
    }

    companion object {
        const val MAX_DIGITS = 15
    }
}
