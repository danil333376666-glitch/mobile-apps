package com.cnc.calculator.ui.screens.workshop

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.R
import com.cnc.calculator.logic.BarCutEngine
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.logic.QuickCalcEngine
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
internal fun WorkshopBatchTimeScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    ProductionScroll(palette) { WorkshopBatchTimeContent(palette) }
}

@Composable
internal fun WorkshopBatchTimeContent(palette: WorkshopPalette) {
    var cycle by rememberSaveable { mutableStateOf("85") }
    var loading by rememberSaveable { mutableStateOf("15") }
    var quantity by rememberSaveable { mutableStateOf("120") }
    var setup by rememberSaveable { mutableStateOf("25") }
    var shift by rememberSaveable { mutableStateOf("8") }

    val shiftHours = shift.toBigDecimalOrNull()
    val result = QuickCalcEngine.calcBatchTime(
        cycleSec = parseWorkshopDouble(cycle) ?: 0.0,
        loadSec = parseWorkshopDouble(loading) ?: 0.0,
        qty = quantity.toIntOrNull() ?: 0,
        setupMin = parseWorkshopDouble(setup) ?: 0.0,
        shiftHours = shiftHours?.takeIf { it.signum() > 0 }
    )

    ProductionTotal(R.drawable.ws_batch_time, "Общее время партии", result?.totalSeconds?.durationText())
    WsCard(palette) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WsNumberField("Цикл программы", cycle, { cycle = it }, "с", palette, Modifier.weight(1f))
                WsNumberField("Смена детали", loading, { loading = it }, "с", palette, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WsNumberField("Размер партии", quantity, { quantity = it }, "шт", palette, Modifier.weight(1f),
                    wholeNumbersOnly = true)
                WsNumberField("Наладка", setup, { setup = it }, "мин", palette, Modifier.weight(1f))
            }
            WsNumberField("Длительность смены", shift, { shift = it }, "ч", palette)
        }
    }

    if (result == null) {
        ProductionNotice("Укажите время цикла и количество деталей больше нуля.", palette)
    } else {
        WsCard(palette) {
            WsKeyValueRow(
                "Всего в минутах",
                "${MathEvaluator.formatNumber(result.totalSeconds.toDouble() / 60.0, 2)} мин",
                palette
            )
            WsKeyValueRow(
                "Темп после наладки",
                "${MathEvaluator.formatNumber(result.partsPerHour, 2)} шт/ч",
                palette
            )
            WsKeyValueRow(
                "За смену с наладкой",
                result.partsPerShift?.let { "$it шт" } ?: "—",
                palette,
                palette.accent,
                boldValue = true,
                showDivider = false
            )
            if (result.partsPerShift == null) {
                Text("Укажите длительность смены больше нуля.", color = palette.textSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
internal fun WorkshopBarCutScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    var bar by rememberSaveable { mutableStateOf("3000") }
    var piece by rememberSaveable { mutableStateOf("100") }
    var kerf by rememberSaveable { mutableStateOf("3") }
    var clamp by rememberSaveable { mutableStateOf("100") }
    var quantity by rememberSaveable { mutableStateOf("120") }

    val barMm = bar.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val pieceMm = piece.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val kerfMm = kerf.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val clampMm = clamp.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val order = quantity.toIntOrNull() ?: 0
    val plan = BarCutEngine.calculate(barMm, pieceMm, kerfMm, clampMm, order)

    ProductionScroll(palette) {
        ProductionTotal(R.drawable.ws_bar_cut, "Прутков на заказ", plan?.barsNeeded?.let { "$it шт" })
        WsCard(palette) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WsNumberField("Длина прутка", bar, { bar = it }, "мм", palette, Modifier.weight(1f))
                    WsNumberField("Длина заготовки", piece, { piece = it }, "мм", palette, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WsNumberField("Ширина реза", kerf, { kerf = it }, "мм", palette, Modifier.weight(1f))
                    WsNumberField("Запас на зажим", clamp, { clamp = it }, "мм", palette, Modifier.weight(1f))
                }
                WsNumberField("Размер заказа", quantity, { quantity = it }, "шт", palette, wholeNumbersOnly = true)
                Text("Один рез на каждую заготовку. Запас на зажим вычитается из каждого прутка.",
                    color = palette.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        if (plan == null) {
            val message = when {
                barMm.signum() <= 0 || pieceMm.signum() <= 0 || order <= 0 ->
                    "Укажите длины прутка и заготовки и количество деталей больше нуля."
                clampMm >= barMm -> "Запас на зажим должен быть меньше длины прутка."
                else -> "После запаса на зажим не помещается ни одна заготовка с учётом ширины реза."
            }
            ProductionNotice(message, palette)
        } else {
            WsCard(palette) {
                WsKeyValueRow("Из одного прутка", "${plan.piecesPerBar} шт", palette, palette.accent, boldValue = true)
                WsKeyValueRow("Остаток при полном раскрое", plan.fullBarFreeMm.mmText(), palette, showDivider = false)
            }
            WsCard(palette) {
                Text("Последний пруток", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                val segments = listOf(
                    Triple("Заготовки (${plan.piecesOnLastBar} шт)", plan.lastBarPartsMm, palette.accent),
                    Triple("Резы", plan.lastBarKerfMm, palette.orange),
                    Triple("Свободный остаток", plan.lastBarFreeMm, palette.blue),
                    Triple("Запас на зажим", clampMm, palette.textMuted)
                )
                Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
                    segments.filter { it.second.signum() > 0 }.forEach { (_, length, color) ->
                        Box(Modifier.weight((length.toDouble() / barMm.toDouble()).toFloat()).fillMaxHeight().background(color))
                    }
                }
                Spacer(Modifier.height(8.dp))
                segments.forEach { (label, length, color) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(2.dp)))
                        WsKeyValueRow(label, length.mmText(), palette, showDivider = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductionScroll(palette: WorkshopPalette, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(palette.bg).imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun ProductionTotal(@DrawableRes photo: Int, label: String, result: String?) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF171E24))) {
        Image(painterResource(photo), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize())
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(
                    0f to Color(0xDC0C1014),
                    0.52f to Color(0xAA0C1014),
                    1f to Color(0x180C1014)
                )
            )
        )
        Column(Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(16.dp), verticalArrangement = Arrangement.Center) {
            Text(label, color = Color(0xFFE0E7EE), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(result ?: "—", color = Color.White, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProductionNotice(text: String, palette: WorkshopPalette) {
    WsCard(palette) {
        Text(text, color = palette.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

private fun BigDecimal.mmText(): String = "${stripTrailingZeros().toPlainString().replace('.', ',')} мм"

private fun BigDecimal.durationText(): String {
    val (hours, remainder) = setScale(0, RoundingMode.CEILING).divideAndRemainder(BigDecimal.valueOf(3600))
    val seconds = remainder.toInt()
    return buildList {
        if (hours.signum() > 0) add("${hours.toPlainString()} ч")
        if (seconds / 60 > 0) add("${seconds / 60} мин")
        if (seconds % 60 > 0 || isEmpty()) add("${seconds % 60} с")
    }.joinToString(" ")
}
