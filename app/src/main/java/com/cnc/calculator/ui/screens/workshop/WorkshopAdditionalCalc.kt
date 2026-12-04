package com.cnc.calculator.ui.screens.workshop

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.logic.QuickCalcEngine
import com.cnc.calculator.logic.QuickCalcMode

private enum class TriangleInputs(val label: String) {
    RIGHT("Два катета"), SIDES("Три стороны"), INCLUDED("Две стороны + угол"), ANGLES("Сторона + два угла")
}

@Composable
internal fun WorkshopTriangleCalculator(palette: WorkshopPalette) {
    var inputs by rememberSaveable { mutableStateOf(TriangleInputs.RIGHT) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TriangleInputs.entries.forEach { option ->
            WsChip(option.label, inputs == option, palette, { inputs = option })
        }
    }

    val instruction = when (inputs) {
        TriangleInputs.RIGHT -> "A и B — катеты, C — гипотенуза. Угол γ равен 90°."
        TriangleInputs.SIDES -> "Введите три стороны. Углы α, β и γ лежат напротив A, B и C."
        TriangleInputs.INCLUDED -> "Введите A, B и угол γ между ними."
        TriangleInputs.ANGLES -> "Введите сторону A, угол α напротив неё и угол β напротив B."
    }
    WsCard(palette) {
        Canvas(Modifier.fillMaxWidth().height(116.dp)) {
            val a = Offset(size.width * 0.2f, size.height * 0.79f)
            val b = Offset(size.width * 0.8f, size.height * 0.79f)
            val c = Offset(size.width * if (inputs == TriangleInputs.RIGHT) 0.2f else 0.44f, size.height * 0.16f)
            val triangle = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }
            drawPath(triangle, palette.accentSoft)
            drawPath(triangle, palette.accent, style = Stroke(1.7.dp.toPx()))
            if (inputs == TriangleInputs.RIGHT) {
                val mark = 11.dp.toPx()
                drawLine(palette.accent, a - Offset(0f, mark), a + Offset(mark, -mark), 1.dp.toPx())
                drawLine(palette.accent, a + Offset(mark, -mark), a + Offset(mark, 0f), 1.dp.toPx())
            }
            drawIntoCanvas { canvas ->
                val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textPrimary.toArgb()
                    textSize = 13.sp.toPx()
                    textAlign = Paint.Align.CENTER
                }
                fun label(text: String, x: Float, y: Float) = canvas.nativeCanvas.drawText(text, x, y, pen)
                if (inputs == TriangleInputs.RIGHT) {
                    label("B", (a.x + b.x) / 2, a.y + 16.dp.toPx())
                    label("A", a.x - 12.dp.toPx(), (a.y + c.y) / 2)
                    label("C", (b.x + c.x) / 2 + 11.dp.toPx(), (b.y + c.y) / 2)
                    label("α", b.x + 11.dp.toPx(), b.y)
                    label("β", c.x, c.y - 5.dp.toPx())
                } else {
                    label("A", (a.x + b.x) / 2, a.y + 16.dp.toPx())
                    label("B", (b.x + c.x) / 2 + 9.dp.toPx(), (b.y + c.y) / 2)
                    label("C", (a.x + c.x) / 2 - 9.dp.toPx(), (a.y + c.y) / 2)
                    label("α", c.x, c.y - 5.dp.toPx())
                    label("β", a.x - 10.dp.toPx(), a.y)
                    label("γ", b.x + 10.dp.toPx(), b.y)
                }
            }
        }
        Text(instruction, color = palette.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
    }

    var first by rememberSaveable(inputs) { mutableStateOf("30") }
    var second by rememberSaveable(inputs) { mutableStateOf(if (inputs == TriangleInputs.ANGLES) "60" else "40") }
    var third by rememberSaveable(inputs) { mutableStateOf("50") }
    WsCard(palette) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WsNumberField(if (inputs == TriangleInputs.RIGHT) "Катет A" else "Сторона A", first, { first = it }, "мм", palette)
            WsNumberField(
                when (inputs) {
                    TriangleInputs.RIGHT -> "Катет B"
                    TriangleInputs.ANGLES -> "Угол α"
                    else -> "Сторона B"
                },
                second, { second = it }, if (inputs == TriangleInputs.ANGLES) "°" else "мм", palette
            )
            if (inputs != TriangleInputs.RIGHT) {
                WsNumberField(
                    when (inputs) {
                        TriangleInputs.SIDES -> "Сторона C"
                        TriangleInputs.ANGLES -> "Угол β"
                        else -> "Угол γ между A и B"
                    },
                    third, { third = it }, if (inputs == TriangleInputs.SIDES) "мм" else "°", palette
                )
            }
        }
    }

    val a = parseWorkshopDouble(first)
    val b = parseWorkshopDouble(second)
    val c = parseWorkshopDouble(third)
    val result = if (a == null || b == null || (inputs != TriangleInputs.RIGHT && c == null)) null else when (inputs) {
        TriangleInputs.RIGHT -> QuickCalcEngine.calcRightTriangleLegs(a, b)
            ?.let { QuickCalcEngine.triangleFromSides(it.sideA, it.sideB, it.hypC) }
        TriangleInputs.SIDES -> QuickCalcEngine.triangleFromSides(a, b, requireNotNull(c))
        TriangleInputs.INCLUDED -> QuickCalcEngine.triangleFromIncludedAngle(a, b, requireNotNull(c))
        TriangleInputs.ANGLES -> QuickCalcEngine.triangleFromSideAndAngles(a, b, requireNotNull(c))
    }
    WsCard(palette) {
        if (result == null) {
            Text("Проверьте размеры и углы. Из этих значений треугольник не получается.", color = palette.textSecondary)
        } else {
            WsKeyValueRow("Стороны A / B / C", "${wsFmt(result.a)} / ${wsFmt(result.b)} / ${wsFmt(result.c)} мм", palette)
            WsKeyValueRow("Углы α / β / γ", "${wsFmt(result.alpha)}° / ${wsFmt(result.beta)}° / ${wsFmt(result.gamma)}°", palette)
            WsKeyValueRow("Периметр", "${wsFmt(result.perimeter)} мм", palette)
            WsKeyValueRow("Площадь", "${wsFmt(result.area)} мм²", palette, palette.accent, true, showDivider = false)
        }
    }
}

@Composable
internal fun WorkshopAdditionalCalc(mode: QuickCalcMode, palette: WorkshopPalette) {
    var perRev by rememberSaveable { mutableStateOf(true) }
    var first by rememberSaveable(mode) {
        mutableStateOf(when (mode) {
            QuickCalcMode.CUTTING_SPEED -> "50"
            QuickCalcMode.FEED_CONVERSION -> "0.2"
            QuickCalcMode.THERMAL_EXPANSION -> "100"
            else -> "1.5"
        })
    }
    var second by rememberSaveable(mode) {
        mutableStateOf(when (mode) {
            QuickCalcMode.CUTTING_SPEED, QuickCalcMode.FEED_CONVERSION -> "1200"
            QuickCalcMode.THERMAL_EXPANSION -> "12"
            else -> "2"
        })
    }
    var third by rememberSaveable(mode) { mutableStateOf("30") }

    if (mode == QuickCalcMode.FEED_CONVERSION) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WsChip("мм/об → мм/мин", perRev, palette, { if (!perRev) first = ""; perRev = true }, Modifier.weight(1f))
            WsChip("мм/мин → мм/об", !perRev, palette, { if (perRev) first = ""; perRev = false }, Modifier.weight(1f))
        }
    }
    WsCard(palette) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                QuickCalcMode.CUTTING_SPEED -> {
                    WsNumberField("Диаметр D", first, { first = it }, "мм", palette)
                    WsNumberField("Обороты n", second, { second = it }, "об/мин", palette)
                }
                QuickCalcMode.FEED_CONVERSION -> {
                    WsNumberField("Исходная подача", first, { first = it }, if (perRev) "мм/об" else "мм/мин", palette)
                    WsNumberField("Обороты n", second, { second = it }, "об/мин", palette)
                }
                QuickCalcMode.THERMAL_EXPANSION -> {
                    WsNumberField("Исходный размер L", first, { first = it }, "мм", palette)
                    WsNumberField("Коэффициент α", second, { second = it }, "мкм/(м·°C)", palette)
                    WsNumberField("Изменение температуры ΔT", third, { third = it }, "°C", palette, allowNegative = true)
                    Text("Для охлаждения введите отрицательное ΔT. Коэффициент берите из данных материала.",
                        color = palette.textSecondary, fontSize = 13.sp)
                }
                QuickCalcMode.THREAD_LEAD -> {
                    WsNumberField("Шаг между витками P", first, { first = it }, "мм", palette)
                    WsNumberField("Количество заходов z", second, { second = it.filter(Char::isDigit) }, "шт", palette)
                }
                else -> Unit
            }
        }
    }
    val a = parseWorkshopDouble(first) ?: Double.NaN
    val b = parseWorkshopDouble(second) ?: Double.NaN
    val (label, value, unit) = when (mode) {
        QuickCalcMode.CUTTING_SPEED -> Triple("Скорость резания Vc", QuickCalcEngine.cuttingSpeed(a, b), "м/мин")
        QuickCalcMode.FEED_CONVERSION -> Triple("Пересчитанная подача", QuickCalcEngine.convertFeed(a, b, perRev), if (perRev) "мм/мин" else "мм/об")
        QuickCalcMode.THERMAL_EXPANSION -> Triple("Изменение размера ΔL", QuickCalcEngine.thermalExpansion(a, b, parseWorkshopDouble(third) ?: Double.NaN), "мм")
        QuickCalcMode.THREAD_LEAD -> Triple("Ход за оборот Ph", QuickCalcEngine.threadLead(a, second.toIntOrNull() ?: 0), "мм")
        else -> return
    }
    WsCard(palette) {
        if (value == null) {
            Text("Проверьте исходные значения.", fontWeight = FontWeight.Medium, color = palette.textSecondary)
        } else {
            WsKeyValueRow(label, "${wsFmt(value)} $unit", palette, palette.accent, boldValue = true, showDivider = false)
        }
    }
}
