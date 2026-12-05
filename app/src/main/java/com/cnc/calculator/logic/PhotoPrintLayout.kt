package com.cnc.calculator.logic

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal const val PRINT_DPI = 300

internal data class PrintSize(val widthMm: Int, val heightMm: Int) {
    val widthPx get() = (widthMm * PRINT_DPI / 25.4).roundToInt()
    val heightPx get() = (heightMm * PRINT_DPI / 25.4).roundToInt()
    val label get() = "${widthMm}×${heightMm} мм"
}

internal data class PrintPlacement(val left: Float, val top: Float, val width: Float, val height: Float)

internal fun printPlacement(
    photoWidth: Float,
    photoHeight: Float,
    paperWidth: Float,
    paperHeight: Float,
    fill: Boolean,
    horizontalFocus: Float,
    verticalFocus: Float
): PrintPlacement {
    val widthScale = paperWidth / photoWidth
    val heightScale = paperHeight / photoHeight
    val scale = if (fill) max(widthScale, heightScale) else min(widthScale, heightScale)
    val drawnWidth = photoWidth * scale
    val drawnHeight = photoHeight * scale
    return PrintPlacement(
        (paperWidth - drawnWidth) * if (fill) horizontalFocus else 0.5f,
        (paperHeight - drawnHeight) * if (fill) verticalFocus else 0.5f,
        drawnWidth,
        drawnHeight
    )
}
