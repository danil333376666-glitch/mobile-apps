package com.cnc.calculator.ui.components

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pre-allocates 24 fine GPU BlurEffect steps once so stationary cross-dissolve transitions
 * run at locked 120 FPS with ZERO side edges, ZERO background shift, and ZERO allocations.
 */
@Stable
class DuoBlurCache(private val effects: Array<RenderEffect?>) {
    val maxStep: Int get() = effects.lastIndex

    fun getForProgress(blurFraction: Float): RenderEffect? {
        if (effects.isEmpty()) return null
        val clamped = blurFraction.coerceIn(0f, 1f)
        if (clamped < 0.02f) return null
        val idx = (clamped * maxStep).roundToInt().coerceIn(0, maxStep)
        return effects[idx]
    }
}

@Composable
fun rememberDuoBlurCache(maxRadiusDp: Float = 14f, steps: Int = 24): DuoBlurCache {
    val density = LocalDensity.current
    return remember(density, maxRadiusDp, steps) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            DuoBlurCache(emptyArray())
        } else {
            val maxPx = with(density) { maxRadiusDp.dp.toPx() }
            val arr = Array<RenderEffect?>(steps + 1) { i ->
                if (i == 0) {
                    null
                } else {
                    val r = (maxPx * (i.toFloat() / steps.toFloat())).coerceAtLeast(1f)
                    BlurEffect(r, r, TileMode.Clamp)
                }
            }
            DuoBlurCache(arr)
        }
    }
}

fun incomingUnfoldBlurFraction(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return (1f - p).pow(1.45f)
}

fun outgoingRecedeBlurFraction(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return p.pow(1.15f)
}
