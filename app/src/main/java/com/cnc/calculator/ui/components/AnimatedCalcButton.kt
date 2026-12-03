package com.cnc.calculator.ui.components

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick as semanticsClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp as floatLerp
import com.cnc.calculator.model.ButtonGlowStyle
import com.cnc.calculator.ui.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Ultra-fast calculator button with ZERO idle coroutines/LaunchedEffects at startup:
 * - Drives scale, radial glow, background & ring from 2 idle Animatables activated ONLY on touch.
 * - Supports dynamic color providers (e.g. smooth Green -> Blue morph on "=" in draw phase).
 * - Supports long-press tooltips that stay visible while held and auto-close 3s after release.
 */
@Composable
fun AnimatedCalcButton(
    modifier: Modifier = Modifier,
    text: String = "",
    fontSize: TextUnit = 30.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    backgroundColor: Color = SurfaceWhite,
    contentColor: Color = TextPrimary,
    glowStyle: ButtonGlowStyle = ButtonGlowStyle.GREEN,
    tooltipText: String? = null,
    backgroundColorProvider: (() -> Color)? = null,
    pressedBackgroundColorProvider: (() -> Color)? = null,
    glowColorProvider: (() -> Color)? = null,
    contentScaleProvider: (() -> Float)? = null,
    onClick: () -> Unit,
    customContent: (@Composable (Color) -> Unit)? = null
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val tooltipController = LocalTooltipController.current

    // Keep latest callbacks without restarting pointerInput
    val latestOnClick by rememberUpdatedState(onClick)
    val latestTooltip by rememberUpdatedState(tooltipText)

    // Idle Animatables: 0 coroutines running at cold startup!
    val pressAnim = remember { Animatable(0f) }
    val ringAnim = remember { Animatable(0f) }
    var isHighlighted by remember { mutableStateOf(false) }
    var boundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var activeAnimJob by remember { mutableStateOf<Job?>(null) }

    val defaultGlowColor = when (glowStyle) {
        ButtonGlowStyle.GREEN -> AccentGreenGlow
        ButtonGlowStyle.RED -> AccentRedGlow
        ButtonGlowStyle.PRIMARY_GREEN -> AccentGreenGlow
        ButtonGlowStyle.ORANGE -> ConverterOrangeGlow
    }

    val defaultPressedBg = when (glowStyle) {
        ButtonGlowStyle.GREEN -> AccentGreenTint
        ButtonGlowStyle.RED -> AccentRedTint
        ButtonGlowStyle.PRIMARY_GREEN -> AccentGreenPressedBg
        ButtonGlowStyle.ORANGE -> ConverterOrangePressedBg
    }

    val pressedTextColor = when (glowStyle) {
        ButtonGlowStyle.GREEN -> AccentGreenPressedText
        ButtonGlowStyle.RED -> AccentRedPressedText
        ButtonGlowStyle.PRIMARY_GREEN -> PureWhite
        ButtonGlowStyle.ORANGE -> PureWhite
    }

    val displayedContentColor = if (isHighlighted) pressedTextColor else contentColor

    Box(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                tooltipText?.let { contentDescription = it }
                semanticsClick { latestOnClick(); true }
            }
            .onGloballyPositioned { coords ->
                boundsInRoot = coords.boundsInRoot()
            }
            .graphicsLayer {
                val p = pressAnim.value
                val s = floatLerp(1f, 0.90f, p)
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                val p = pressAnim.value
                val baseBg = backgroundColorProvider?.invoke() ?: backgroundColor
                val activeBg = pressedBackgroundColorProvider?.invoke() ?: defaultPressedBg
                val glowColor = glowColorProvider?.invoke() ?: defaultGlowColor
                val bgNow = if (p <= 0.005f) baseBg else lerp(baseBg, activeBg, p.coerceIn(0f, 1f))

                val corner = CornerRadius(size.minDimension / 2f, size.minDimension / 2f)
                val center = Offset(size.width / 2f, size.height / 2f)

                // Soft lightweight ambient shadow
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.055f),
                    topLeft = Offset(0f, 2.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = corner
                )

                // Luminous radial glow halo on press
                if (p > 0.01f) {
                    val radius = size.maxDimension * 0.72f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.38f * p),
                                glowColor.copy(alpha = 0.15f * p),
                                Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }

                // Button body (true circle or smooth pill)
                drawRoundRect(
                    color = bgNow,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = corner
                )

                // Soft expanding ring ripple on tap
                val rp = ringAnim.value
                if (rp > 0.01f && rp < 0.99f) {
                    val r = size.minDimension * (0.16f + 0.36f * rp)
                    drawCircle(
                        color = glowColor.copy(alpha = (1f - rp) * 0.22f),
                        radius = r,
                        center = center
                    )
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pointerId = down.id

                    activeAnimJob?.cancel()
                    isHighlighted = true
                    val pressJob = scope.launch {
                        pressAnim.animateTo(1f, tween(durationMillis = 55, easing = FastOutSlowInEasing))
                    }
                    activeAnimJob = pressJob

                    var longPressed = false
                    var cancelled = false

                    val tip = latestTooltip
                    val longPressJob = if (tip != null && tooltipController != null) {
                        scope.launch {
                            delay(380L)
                            longPressed = true
                            if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            tooltipController.show(tip, boundsInRoot)
                        }
                    } else null

                    // Track pointer until lifted, moved outside, or consumed by global gesture
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                        if (change.isConsumed) {
                            cancelled = true
                            break
                        }

                        if (!change.pressed) {
                            break
                        }

                        // Cancel if finger slides well outside button bounds
                        val pos = change.position
                        val slop = 16.dp.toPx()
                        if (pos.x < -slop || pos.y < -slop || pos.x > size.width + slop || pos.y > size.height + slop) {
                            cancelled = true
                            break
                        }
                    }

                    longPressJob?.cancel()
                    pressJob.cancel()

                    if (longPressed) {
                        // Start the 3-second visibility countdown now that the finger is lifted!
                        tooltipController?.onFingerReleased()
                        isHighlighted = false
                        activeAnimJob = scope.launch {
                            pressAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    } else if (!cancelled) {
                        // Normal crisp tap
                        if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        latestOnClick()
                        activeAnimJob = scope.launch {
                            ringAnim.snapTo(0f)
                            launch {
                                ringAnim.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
                            }
                            // Brief latch so quick taps always show the green/red/blue glow cleanly
                            if (pressAnim.value < 0.85f) {
                                pressAnim.animateTo(1f, tween(45))
                            }
                            delay(85L)
                            isHighlighted = false
                            pressAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    } else {
                        // Cancelled by swipe gesture
                        isHighlighted = false
                        activeAnimJob = scope.launch {
                            pressAnim.animateTo(0f, tween(140))
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val cs = contentScaleProvider?.invoke() ?: 1f
                    scaleX = cs
                    scaleY = cs
                },
            contentAlignment = Alignment.Center
        ) {
            if (customContent != null) {
                customContent(displayedContentColor)
            } else {
                Text(
                    text = text,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    color = displayedContentColor,
                    maxLines = 1
                )
            }
        }
    }
}
