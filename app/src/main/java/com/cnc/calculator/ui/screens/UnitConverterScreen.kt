package com.cnc.calculator.ui.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick as semanticsClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.logic.ConverterLogic
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.model.*
import com.cnc.calculator.ui.components.*
import com.cnc.calculator.ui.theme.*
import com.cnc.calculator.viewmodel.CalculatorUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun UnitConverterScreen(
    uiState: CalculatorUiState,
    onBack: () -> Unit,
    onOpenToolsCatalog: () -> Unit,
    favoriteToolIds: Set<ToolId>,
    onToggleCategoryFavorite: (ConverterCategory) -> Boolean,
    onSelectCategory: (ConverterCategory) -> Unit,
    onSelectTopUnit: (Int) -> Unit,
    onSelectBottomUnit: (Int) -> Unit,
    onSetActiveField: (Boolean) -> Unit,
    onSetConverterFieldAndCursor: (Boolean, Int) -> Unit,
    onPasteConverter: (Boolean, String, Int, Int) -> Unit,
    onSelectTipField: (TipField) -> Unit,
    onSetTipFieldAndCursor: (TipField, Int) -> Unit,
    onPasteTip: (TipField, String, Int, Int) -> Unit,
    onSetTipPreset: (Int) -> Unit,
    onKeyPress: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .pointerInput(Unit) { /* Keep taps on this panel above the calculator. */ }
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Назад" }
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                BackChevronIcon(color = TextPrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Конвертация единиц",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            ConverterToolsTabButton(
                tooltipText = "Все калькуляторы и инструменты",
                onClick = onOpenToolsCatalog
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(ConverterCategory.entries) { category ->
                val selected = category == uiState.converterCategory
                val linkedTool = remember(category) { ToolsCatalogRegistry.toolForPrimaryCategory(category) }
                val isFav = linkedTool != null && linkedTool.id in favoriteToolIds
                val pillBg by animateColorAsState(
                    targetValue = if (selected) HistoryButtonBg else Color.Transparent,
                    label = "tab_bg"
                )
                ConverterCategoryTabPill(
                    title = category.title,
                    selected = selected,
                    isFavorite = isFav,
                    pillBg = pillBg,
                    onClick = { onSelectCategory(category) },
                    onToggleFavorite = { onToggleCategoryFavorite(category) }
                )
            }
        }

        HorizontalDivider(color = DividerLight, thickness = 1.dp)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (uiState.converterCategory == ConverterCategory.TIPS) {
                TipsConverterBody(
                    billInput = uiState.tipBillInput,
                    billCursor = uiState.tipBillCursor,
                    percentInput = uiState.tipPercentInput,
                    percentCursor = uiState.tipPercentCursor,
                    peopleInput = uiState.tipPeopleInput,
                    peopleCursor = uiState.tipPeopleCursor,
                    activeField = uiState.activeTipField,
                    onSelectField = onSelectTipField,
                    onSetFieldAndCursor = onSetTipFieldAndCursor,
                    onPasteTip = onPasteTip,
                    onSelectPreset = onSetTipPreset
                )
            } else {
                val units = remember(uiState.converterCategory) {
                    ConverterLogic.unitsFor(uiState.converterCategory)
                }
                val topUnit = units[uiState.topUnitIndex.coerceIn(units.indices)]
                val bottomUnit = units[uiState.bottomUnitIndex.coerceIn(units.indices)]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    ConverterUnitField(
                        units = units,
                        selectedUnit = topUnit,
                        rawValue = uiState.topRawInput,
                        rawCursor = uiState.topCursor,
                        isActive = uiState.isTopFieldActive,
                        onSelectUnit = onSelectTopUnit,
                        onFocus = { onSetActiveField(true) },
                        onCursorTapped = { rawOffset -> onSetConverterFieldAndCursor(true, rawOffset) },
                        onPaste = { text, s, e -> onPasteConverter(true, text, s, e) },
                        modifier = Modifier.weight(1f)
                    )

                    HorizontalDivider(color = DividerLight, thickness = 1.dp)

                    ConverterUnitField(
                        units = units,
                        selectedUnit = bottomUnit,
                        rawValue = uiState.bottomRawInput,
                        rawCursor = uiState.bottomCursor,
                        isActive = !uiState.isTopFieldActive,
                        onSelectUnit = onSelectBottomUnit,
                        onFocus = { onSetActiveField(false) },
                        onCursorTapped = { rawOffset -> onSetConverterFieldAndCursor(false, rawOffset) },
                        onPaste = { text, s, e -> onPasteConverter(false, text, s, e) },
                        modifier = Modifier.weight(1f)
                    )

                    HorizontalDivider(color = DividerLight, thickness = 1.dp)
                }
            }
        }

        ConverterKeypad(
            isNegativeAllowed = uiState.converterCategory == ConverterCategory.TEMPERATURE,
            onKey = onKeyPress,
            onMoveUp = { onSetActiveField(true) },
            onMoveDown = { onSetActiveField(false) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        )
    }
}

@Composable
private fun ConverterUnitField(
    units: List<UnitDef>,
    selectedUnit: UnitDef,
    rawValue: String,
    rawCursor: Int,
    isActive: Boolean,
    onSelectUnit: (Int) -> Unit,
    onFocus: () -> Unit,
    onCursorTapped: (Int) -> Unit,
    onPaste: (String, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val mapping = remember(rawValue) {
        MathEvaluator.formatExpressionWithMapping(rawValue)
    }
    val displayText = mapping.displayText
    val cursorDisplayIdx = mapping.toDisplayOffset(rawCursor)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onFocus() }
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = true }
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedUnit.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                SmallDropdownTriangle(color = TextPrimary, sizeDp = 9.dp)
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = SurfaceWhite
            ) {
                units.forEachIndexed { idx, unit ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${unit.name} (${unit.symbol})",
                                fontSize = 14.sp,
                                color = if (unit.id == selectedUnit.id) AccentGreen else TextPrimary,
                                fontWeight = if (unit.id == selectedUnit.id) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectUnit(idx)
                        }
                    )
                }
            }
        }

        // Editable value row with virtual cursor, auto-fit 15 digits & long-press Copy/Paste
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Bottom
        ) {
            EditableNumberText(
                displayText = displayText,
                animateChars = isActive,
                placeholderText = "0",
                cursorDisplayIndex = cursorDisplayIdx,
                showCursor = isActive,
                cursorColorProvider = { AccentGreen },
                copyText = displayText,
                maxFontSizeSp = 32f,
                minFontSizeSp = 17.5f,
                fontWeight = if (isActive) FontWeight.Normal else FontWeight.Light,
                textColor = if (isActive) AccentGreen else TextPrimary,
                onCursorTapped = { dispOffset ->
                    onCursorTapped(mapping.toRawOffset(dispOffset))
                },
                onPaste = { pasted, dispRange ->
                    if (dispRange != null && !dispRange.collapsed) {
                        onPaste(pasted, mapping.toRawOffset(dispRange.min), mapping.toRawOffset(dispRange.max))
                    } else {
                        onPaste(pasted, -1, -1)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = selectedUnit.symbol,
                fontSize = 16.sp,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
    }
}

@Composable
private fun TipsConverterBody(
    billInput: String,
    billCursor: Int,
    percentInput: String,
    percentCursor: Int,
    peopleInput: String,
    peopleCursor: Int,
    activeField: TipField,
    onSelectField: (TipField) -> Unit,
    onSetFieldAndCursor: (TipField, Int) -> Unit,
    onPasteTip: (TipField, String, Int, Int) -> Unit,
    onSelectPreset: (Int) -> Unit
) {
    val bill = ConverterLogic.parseUserInput(billInput) ?: 0.0
    val percent = ConverterLogic.parseUserInput(percentInput) ?: 0.0
    val people = (ConverterLogic.parseUserInput(peopleInput) ?: 1.0).toInt().coerceAtLeast(1)

    val tipAmount = bill * (percent / 100.0)
    val totalAmount = bill + tipAmount
    val perPerson = totalAmount / people

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            TipInputRow(
                label = "Сумма счёта",
                rawValue = billInput,
                rawCursor = billCursor,
                suffix = "₽",
                isActive = activeField == TipField.BILL,
                onFocus = { onSelectField(TipField.BILL) },
                onCursorTapped = { offset -> onSetFieldAndCursor(TipField.BILL, offset) },
                onPaste = { text, s, e -> onPasteTip(TipField.BILL, text, s, e) }
            )
            TipInputRow(
                label = "Чаевые",
                rawValue = percentInput,
                rawCursor = percentCursor,
                suffix = "%",
                isActive = activeField == TipField.PERCENT,
                onFocus = { onSelectField(TipField.PERCENT) },
                onCursorTapped = { offset -> onSetFieldAndCursor(TipField.PERCENT, offset) },
                onPaste = { text, s, e -> onPasteTip(TipField.PERCENT, text, s, e) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 10, 15, 20).forEach { p ->
                    val isPicked = percentInput == p.toString()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isPicked) AccentGreenTint else SurfaceWhite)
                            .clickable { onSelectPreset(p) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$p%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isPicked) AccentGreenPressedText else TextSecondary
                        )
                    }
                }
            }

            TipInputRow(
                label = "Количество человек",
                rawValue = peopleInput,
                rawCursor = peopleCursor,
                suffix = "чел.",
                isActive = activeField == TipField.PEOPLE,
                onFocus = { onSelectField(TipField.PEOPLE) },
                onCursorTapped = { offset -> onSetFieldAndCursor(TipField.PEOPLE, offset) },
                onPaste = { text, s, e -> onPasteTip(TipField.PEOPLE, text, s, e) }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceWhite)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val tipFormatted = MathEvaluator.formatNumber(tipAmount, 2)
            val totalFormatted = MathEvaluator.formatNumber(totalAmount, 2)
            TipResultRow("Сумма чаевых", "$tipFormatted ₽", copyValue = tipFormatted, highlight = false)
            TipResultRow("Итого к оплате", "$totalFormatted ₽", copyValue = totalFormatted, highlight = true)
            if (people > 1) {
                val perPersonFormatted = MathEvaluator.formatNumber(perPerson, 2)
                TipResultRow("С каждого", "$perPersonFormatted ₽", copyValue = perPersonFormatted, highlight = false)
            }
        }
    }
}

@Composable
private fun TipInputRow(
    label: String,
    rawValue: String,
    rawCursor: Int,
    suffix: String,
    isActive: Boolean,
    onFocus: () -> Unit,
    onCursorTapped: (Int) -> Unit,
    onPaste: (String, Int, Int) -> Unit
) {
    val mapping = remember(rawValue) { MathEvaluator.formatExpressionWithMapping(rawValue) }
    val displayText = mapping.displayText

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActive) AccentGreenTint else SurfaceWhite)
            .clickable { onFocus() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = TextSecondary,
            modifier = Modifier.padding(end = 10.dp)
        )
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditableNumberText(
                displayText = displayText,
                animateChars = isActive,
                compactHandles = true,
                placeholderText = "0",
                cursorDisplayIndex = mapping.toDisplayOffset(rawCursor),
                showCursor = isActive,
                cursorColorProvider = { AccentGreen },
                copyText = displayText,
                maxFontSizeSp = 19.5f,
                minFontSizeSp = 14f,
                fontWeight = FontWeight.Medium,
                textColor = if (isActive) AccentGreen else TextPrimary,
                onCursorTapped = { dispOffset ->
                    onCursorTapped(mapping.toRawOffset(dispOffset))
                },
                onPaste = { pasted, dispRange ->
                    if (dispRange != null && !dispRange.collapsed) {
                        onPaste(pasted, mapping.toRawOffset(dispRange.min), mapping.toRawOffset(dispRange.max))
                    } else {
                        onPaste(pasted, -1, -1)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(text = suffix, fontSize = 13.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun TipResultRow(
    label: String,
    amount: String,
    copyValue: String,
    highlight: Boolean
) {
    val view = LocalView.current
    val clipboardController = LocalClipboardPopupController.current
    val latestCopy by rememberUpdatedState(copyValue)
    var rowBounds by remember { mutableStateOf(Rect.Zero) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { rowBounds = it.boundsInRoot() }
            .clip(RoundedCornerShape(8.dp))
            .pointerInput(label) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pid = down.id
                    val start = down.position
                    var moved = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == pid } ?: break
                        if (ch.isConsumed) {
                            moved = true
                            break
                        }
                        if (!ch.pressed) break
                        if (hypot(ch.position.x - start.x, ch.position.y - start.y) > 14.dp.toPx()) {
                            moved = true
                            break
                        }
                    }
                    if (!moved && clipboardController != null) {
                        if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        clipboardController.show(
                            copyText = latestCopy,
                            anchorBoundsInRoot = rowBounds,
                            onPaste = null
                        )
                    }
                }
            }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = if (highlight) TextPrimary else TextSecondary,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = amount,
            fontSize = if (highlight) 18.sp else 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) AccentGreen else TextPrimary
        )
    }
}

@Composable
private fun ConverterKeypad(
    isNegativeAllowed: Boolean,
    onKey: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier,
        content = {
            listOf("7", "8", "9").forEach { d ->
                AnimatedCalcButton(text = d, fontSize = 30.5.sp, glowStyle = ButtonGlowStyle.GREEN, onClick = { onKey(d) })
            }
            AnimatedCalcButton(
                text = "C",
                fontSize = 30.5.sp,
                contentColor = AccentRed,
                glowStyle = ButtonGlowStyle.RED,
                tooltipText = "Очистить поле",
                onClick = { onKey("C") }
            )
            listOf("4", "5", "6").forEach { d ->
                AnimatedCalcButton(text = d, fontSize = 30.5.sp, glowStyle = ButtonGlowStyle.GREEN, onClick = { onKey(d) })
            }
            AnimatedCalcButton(
                contentColor = AccentRed,
                glowStyle = ButtonGlowStyle.RED,
                tooltipText = "Удалить символ",
                onClick = { onKey("BS") },
                customContent = { tint -> BackspaceKeyIcon(color = tint, modifier = Modifier.size(30.5.dp)) }
            )
            listOf("1", "2", "3").forEach { d ->
                AnimatedCalcButton(text = d, fontSize = 30.5.sp, glowStyle = ButtonGlowStyle.GREEN, onClick = { onKey(d) })
            }
            AnimatedCalcButton(
                backgroundColor = ConverterOrange,
                contentColor = PureWhite,
                glowStyle = ButtonGlowStyle.ORANGE,
                tooltipText = "Верхнее поле",
                onClick = onMoveUp,
                customContent = { tint -> ArrowDirectionIcon(isUp = true, color = tint, modifier = Modifier.size(29.5.dp)) }
            )
            AnimatedCalcButton(
                text = "+/−",
                fontSize = 23.6.sp,
                contentColor = if (isNegativeAllowed) TextPrimary else TextMuted,
                glowStyle = ButtonGlowStyle.GREEN,
                tooltipText = if (isNegativeAllowed) "Смена знака" else "Смена знака (только для Температуры)",
                onClick = { onKey("+/-") }
            )
            AnimatedCalcButton(text = "0", fontSize = 30.5.sp, glowStyle = ButtonGlowStyle.GREEN, onClick = { onKey("0") })
            AnimatedCalcButton(text = ",", fontSize = 30.5.sp, glowStyle = ButtonGlowStyle.GREEN, onClick = { onKey(",") })
            AnimatedCalcButton(
                backgroundColor = ConverterOrange,
                contentColor = PureWhite,
                glowStyle = ButtonGlowStyle.ORANGE,
                tooltipText = "Нижнее поле",
                onClick = onMoveDown,
                customContent = { tint -> ArrowDirectionIcon(isUp = false, color = tint, modifier = Modifier.size(29.5.dp)) }
            )
        }
    ) { measurables, constraints ->
        val cols = 4
        val rows = 4
        val colGapPx = 10.dp.roundToPx()
        val rowGapPx = 11.dp.roundToPx()
        val cellW = (constraints.maxWidth - colGapPx * (cols - 1)) / cols
        val circlePx = min(cellW, 72.dp.roundToPx())
        val totalH = circlePx * rows + rowGapPx * (rows - 1)

        val childC = Constraints.fixed(circlePx, circlePx)
        val placeables = measurables.map { it.measure(childC) }

        layout(constraints.maxWidth, totalH) {
            placeables.forEachIndexed { idx, p ->
                val r = idx / cols
                val c = idx % cols
                val x = c * (cellW + colGapPx) + (cellW - circlePx) / 2
                val y = r * (circlePx + rowGapPx)
                p.placeRelative(x, y)
            }
        }
    }
}

@Composable
private fun ConverterToolsTabButton(
    tooltipText: String,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val tooltipController = LocalTooltipController.current
    val latestOnClick by rememberUpdatedState(onClick)
    val latestTip by rememberUpdatedState(tooltipText)
    var boundsInRoot by remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics {
                role = Role.Button
                contentDescription = tooltipText
                semanticsClick { latestOnClick(); true }
            }
            .onGloballyPositioned { boundsInRoot = it.boundsInRoot() }
            .clip(CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pid = down.id
                    var longPressed = false
                    var cancelled = false
                    val slop = 16.dp.toPx()

                    val lpJob = if (tooltipController != null) {
                        scope.launch {
                            delay(380L)
                            longPressed = true
                            if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            tooltipController.show(latestTip, boundsInRoot)
                        }
                    } else null

                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == pid } ?: break
                        if (ch.isConsumed) {
                            cancelled = true
                            break
                        }
                        if (!ch.pressed) break
                        val p = ch.position
                        if (p.x < -slop || p.y < -slop || p.x > size.width + slop || p.y > size.height + slop) {
                            cancelled = true
                            break
                        }
                    }

                    lpJob?.cancel()
                    if (longPressed) {
                        tooltipController?.onFingerReleased()
                    } else if (!cancelled) {
                        latestOnClick()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        ToolsCatalogGridIcon(color = TextPrimary, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ConverterCategoryTabPill(
    title: String,
    selected: Boolean,
    isFavorite: Boolean,
    pillBg: Color,
    onClick: () -> Unit,
    onToggleFavorite: () -> Boolean
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val clipboardController = LocalClipboardPopupController.current
    var menuExpanded by remember { mutableStateOf(false) }

    val latestOnClick by rememberUpdatedState(onClick)
    val latestToggleFav by rememberUpdatedState(onToggleFavorite)

    Box {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(pillBg)
                .pointerInput(title) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        val pid = down.id
                        val downPos = down.position
                        val slop = 14.dp.toPx()
                        var longPressed = false
                        var moved = false

                        val lpJob = scope.launch {
                            delay(340L)
                            longPressed = true
                            if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            menuExpanded = true
                        }

                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == pid } ?: break
                            if (ch.isConsumed) {
                                moved = true
                                break
                            }
                            if (!ch.pressed) break
                            if (hypot(ch.position.x - downPos.x, ch.position.y - downPos.y) > slop) {
                                moved = true
                                break
                            }
                        }

                        lpJob.cancel()
                        if (!longPressed && !moved) {
                            latestOnClick()
                        }
                    }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) TextPrimary else TextSecondary
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(16.dp)
        ) {
            DropdownMenuItem(
                leadingIcon = {
                    if (isFavorite) {
                        StarFilledIcon(color = Color(0xFFF0B418), modifier = Modifier.size(18.dp))
                    } else {
                        StarOutlineIcon(color = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                },
                text = {
                    Text(
                        text = if (isFavorite) "Убрать из избранного" else "Добавить в избранное",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isFavorite) AccentRed else TextPrimary
                    )
                },
                onClick = {
                    menuExpanded = false
                    val added = latestToggleFav()
                    clipboardController?.showToast(
                        if (added) "Добавлено в избранное" else "Убрано из избранного"
                    )
                }
            )
        }
    }
}
