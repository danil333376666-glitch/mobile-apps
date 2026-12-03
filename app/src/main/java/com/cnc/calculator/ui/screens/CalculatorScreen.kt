package com.cnc.calculator.ui.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick as semanticsClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp as floatLerp
import com.cnc.calculator.model.ButtonGlowStyle
import com.cnc.calculator.model.HistoryItem
import com.cnc.calculator.ui.components.*
import com.cnc.calculator.ui.theme.*
import com.cnc.calculator.viewmodel.CalculatorUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CalculatorScreen(
    uiState: CalculatorUiState,
    historyProgress: () -> Float,
    scientificProgress: () -> Float,
    blurCache: DuoBlurCache,
    isPanelsWarm: Boolean,
    onToggleHistory: () -> Unit,
    onOpenConverter: () -> Unit,
    onToggleScientific: () -> Unit,
    onToggleSecond: () -> Unit,
    onToggleAngle: () -> Unit,
    onClearLimitNotice: () -> Unit,
    onSetCursor: (Int) -> Unit,
    onPasteExpression: (String, Int, Int) -> Unit,
    onDigit: (String) -> Unit,
    onDecimalComma: () -> Unit,
    onOperator: (String) -> Unit,
    onParentheses: () -> Unit,
    onToggleSign: () -> Unit,
    onScientificFunction: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit,
    onEquals: () -> Unit,
    onHistoryItemClick: (HistoryItem) -> Unit,
    onClearHistory: () -> Unit
) {
    val isHistoryIconActive by remember { derivedStateOf { historyProgress() > 0.5f } }
    val isSciIconActive by remember { derivedStateOf { scientificProgress() > 0.5f } }

    // GPU text scaling during sci transition (zero recompositions)
    val buttonContentScale = remember(scientificProgress) {
        { floatLerp(1f, 0.78f, scientificProgress().coerceIn(0f, 1f)) }
    }

    // Dynamic Green -> Blue color providers for "=" button (read in draw phase -> 0 recompositions)
    val eqBgProvider = remember(scientificProgress) {
        { lerp(AccentGreen, AccentBlue, scientificProgress().coerceIn(0f, 1f)) }
    }
    val eqPressedBgProvider = remember(scientificProgress) {
        { lerp(AccentGreenPressedBg, AccentBluePressedBg, scientificProgress().coerceIn(0f, 1f)) }
    }
    val eqGlowProvider = remember(scientificProgress) {
        { lerp(AccentGreenGlow, AccentBlueGlow, scientificProgress().coerceIn(0f, 1f)) }
    }

    val screenHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
    val keypadHeight = minOf(408.dp, screenHeight * 0.62f)
    val scientificHeight = keypadHeight * (170f / 408f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        // Top Action Bar (with long-press tooltips!)
        TopActionBar(
            isHistoryVisible = isHistoryIconActive,
            isScientificMode = isSciIconActive,
            onToggleHistory = onToggleHistory,
            onOpenConverter = onOpenConverter,
            onToggleScientific = onToggleScientific
        )

        // Display Area
        DisplayArea(
            expression = uiState.expression,
            expressionCursor = uiState.expressionCursor,
            previewResult = uiState.previewResult,
            errorMessage = uiState.errorMessage,
            limitNotice = uiState.limitNotice,
            limitNoticeTick = uiState.limitNoticeTick,
            onClearLimitNotice = onClearLimitNotice,
            onSetCursor = onSetCursor,
            onPasteExpression = onPasteExpression,
            justEvaluated = uiState.justEvaluated,
            evaluationTick = uiState.evaluationTick,
            scientificProgress = scientificProgress,
            modifier = Modifier.weight(1f)
        )

        // Generous vertical breathing space so upper button glow halos are NEVER cut off at the top!
        Spacer(modifier = Modifier.height(14.dp))

        // FIXED-TOP KEYPAD ZONE (408dp total — NO clipToBounds on buttons!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(keypadHeight)
        ) {
            // 1) Engineering 4-row keypad at the EXACT TOP with transparent RenderNode bleed
            //    so BlurEffect(TileMode.Clamp) NEVER clips or draws a horizontal stripe across top buttons!
            if (isPanelsWarm) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(scientificHeight)
                        .align(Alignment.TopCenter)
                        .layout { measurable, constraints ->
                            val padH = 14.dp.roundToPx()
                            val padV = 22.dp.roundToPx()
                            val placeable = measurable.measure(
                                Constraints.fixed(
                                    constraints.maxWidth + padH * 2,
                                    constraints.maxHeight + padV * 2
                                )
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(-padH, -padV)
                            }
                        }
                        .graphicsLayer {
                            clip = false
                            val sciP = scientificProgress().coerceIn(0f, 1f)
                            val histP = historyProgress().coerceIn(0f, 1f)
                            val vis = ((sciP - 0.08f) / 0.92f).coerceIn(0f, 1f) * (1f - histP)
                            alpha = vis
                            if (vis <= 0.005f) {
                                translationY = -10000f
                                renderEffect = null
                            } else {
                                scaleX = 1f
                                scaleY = 1f
                                translationY = 0f
                                renderEffect = if (sciP < 0.99f) {
                                    blurCache.getForProgress(incomingUnfoldBlurFraction(sciP))
                                } else null
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 22.dp)
                ) {
                    ScientificKeypad(
                        isRadians = uiState.isRadians,
                        isSecondFunction = uiState.isSecondFunction,
                        isInteractive = { scientificProgress() > 0.35f && historyProgress() < 0.25f },
                        rowHeight = (scientificHeight - 18.dp) / 4,
                        rowSpacing = 6.dp,
                        onToggleSecond = onToggleSecond,
                        onToggleAngle = onToggleAngle,
                        onFunction = onScientificFunction,
                        onToggleSign = onToggleSign
                    )
                }
            }

            // 2) Standard 5-row keypad + Sliding History Panel
            AdaptiveMainKeypadContainer(
                scientificProgress = scientificProgress,
                modifier = Modifier.fillMaxSize()
            ) {
                // Slot 0: Left 3 columns (NO clipToBounds here -> top row glow on C / BS / % is NEVER clipped!)
                Box(modifier = Modifier.fillMaxSize()) {
                    // Underlying 3x5 Number Grid
                    AdaptiveButtonGrid(
                        columns = 3,
                        rows = 5,
                        scientificProgress = scientificProgress,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                clip = false
                                val histP = historyProgress().coerceIn(0f, 1f)
                                alpha = (1f - histP * 1.15f).coerceIn(0f, 1f)
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                                renderEffect = if (histP in 0.01f..0.98f) {
                                    blurCache.getForProgress(outgoingRecedeBlurFraction(histP) * 0.85f)
                                } else null
                            }
                    ) {
                        val canTapNum = { historyProgress() < 0.35f }
                        // Row 1 (+7% fonts: 28 -> 30sp, Backspace 27 -> 29dp; tooltips enabled on C, BS, %)
                        AnimatedCalcButton(
                            text = "C",
                            fontSize = 31.5.sp,
                            contentColor = AccentRed,
                            glowStyle = ButtonGlowStyle.RED,
                            tooltipText = "Очистить всё",
                            contentScaleProvider = buttonContentScale,
                            onClick = { if (canTapNum()) onClear() }
                        )
                        AnimatedCalcButton(
                            contentColor = AccentRed,
                            glowStyle = ButtonGlowStyle.RED,
                            tooltipText = "Удалить символ",
                            contentScaleProvider = buttonContentScale,
                            onClick = { if (canTapNum()) onBackspace() },
                            customContent = { tint ->
                                BackspaceKeyIcon(color = tint, modifier = Modifier.size(30.5.dp))
                            }
                        )
                        AnimatedCalcButton(
                            text = "%",
                            fontSize = 31.5.sp,
                            glowStyle = ButtonGlowStyle.GREEN,
                            tooltipText = "Процент",
                            contentScaleProvider = buttonContentScale,
                            onClick = { if (canTapNum()) onOperator("%") }
                        )
                        // Rows 2..4: Digits 0-9 (NO tooltips per request, +7% font -> 30sp)
                        listOf("7", "8", "9", "4", "5", "6", "1", "2", "3").forEach { d ->
                            AnimatedCalcButton(
                                text = d,
                                fontSize = 31.5.sp,
                                glowStyle = ButtonGlowStyle.GREEN,
                                tooltipText = null,
                                contentScaleProvider = buttonContentScale,
                                onClick = { if (canTapNum()) onDigit(d) }
                            )
                        }
                        // Row 5: (), 0, , (NO tooltips per request, +7% fonts)
                        AnimatedCalcButton(
                            text = "( )",
                            fontSize = 24.7.sp,
                            glowStyle = ButtonGlowStyle.GREEN,
                            tooltipText = null,
                            contentScaleProvider = buttonContentScale,
                            onClick = { if (canTapNum()) onParentheses() }
                        )
                        AnimatedCalcButton(
                            text = "0",
                            fontSize = 31.5.sp,
                            glowStyle = ButtonGlowStyle.GREEN,
                            tooltipText = null,
                            contentScaleProvider = buttonContentScale,
                            onClick = { if (canTapNum()) onDigit("0") }
                        )
                        AnimatedCalcButton(
                            text = ",",
                            fontSize = 31.5.sp,
                            glowStyle = ButtonGlowStyle.GREEN,
                            tooltipText = null,
                            contentScaleProvider = buttonContentScale,
                            onClick = { if (canTapNum()) onDecimalComma() }
                        )
                    }

                    // Sliding History Panel: clips ONLY itself horizontally so buttons underneath never get clipped
                    if (isPanelsWarm) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    if (historyProgress() > 0.005f) {
                                        clipRect(
                                            left = 0f,
                                            top = -16.dp.toPx(),
                                            right = size.width,
                                            bottom = size.height + 16.dp.toPx()
                                        ) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val histP = historyProgress().coerceIn(0f, 1f)
                                        scaleX = 1f
                                        scaleY = 1f
                                        if (histP <= 0.005f) {
                                            alpha = 0f
                                            translationX = -10000f
                                            renderEffect = null
                                        } else {
                                            translationX = 0f
                                            alpha = ((histP - 0.10f) / 0.90f).coerceIn(0f, 1f)
                                            renderEffect = if (histP < 0.99f) {
                                                blurCache.getForProgress(incomingUnfoldBlurFraction(histP))
                                            } else null
                                        }
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {}
                                        )
                                ) {
                                    HistoryPanel(
                                        history = uiState.history,
                                        selectedId = uiState.selectedHistoryId,
                                        onItemClick = { if (historyProgress() > 0.35f) onHistoryItemClick(it) },
                                        onClearHistory = { if (historyProgress() > 0.35f) onClearHistory() }
                                    )
                                    // Clean edge-free blur transition
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .graphicsLayer {
                                            alpha = ((historyProgress() - 0.78f) / 0.22f).coerceIn(0f, 1f)
                                        }
                                        .background(DividerLight)
                                )
                            }
                        }
                    }
                }

                // Slot 1: Right Operator Column (+7% fonts: 30 -> 32sp, "=" 32 -> 34.2sp; tooltips on ALL)
                AdaptiveButtonGrid(
                    columns = 1,
                    rows = 5,
                    scientificProgress = scientificProgress,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val opDefs = listOf(
                        "÷" to "Деление",
                        "×" to "Умножение",
                        "−" to "Вычитание",
                        "+" to "Сложение"
                    )
                    opDefs.forEach { (op, tip) ->
                        AnimatedCalcButton(
                            text = op,
                            fontSize = 33.6.sp,
                            backgroundColor = OperatorButtonBg,
                            contentColor = TextPrimary,
                            glowStyle = ButtonGlowStyle.GREEN,
                            tooltipText = tip,
                            contentScaleProvider = buttonContentScale,
                            onClick = { onOperator(op) }
                        )
                    }

                    // "=" morphs smoothly from Green (Standard) to Blue (Engineering)!
                    AnimatedCalcButton(
                        text = "=",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Medium,
                        backgroundColor = AccentGreen,
                        contentColor = PureWhite,
                        glowStyle = ButtonGlowStyle.PRIMARY_GREEN,
                        tooltipText = "Вычислить результат",
                        backgroundColorProvider = eqBgProvider,
                        pressedBackgroundColorProvider = eqPressedBgProvider,
                        glowColorProvider = eqGlowProvider,
                        contentScaleProvider = buttonContentScale,
                        onClick = onEquals
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun AdaptiveMainKeypadContainer(
    scientificProgress: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val sciP = scientificProgress().coerceIn(0f, 1f)
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight
        val colGapPx = 10.dp.roundToPx()
        val cellW = (totalW - colGapPx * 3) / 4

        val leftW = cellW * 3 + colGapPx * 2
        val rightW = totalW - leftW - colGapPx

        val sciOffsetTopPx = (totalH * (170f / 408f)).roundToInt() + 8.dp.roundToPx()
        val stdHeight = floatLerp(totalH.toFloat(), (totalH - sciOffsetTopPx).coerceAtLeast(0).toFloat(), sciP).roundToInt()
        val topY = totalH - stdHeight

        val leftPlaceable = measurables[0].measure(Constraints.fixed(leftW, stdHeight))
        val rightPlaceable = measurables[1].measure(Constraints.fixed(rightW, stdHeight))

        layout(totalW, totalH) {
            leftPlaceable.placeRelative(0, topY)
            rightPlaceable.placeRelative(leftW + colGapPx, topY)
        }
    }
}

@Composable
private fun AdaptiveButtonGrid(
    columns: Int,
    rows: Int,
    scientificProgress: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val sciP = scientificProgress().coerceIn(0f, 1f)
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight
        val colGapPx = 10.dp.roundToPx()
        val rowGapPx = floatLerp(12.dp.toPx(), 6.dp.toPx(), sciP).roundToInt()

        val cellW = if (columns > 1) (totalW - colGapPx * (columns - 1)) / columns else totalW
        val cellH = ((totalH - rowGapPx * (rows - 1)) / rows).coerceAtLeast(0)

        val maxCirclePx = 74.dp.roundToPx()
        val circleDiam = min(min(cellW, cellH), maxCirclePx)

        val btnW = floatLerp(circleDiam.toFloat(), cellW.toFloat(), sciP).roundToInt().coerceAtMost(cellW)
        val btnH = floatLerp(circleDiam.toFloat(), cellH.toFloat(), sciP).roundToInt().coerceAtMost(cellH)

        val childConstraints = Constraints.fixed(btnW, btnH)
        val placeables = measurables.map { it.measure(childConstraints) }

        layout(totalW, totalH) {
            placeables.forEachIndexed { idx, p ->
                val r = idx / columns
                val c = idx % columns
                val cellX = c * (cellW + colGapPx)
                val cellY = r * (cellH + rowGapPx)
                val x = cellX + (cellW - btnW) / 2
                val y = cellY + (cellH - btnH) / 2
                p.placeRelative(x, y)
            }
        }
    }
}

@Composable
private fun TopActionBar(
    isHistoryVisible: Boolean,
    isScientificMode: Boolean,
    onToggleHistory: () -> Unit,
    onOpenConverter: () -> Unit,
    onToggleScientific: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToolbarIconButton(
            tooltipText = if (isHistoryVisible) "Клавиатура" else "Журнал расчётов",
            onClick = onToggleHistory
        ) {
            AnimatedContent(
                targetState = isHistoryVisible,
                transitionSpec = {
                    (fadeIn(tween(140)) + scaleIn(tween(140), initialScale = 0.82f)) togetherWith
                        (fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.82f))
                },
                label = "history_icon_anim"
            ) { historyOpen ->
                if (historyOpen) {
                    CalculatorPadIcon(color = AccentBlue, modifier = Modifier.size(23.5.dp))
                } else {
                    HistoryClockIcon(color = TextPrimary, modifier = Modifier.size(24.dp))
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarIconButton(
                tooltipText = "Конвертация единиц",
                onClick = onOpenConverter
            ) {
                RulerConverterIcon(color = TextPrimary, modifier = Modifier.size(23.5.dp))
            }
            ToolbarIconButton(
                tooltipText = if (isScientificMode) "Обычный калькулятор" else "Инженерный калькулятор",
                onClick = onToggleScientific
            ) {
                ScientificModeIcon(
                    isScientificActive = isScientificMode,
                    color = if (isScientificMode) AccentBlue else TextPrimary,
                    modifier = Modifier.size(23.5.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolbarIconButton(
    tooltipText: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val tooltipController = LocalTooltipController.current
    val latestOnClick by rememberUpdatedState(onClick)
    val latestTip by rememberUpdatedState(tooltipText)
    var boundsInRoot by remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier = Modifier
            .semantics {
                role = Role.Button
                contentDescription = tooltipText
                semanticsClick { latestOnClick(); true }
            }
            .size(48.dp)
            .onGloballyPositioned { boundsInRoot = it.boundsInRoot() }
            .clip(CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pointerId = down.id
                    var longPressed = false
                    var cancelled = false

                    val lpJob = if (tooltipController != null) {
                        scope.launch {
                            delay(380L)
                            longPressed = true
                            if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            tooltipController.show(latestTip, boundsInRoot)
                        }
                    } else null

                    val slop = 16.dp.toPx()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (change.isConsumed) {
                            cancelled = true
                            break
                        }
                        if (!change.pressed) break
                        val p = change.position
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
        content()
    }
}
