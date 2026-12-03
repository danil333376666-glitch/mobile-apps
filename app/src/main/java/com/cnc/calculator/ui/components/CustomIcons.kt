package com.cnc.calculator.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun HistoryClockIcon(
    color: Color,
    modifier: Modifier = Modifier.size(24.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.085f
        val r = size.minDimension * 0.38f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Open arc from ~-90 deg clockwise to ~225 deg
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        // Small counter-clockwise arrow head at top
        val arrowPath = Path().apply {
            moveTo(center.x - r * 0.35f, center.y - r * 1.15f)
            lineTo(center.x, center.y - r)
            lineTo(center.x - r * 0.22f, center.y - r * 0.65f)
        }
        drawPath(
            path = arrowPath,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Clock hands
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x, center.y - r * 0.48f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + r * 0.38f, center.y + r * 0.12f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun CalculatorPadIcon(
    color: Color,
    modifier: Modifier = Modifier.size(24.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        val left = size.width * 0.16f
        val top = size.height * 0.12f
        val w = size.width * 0.68f
        val h = size.height * 0.76f
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(size.minDimension * 0.14f),
            style = Stroke(width = stroke)
        )
        // Small display bar inside
        drawRoundRect(
            color = color,
            topLeft = Offset(left + w * 0.18f, top + h * 0.16f),
            size = Size(w * 0.64f, h * 0.18f),
            cornerRadius = CornerRadius(size.minDimension * 0.04f),
            style = Stroke(width = stroke * 0.85f)
        )
        // 3x2 dot grid
        val dotR = size.minDimension * 0.045f
        for (row in 0..1) {
            for (col in 0..2) {
                val dx = left + w * (0.26f + col * 0.24f)
                val dy = top + h * (0.56f + row * 0.22f)
                drawCircle(color = color, radius = dotR, center = Offset(dx, dy))
            }
        }
    }
}

@Composable
fun RulerConverterIcon(
    color: Color,
    modifier: Modifier = Modifier.size(24.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        rotate(degrees = -45f) {
            val left = size.width * 0.08f
            val top = size.height * 0.30f
            val w = size.width * 0.84f
            val h = size.height * 0.40f
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(size.minDimension * 0.10f),
                style = Stroke(width = stroke)
            )
            // Ruler ticks along top edge
            val tickPositions = listOf(0.22f, 0.38f, 0.54f, 0.70f, 0.84f)
            tickPositions.forEachIndexed { idx, frac ->
                val x = left + w * frac
                val tickH = if (idx % 2 == 0) h * 0.42f else h * 0.26f
                drawLine(
                    color = color,
                    start = Offset(x, top),
                    end = Offset(x, top + tickH),
                    strokeWidth = stroke * 0.85f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun ScientificModeIcon(
    isScientificActive: Boolean,
    color: Color,
    modifier: Modifier = Modifier.size(24.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        val pad = size.minDimension * 0.12f
        val boxSize = size.minDimension - pad * 2f

        drawRoundRect(
            color = color,
            topLeft = Offset(pad, pad),
            size = Size(boxSize, boxSize),
            cornerRadius = CornerRadius(size.minDimension * 0.16f),
            style = Stroke(width = stroke)
        )

        if (!isScientificActive) {
            // Square root symbol inside box
            val path = Path().apply {
                moveTo(pad + boxSize * 0.20f, pad + boxSize * 0.56f)
                lineTo(pad + boxSize * 0.34f, pad + boxSize * 0.74f)
                lineTo(pad + boxSize * 0.50f, pad + boxSize * 0.30f)
                lineTo(pad + boxSize * 0.80f, pad + boxSize * 0.30f)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        } else {
            // Basic +/- icon inside box (matching screenshot 3)
            val cx1 = pad + boxSize * 0.33f
            val cy1 = pad + boxSize * 0.35f
            val arm = boxSize * 0.13f
            // Plus
            drawLine(color, Offset(cx1 - arm, cy1), Offset(cx1 + arm, cy1), stroke * 0.9f, StrokeCap.Round)
            drawLine(color, Offset(cx1, cy1 - arm), Offset(cx1, cy1 + arm), stroke * 0.9f, StrokeCap.Round)
            // Divide on bottom-right
            val cx2 = pad + boxSize * 0.67f
            val cy2 = pad + boxSize * 0.66f
            drawLine(color, Offset(cx2 - arm, cy2), Offset(cx2 + arm, cy2), stroke * 0.9f, StrokeCap.Round)
            drawCircle(color, stroke * 0.55f, Offset(cx2, cy2 - arm * 0.9f))
            drawCircle(color, stroke * 0.55f, Offset(cx2, cy2 + arm * 0.9f))
        }
    }
}

@Composable
fun BackspaceKeyIcon(
    color: Color,
    modifier: Modifier = Modifier.size(28.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.068f
        val w = size.width
        val h = size.height

        // Tag-shaped backspace outline (matching screenshot 1)
        val path = Path().apply {
            moveTo(w * 0.12f, h * 0.50f)
            lineTo(w * 0.34f, h * 0.22f)
            lineTo(w * 0.84f, h * 0.22f)
            quadraticTo(w * 0.92f, h * 0.22f, w * 0.92f, h * 0.32f)
            lineTo(w * 0.92f, h * 0.68f)
            quadraticTo(w * 0.92f, h * 0.78f, w * 0.84f, h * 0.78f)
            lineTo(w * 0.34f, h * 0.78f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Small "x" inside
        val cx = w * 0.59f
        val cy = h * 0.50f
        val r = h * 0.12f
        drawLine(color, Offset(cx - r, cy - r), Offset(cx + r, cy + r), stroke, StrokeCap.Round)
        drawLine(color, Offset(cx + r, cy - r), Offset(cx - r, cy + r), stroke, StrokeCap.Round)
    }
}

@Composable
fun BackChevronIcon(
    color: Color,
    modifier: Modifier = Modifier.size(24.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.095f
        val path = Path().apply {
            moveTo(size.width * 0.62f, size.height * 0.20f)
            lineTo(size.width * 0.32f, size.height * 0.50f)
            lineTo(size.width * 0.62f, size.height * 0.80f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun ArrowDirectionIcon(
    isUp: Boolean,
    color: Color,
    modifier: Modifier = Modifier.size(26.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.085f
        val cx = size.width * 0.5f
        val topY = size.height * 0.22f
        val botY = size.height * 0.78f

        drawLine(
            color = color,
            start = Offset(cx, topY),
            end = Offset(cx, botY),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )

        val head = Path().apply {
            if (isUp) {
                moveTo(cx - size.width * 0.24f, topY + size.height * 0.24f)
                lineTo(cx, topY)
                lineTo(cx + size.width * 0.24f, topY + size.height * 0.24f)
            } else {
                moveTo(cx - size.width * 0.24f, botY - size.height * 0.24f)
                lineTo(cx, botY)
                lineTo(cx + size.width * 0.24f, botY - size.height * 0.24f)
            }
        }
        drawPath(
            path = head,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun SmallDropdownTriangle(
    color: Color,
    sizeDp: Dp = 10.dp
) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val path = Path().apply {
            moveTo(size.width * 0.15f, size.height * 0.30f)
            lineTo(size.width * 0.85f, size.height * 0.30f)
            lineTo(size.width * 0.50f, size.height * 0.78f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
fun ToolsCatalogGridIcon(
    color: Color,
    modifier: Modifier = Modifier.size(23.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.085f
        val pad = size.minDimension * 0.12f
        val gap = size.minDimension * 0.12f
        val cell = (size.minDimension - pad * 2f - gap) / 2f
        val cr = CornerRadius(cell * 0.28f)

        // Top-left square
        drawRoundRect(
            color = color,
            topLeft = Offset(pad, pad),
            size = Size(cell, cell),
            cornerRadius = cr,
            style = Stroke(width = stroke)
        )
        // Top-right filled accent square (signals "more tools catalog")
        drawRoundRect(
            color = color,
            topLeft = Offset(pad + cell + gap, pad),
            size = Size(cell, cell),
            cornerRadius = cr
        )
        // Bottom-left square
        drawRoundRect(
            color = color,
            topLeft = Offset(pad, pad + cell + gap),
            size = Size(cell, cell),
            cornerRadius = cr,
            style = Stroke(width = stroke)
        )
        // Bottom-right square
        drawRoundRect(
            color = color,
            topLeft = Offset(pad + cell + gap, pad + cell + gap),
            size = Size(cell, cell),
            cornerRadius = cr,
            style = Stroke(width = stroke)
        )
    }
}

@Composable
fun SearchLoupeIcon(
    color: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.09f
        val r = size.minDimension * 0.30f
        val cx = size.width * 0.43f
        val cy = size.height * 0.43f
        drawCircle(
            color = color,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = stroke)
        )
        drawLine(
            color = color,
            start = Offset(cx + r * 0.72f, cy + r * 0.72f),
            end = Offset(size.width * 0.85f, size.height * 0.85f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun StarOutlineIcon(
    color: Color,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.44f
        val innerR = outerR * 0.44f
        val path = Path()
        for (i in 0 until 10) {
            val angle = Math.toRadians(-90.0 + i * 36.0)
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * kotlin.math.cos(angle)).toFloat()
            val y = cy + (r * kotlin.math.sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = size.minDimension * 0.075f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
fun StarFilledIcon(
    color: Color,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.45f
        val innerR = outerR * 0.44f
        val path = Path()
        for (i in 0 until 10) {
            val angle = Math.toRadians(-90.0 + i * 36.0)
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * kotlin.math.cos(angle)).toFloat()
            val y = cy + (r * kotlin.math.sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path = path, color = color)
    }
}

@Composable
fun EditPencilIcon(
    color: Color,
    modifier: Modifier = Modifier.size(19.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.62f)
            lineTo(w * 0.67f, h * 0.17f)
            lineTo(w * 0.83f, h * 0.33f)
            lineTo(w * 0.38f, h * 0.78f)
            close()
        }
        drawPath(path = path, color = color)
        // Small cap line separation
        drawLine(
            color = Color.White,
            start = Offset(w * 0.59f, h * 0.25f),
            end = Offset(w * 0.75f, h * 0.41f),
            strokeWidth = size.minDimension * 0.06f
        )
    }
}

@Composable
fun ClearSmallIcon(
    color: Color,
    modifier: Modifier = Modifier.size(16.dp)
) {
    Canvas(modifier = modifier) {
        val pad = size.minDimension * 0.24f
        val stroke = size.minDimension * 0.11f
        drawLine(color, Offset(pad, pad), Offset(size.width - pad, size.height - pad), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width - pad, pad), Offset(pad, size.height - pad), stroke, StrokeCap.Round)
    }
}

@Composable
fun HomePageIndicatorIcon(
    color: Color,
    modifier: Modifier = Modifier.size(12.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val r = w * 0.14f
        // Solid Android-launcher house silhouette matching reference 13829.jpg
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.04f)
            lineTo(w * 0.96f, h * 0.44f)
            lineTo(w * 0.96f, h * 0.96f - r)
            quadraticTo(w * 0.96f, h * 0.96f, w * 0.96f - r, h * 0.96f)
            lineTo(w * 0.04f + r, h * 0.96f)
            quadraticTo(w * 0.04f, h * 0.96f, w * 0.04f, h * 0.96f - r)
            lineTo(w * 0.04f, h * 0.44f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
fun SettingsGearIcon(
    color: Color,
    modifier: Modifier = Modifier.size(23.dp)
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.45f
        val innerR = size.minDimension * 0.34f
        val holeR = size.minDimension * 0.16f
        val teeth = 8

        val path = Path()
        val steps = teeth * 4
        for (i in 0 until steps) {
            val angle = Math.toRadians(i * (360.0 / steps) - 90.0)
            val mod = i % 4
            val r = if (mod == 1 || mod == 2) outerR else innerR
            val x = cx + (r * kotlin.math.cos(angle)).toFloat()
            val y = cy + (r * kotlin.math.sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        val holePath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = cx - holeR,
                    top = cy - holeR,
                    right = cx + holeR,
                    bottom = cy + holeR
                )
            )
        }
        val combined = Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, path, holePath)
        drawPath(path = combined, color = color)
    }
}

@Composable
fun BookReferenceIcon(
    color: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = size.minDimension * 0.085f
        val left = w * 0.10f
        val right = w * 0.90f
        val top = h * 0.16f
        val bottom = h * 0.84f
        val midX = w * 0.50f

        // Left page
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(midX - left, bottom - top),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(width = stroke)
        )
        // Right page
        drawRoundRect(
            color = color,
            topLeft = Offset(midX, top),
            size = Size(right - midX, bottom - top),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(width = stroke)
        )
        // Subtle text lines on right page
        val lx1 = midX + w * 0.10f
        val lx2 = right - w * 0.09f
        drawLine(color, Offset(lx1, h * 0.36f), Offset(lx2, h * 0.36f), stroke * 0.85f, StrokeCap.Round)
        drawLine(color, Offset(lx1, h * 0.52f), Offset(lx2, h * 0.52f), stroke * 0.85f, StrokeCap.Round)
        drawLine(color, Offset(lx1, h * 0.68f), Offset(lx2 - w * 0.06f, h * 0.68f), stroke * 0.85f, StrokeCap.Round)
    }
}

@Composable
fun CalculatorNavIcon(
    color: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.085f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.10f),
            size = Size(w * 0.64f, h * 0.80f),
            cornerRadius = CornerRadius(w * 0.12f),
            style = Stroke(width = sw)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.30f, h * 0.22f),
            size = Size(w * 0.40f, h * 0.15f),
            cornerRadius = CornerRadius(w * 0.04f),
            style = Stroke(width = sw * 0.85f)
        )
        val r = w * 0.045f
        val cols = listOf(0.34f, 0.50f, 0.66f)
        val rows = listOf(0.52f, 0.66f, 0.78f)
        for (ry in rows) {
            for (cx in cols) {
                drawCircle(color = color, radius = r, center = Offset(w * cx, h * ry))
            }
        }
    }
}

@Composable
fun CncMachineNavIcon(
    color: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.085f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, h * 0.24f),
            size = Size(w * 0.80f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(width = sw)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.34f, h * 0.12f),
            size = Size(w * 0.24f, h * 0.12f),
            cornerRadius = CornerRadius(w * 0.04f),
            style = Stroke(width = sw * 0.85f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.20f, h * 0.36f),
            size = Size(w * 0.34f, h * 0.28f),
            cornerRadius = CornerRadius(w * 0.04f),
            style = Stroke(width = sw * 0.8f)
        )
        drawRect(color = color, topLeft = Offset(w * 0.64f, h * 0.36f), size = Size(w * 0.16f, h * 0.14f))
        drawCircle(color = color, radius = w * 0.032f, center = Offset(w * 0.68f, h * 0.62f))
        drawCircle(color = color, radius = w * 0.032f, center = Offset(w * 0.77f, h * 0.62f))
        drawLine(color, Offset(w * 0.18f, h * 0.86f), Offset(w * 0.18f, h * 0.92f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.82f, h * 0.86f), Offset(w * 0.82f, h * 0.92f), sw, StrokeCap.Round)
    }
}
