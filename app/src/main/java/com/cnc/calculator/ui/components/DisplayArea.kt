package com.cnc.calculator.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun DisplayArea(
    expression: String,
    expressionCursor: Int,
    previewResult: String,
    errorMessage: String?,
    limitNotice: String?,
    limitNoticeTick: Int,
    onClearLimitNotice: () -> Unit,
    onSetCursor: (Int) -> Unit,
    onPasteExpression: (String, Int, Int) -> Unit,
    justEvaluated: Boolean,
    evaluationTick: Int,
    scientificProgress: () -> Float,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val clipboardController = LocalClipboardPopupController.current

    val groupThousands = AppThemeState.thousandsSeparatorEnabled
    val mapping = remember(expression, groupThousands) {
        MathEvaluator.formatExpressionWithMapping(expression, groupDigits = groupThousands)
    }
    val displayText = mapping.displayText
    val cursorDisplayIndex = mapping.toDisplayOffset(expressionCursor)

    LaunchedEffect(limitNoticeTick) {
        if (limitNotice != null) {
            delay(1450)
            onClearLimitNotice()
        }
    }

    // Crisp pop animation on "="
    val evalPopScale = remember { Animatable(1f) }
    LaunchedEffect(evaluationTick) {
        if (evaluationTick > 0) {
            evalPopScale.snapTo(0.90f)
            evalPopScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 680f)
            )
        }
    }

    val cursorColorProvider = remember(scientificProgress) {
        { lerp(AccentGreen, AccentBlue, scientificProgress().coerceIn(0f, 1f)) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        // Floating 15-digit limit notice
        AnimatedVisibility(
            visible = limitNotice != null,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
        ) {
            Text(
                text = limitNotice ?: "",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = AccentRed,
                modifier = Modifier
                    .background(AccentRedTint, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.CenterEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Center
        ) {
            // Main Editable Expression Field with per-character spring entrance animation
            EditableNumberText(
                displayText = displayText,
                highlightOperators = !justEvaluated && AppThemeState.highlightOperatorsEnabled,
                animateChars = AppThemeState.charAnimationEnabled,
                suppressCharAnimation = justEvaluated,
                placeholderText = "0",
                cursorDisplayIndex = cursorDisplayIndex,
                showCursor = true,
                cursorColorProvider = cursorColorProvider,
                copyText = displayText,
                maxFontSizeSp = 42f,
                minFontSizeSp = 24f,
                fontWeight = FontWeight.Light,
                textColor = TextPrimary,
                placeholderColor = TextMuted,
                onCursorTapped = { dispOffset ->
                    onSetCursor(mapping.toRawOffset(dispOffset))
                },
                onPaste = { pasted, dispRange ->
                    if (dispRange != null && !dispRange.collapsed) {
                        onPasteExpression(
                            pasted,
                            mapping.toRawOffset(dispRange.min),
                            mapping.toRawOffset(dispRange.max)
                        )
                    } else {
                        onPasteExpression(pasted, -1, -1)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = evalPopScale.value
                        scaleX = s
                        scaleY = s
                    }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Instant Live Preview Result (tap to copy)
            val liveText = errorMessage ?: previewResult
            val latestPreview by rememberUpdatedState(previewResult)
            var previewBounds by remember { mutableStateOf(Rect.Zero) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .onGloballyPositioned { previewBounds = it.boundsInRoot() }
                    .pointerInput(Unit) {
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
                            if (!moved && latestPreview.isNotEmpty() && clipboardController != null) {
                                if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                clipboardController.show(
                                    copyText = latestPreview,
                                    anchorBoundsInRoot = previewBounds,
                                    onPaste = null
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.CenterEnd
            ) {
                if (liveText.isNotEmpty()) {
                    val isError = errorMessage != null
                    Text(
                        text = liveText,
                        fontSize = if (isError) 17.sp else 24.sp,
                        fontWeight = FontWeight.Normal,
                        color = if (isError) AccentRed else TextSecondary,
                        textAlign = TextAlign.End,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
