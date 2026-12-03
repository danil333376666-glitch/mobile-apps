package com.cnc.calculator.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.ui.theme.TooltipBg
import com.cnc.calculator.ui.theme.TooltipBorder
import com.cnc.calculator.ui.theme.AppThemeState
import com.cnc.calculator.ui.theme.TooltipText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
data class ActiveTooltip(
    val text: String,
    val anchorBoundsInRoot: Rect
)

@Stable
class TooltipController(private val scope: CoroutineScope) {
    var activeTooltip by mutableStateOf<ActiveTooltip?>(null)
        private set

    var isFingerHolding by mutableStateOf(false)
        private set

    private var dismissJob: Job? = null

    fun show(text: String, anchorBounds: Rect) {
        if (!AppThemeState.tooltipsEnabled) return
        dismissJob?.cancel()
        isFingerHolding = true
        activeTooltip = ActiveTooltip(text = text, anchorBoundsInRoot = anchorBounds)
    }

    fun onFingerReleased() {
        if (!isFingerHolding) return
        isFingerHolding = false
        if (activeTooltip == null) return
        dismissJob?.cancel()
        dismissJob = scope.launch {
            delay(3000L)
            activeTooltip = null
        }
    }

    fun dismissIfReleased() {
        if (!isFingerHolding && activeTooltip != null) {
            dismissJob?.cancel()
            activeTooltip = null
        }
    }

    fun dismissImmediately() {
        dismissJob?.cancel()
        isFingerHolding = false
        activeTooltip = null
    }
}

val LocalTooltipController = compositionLocalOf<TooltipController?> { null }

@Composable
fun TooltipOverlay(
    controller: TooltipController,
    modifier: Modifier = Modifier
) {
    val tooltip = controller.activeTooltip
    var displayed by remember { mutableStateOf<ActiveTooltip?>(null) }
    val animProgress = remember { Animatable(0f) }

    LaunchedEffect(tooltip) {
        if (tooltip != null) {
            displayed = tooltip
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 620f
                )
            )
        } else if (displayed != null) {
            animProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150)
            )
            displayed = null
        }
    }

    val current = displayed ?: return
    val density = LocalDensity.current
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
    ) {
        val anchor = current.anchorBoundsInRoot
        val marginPx = with(density) { 12.dp.toPx() }
        val gapPx = with(density) { 10.dp.toPx() }
        val arrowW = with(density) { 13.dp.toPx() }
        val arrowH = with(density) { 6.5.dp.toPx() }
        val topSafePx = with(density) { 86.dp.toPx() }
        val arrowPadPx = with(density) { 16.dp.toPx() }

        val isMeasured = bubbleSize.width > 0 && bubbleSize.height > 0 && containerSize.width > 0
        val showBelow = anchor.top - bubbleSize.height - gapPx < topSafePx
        val rawX = anchor.center.x - bubbleSize.width / 2f
        val maxX = (containerSize.width - bubbleSize.width - marginPx).coerceAtLeast(marginPx)
        val bubbleX = rawX.coerceIn(marginPx, maxX)
        val bubbleY = if (showBelow) {
            anchor.bottom + gapPx
        } else {
            anchor.top - bubbleSize.height - gapPx
        }

        val arrowCenterX = if (bubbleSize.width <= 0) {
            arrowPadPx
        } else {
            val safeMin = arrowPadPx.coerceAtMost(bubbleSize.width / 2f)
            val safeMax = (bubbleSize.width - safeMin).coerceAtLeast(safeMin)
            (anchor.center.x - bubbleX).coerceIn(safeMin, safeMax)
        }

        val pillShape = RoundedCornerShape(14.dp)

        Box(
            modifier = Modifier
                .offset { IntOffset(bubbleX.roundToInt(), bubbleY.roundToInt()) }
                .onSizeChanged { bubbleSize = it }
                .graphicsLayer {
                    val p = animProgress.value
                    alpha = if (isMeasured) p.coerceIn(0f, 1f) else 0f
                    val s = 0.86f + 0.14f * p
                    scaleX = s
                    scaleY = s
                    translationY = (1f - p) * (if (showBelow) -10f else 10f)
                    transformOrigin = TransformOrigin(
                        pivotFractionX = if (bubbleSize.width > 0) (arrowCenterX / bubbleSize.width).coerceIn(0.1f, 0.9f) else 0.5f,
                        pivotFractionY = if (showBelow) 0f else 1f
                    )
                }
        ) {
            Column {
                if (showBelow) {
                    Canvas(
                        modifier = Modifier
                            .width(with(density) { bubbleSize.width.coerceAtLeast(40).toDp() })
                            .height(7.dp)
                    ) {
                        val cx = arrowCenterX.coerceIn(arrowW / 2f, (size.width - arrowW / 2f).coerceAtLeast(arrowW / 2f))
                        val overlap = 1.5.dp.toPx()
                        val path = Path().apply {
                            moveTo(cx - arrowW / 2f, size.height + overlap)
                            lineTo(cx, size.height - arrowH)
                            lineTo(cx + arrowW / 2f, size.height + overlap)
                            close()
                        }
                        drawPath(path = path, color = TooltipBg)
                        val strokeW = 1.dp.toPx()
                        drawLine(
                            color = TooltipBorder,
                            start = Offset(cx - arrowW / 2f, size.height),
                            end = Offset(cx, size.height - arrowH),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = TooltipBorder,
                            start = Offset(cx, size.height - arrowH),
                            end = Offset(cx + arrowW / 2f, size.height),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .shadow(
                            elevation = 10.dp,
                            shape = pillShape,
                            ambientColor = Color.Black.copy(alpha = 0.14f),
                            spotColor = Color.Black.copy(alpha = 0.18f)
                        )
                        .background(TooltipBg, pillShape)
                        .border(width = 1.dp, color = TooltipBorder, shape = pillShape)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = current.text,
                        color = TooltipText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2
                    )
                }

                if (!showBelow) {
                    Canvas(
                        modifier = Modifier
                            .width(with(density) { bubbleSize.width.coerceAtLeast(40).toDp() })
                            .height(7.dp)
                    ) {
                        val cx = arrowCenterX.coerceIn(arrowW / 2f, (size.width - arrowW / 2f).coerceAtLeast(arrowW / 2f))
                        val overlap = 1.5.dp.toPx()
                        val path = Path().apply {
                            moveTo(cx - arrowW / 2f, -overlap)
                            lineTo(cx, arrowH)
                            lineTo(cx + arrowW / 2f, -overlap)
                            close()
                        }
                        drawPath(path = path, color = TooltipBg)
                        val strokeW = 1.dp.toPx()
                        drawLine(
                            color = TooltipBorder,
                            start = Offset(cx - arrowW / 2f, 0f),
                            end = Offset(cx, arrowH),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = TooltipBorder,
                            start = Offset(cx, arrowH),
                            end = Offset(cx + arrowW / 2f, 0f),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}
