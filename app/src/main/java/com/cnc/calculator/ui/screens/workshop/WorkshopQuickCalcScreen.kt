package com.cnc.calculator.ui.screens.workshop

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.ui.theme.AppThemeState
import com.cnc.calculator.logic.*
import com.cnc.calculator.ui.components.BackChevronIcon
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WorkshopQuickCalcScreen(isDarkTheme: Boolean) {
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDarkTheme, accentId) { workshopPalette(isDarkTheme) }
    var selectedMode by rememberSaveable { mutableStateOf<QuickCalcMode?>(null) }

    BackHandler(enabled = selectedMode != null) {
        selectedMode = null
    }

    if (selectedMode == null) {
        val groups = remember {
            listOf(
                "Геометрия" to listOf(QuickCalcMode.RIGHT_TRIANGLE, QuickCalcMode.CHAMFER_COMP, QuickCalcMode.TAPER_ANGLE,
                    QuickCalcMode.STOCK_HEX_SQ, QuickCalcMode.BOLT_CIRCLE, QuickCalcMode.ARC_CHORD),
                "Режимы обработки" to listOf(QuickCalcMode.CUTTING_SPEED, QuickCalcMode.FEED_CONVERSION,
                    QuickCalcMode.ROUGHNESS_TIME, QuickCalcMode.CUTTING_POWER, QuickCalcMode.DRILL_POINT, QuickCalcMode.MILLING_FEED),
                "Размеры и производство" to listOf(QuickCalcMode.THREAD_LEAD, QuickCalcMode.THERMAL_EXPANSION,
                    QuickCalcMode.HARDNESS_CONV, QuickCalcMode.BATCH_TIME)
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(palette.bg),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            groups.forEach { (title, modes) ->
                item(key = title) {
                    Text(title, fontSize = 14.sp, color = palette.textSecondary, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 3.dp))
                }
                modes.chunked(2).forEach { row ->
                    item(key = row.first().name) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { mode ->
                                QuickCalcTile(mode, palette, { selectedMode = mode }, Modifier.weight(1f))
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    } else {
        QuickCalcDetailHost(
            mode = selectedMode!!,
            palette = palette,
            onBack = { selectedMode = null }
        )
    }
}

@Composable
private fun QuickCalcTile(
    mode: QuickCalcMode,
    palette: WorkshopPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (mode.ordinal % 3) {
        0 -> palette.accent
        1 -> palette.blue
        else -> palette.orange
    }
    Row(
        modifier = modifier
            .heightIn(min = 70.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            QuickCalcTileIcon(mode = mode, color = accent, ink = palette.textPrimary, modifier = Modifier.size(24.dp))
        }
        Text(
            text = mode.shortTitle,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickCalcTileIcon(mode: QuickCalcMode, color: Color, ink: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = (size.minDimension * 0.085f).coerceAtLeast(2f)
        val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (mode) {
            QuickCalcMode.CHAMFER_COMP -> {
                val p = Path().apply { moveTo(w * 0.15f, h * 0.85f); lineTo(w * 0.15f, h * 0.45f); lineTo(w * 0.45f, h * 0.15f); lineTo(w * 0.85f, h * 0.15f) }
                drawPath(p, ink, style = st)
                drawCircle(color, w * 0.16f, Offset(w * 0.60f, h * 0.56f), style = st)
            }
            QuickCalcMode.TAPER_ANGLE -> {
                val p = Path().apply { moveTo(w * 0.14f, h * 0.28f); lineTo(w * 0.86f, h * 0.14f); lineTo(w * 0.86f, h * 0.86f); lineTo(w * 0.14f, h * 0.72f); close() }
                drawPath(p, color.copy(alpha = 0.18f)); drawPath(p, color, style = st)
                drawLine(ink, Offset(w * 0.10f, h * 0.50f), Offset(w * 0.90f, h * 0.50f), sw * 0.65f, StrokeCap.Round)
            }
            QuickCalcMode.ROUGHNESS_TIME -> {
                // Ra surface checkmark symbol + waves
                val p = Path().apply { moveTo(w * 0.16f, h * 0.56f); lineTo(w * 0.34f, h * 0.82f); lineTo(w * 0.76f, h * 0.18f); lineTo(w * 0.88f, h * 0.18f) }
                drawPath(p, color, style = st)
                drawLine(ink, Offset(w * 0.14f, h * 0.84f), Offset(w * 0.86f, h * 0.84f), sw * 0.8f, StrokeCap.Round)
            }
            QuickCalcMode.STOCK_HEX_SQ -> {
                drawCircle(color, w * 0.42f, Offset(w * 0.50f, h * 0.50f), style = st)
                val hex = Path()
                for (i in 0 until 6) {
                    val a = PI / 3.0 * i - PI / 6.0
                    val x = w * 0.50f + (w * 0.30f * cos(a)).toFloat(); val y = h * 0.50f + (w * 0.30f * sin(a)).toFloat()
                    if (i == 0) hex.moveTo(x, y) else hex.lineTo(x, y)
                }
                hex.close(); drawPath(hex, ink, style = st)
            }
            QuickCalcMode.BOLT_CIRCLE -> {
                drawCircle(ink.copy(alpha = 0.4f), w * 0.36f, Offset(w * 0.50f, h * 0.50f), style = Stroke(sw * 0.7f))
                for (i in 0 until 6) {
                    val a = PI / 3.0 * i
                    drawCircle(color, w * 0.08f, Offset(w * 0.50f + (w * 0.36f * cos(a)).toFloat(), h * 0.50f + (w * 0.36f * sin(a)).toFloat()))
                }
            }
            QuickCalcMode.CUTTING_POWER -> {
                // Lightning bolt kW
                val bolt = Path().apply { moveTo(w * 0.58f, h * 0.10f); lineTo(w * 0.24f, h * 0.54f); lineTo(w * 0.48f, h * 0.54f); lineTo(w * 0.42f, h * 0.90f); lineTo(w * 0.76f, h * 0.46f); lineTo(w * 0.52f, h * 0.46f); close() }
                drawPath(bolt, color)
            }
            QuickCalcMode.DRILL_POINT -> {
                val drill = Path().apply { moveTo(w * 0.30f, h * 0.12f); lineTo(w * 0.70f, h * 0.12f); lineTo(w * 0.70f, h * 0.64f); lineTo(w * 0.50f, h * 0.88f); lineTo(w * 0.30f, h * 0.64f); close() }
                drawPath(drill, color.copy(alpha = 0.2f)); drawPath(drill, ink, style = st)
                drawLine(color, Offset(w * 0.30f, h * 0.34f), Offset(w * 0.70f, h * 0.52f), sw, StrokeCap.Round)
            }
            QuickCalcMode.RIGHT_TRIANGLE -> {
                val tri = Path().apply { moveTo(w * 0.18f, h * 0.82f); lineTo(w * 0.82f, h * 0.82f); lineTo(w * 0.18f, h * 0.18f); close() }
                drawPath(tri, color.copy(alpha = 0.18f)); drawPath(tri, color, style = st)
                drawRect(ink, Offset(w * 0.18f, h * 0.66f), Size(w * 0.16f, h * 0.16f), style = Stroke(sw * 0.7f))
            }
            QuickCalcMode.MILLING_FEED -> {
                // Endmill cross-section with 4 flutes
                drawCircle(color, w * 0.36f, Offset(w * 0.50f, h * 0.50f), style = st)
                drawLine(ink, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.78f), sw, StrokeCap.Round)
                drawCircle(color, w * 0.10f, Offset(w * 0.50f, h * 0.50f))
            }
            QuickCalcMode.ARC_CHORD -> {
                drawArc(color, 200f, 140f, false, Offset(w * 0.12f, h * 0.24f), Size(w * 0.76f, h * 0.76f), style = st)
                drawLine(ink, Offset(w * 0.16f, h * 0.62f), Offset(w * 0.84f, h * 0.62f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.26f), Offset(w * 0.50f, h * 0.62f), sw * 0.8f, StrokeCap.Round)
            }
            QuickCalcMode.HARDNESS_CONV -> {
                // Rockwell diamond indenter pressing into metal block
                val dia = Path().apply { moveTo(w * 0.50f, h * 0.14f); lineTo(w * 0.68f, h * 0.36f); lineTo(w * 0.50f, h * 0.66f); lineTo(w * 0.32f, h * 0.36f); close() }
                drawPath(dia, color.copy(alpha = 0.25f)); drawPath(dia, color, style = st)
                drawRoundRect(ink, Offset(w * 0.16f, h * 0.68f), Size(w * 0.68f, h * 0.18f), CornerRadius(w * 0.04f), style = st)
            }
            QuickCalcMode.CUTTING_SPEED -> {
                drawCircle(color, w * 0.30f, Offset(w * 0.47f, h * 0.53f), style = st)
                drawArc(ink, 195f, 130f, false, Offset(w * 0.06f, h * 0.12f), Size(w * 0.82f, h * 0.82f), style = st)
                drawLine(color, Offset(w * 0.47f, h * 0.53f), Offset(w * 0.74f, h * 0.25f), sw)
            }
            QuickCalcMode.FEED_CONVERSION -> {
                drawLine(color, Offset(w * 0.12f, h * 0.35f), Offset(w * 0.86f, h * 0.35f), sw)
                drawLine(ink, Offset(w * 0.86f, h * 0.68f), Offset(w * 0.12f, h * 0.68f), sw)
                drawLine(color, Offset(w * 0.67f, h * 0.17f), Offset(w * 0.86f, h * 0.35f), sw)
                drawLine(ink, Offset(w * 0.12f, h * 0.68f), Offset(w * 0.31f, h * 0.86f), sw)
            }
            QuickCalcMode.THERMAL_EXPANSION -> {
                drawLine(ink, Offset(w * 0.15f, h * 0.72f), Offset(w * 0.85f, h * 0.72f), sw)
                drawLine(color, Offset(w * 0.35f, h * 0.60f), Offset(w * 0.35f, h * 0.22f), sw)
                drawLine(color, Offset(w * 0.65f, h * 0.60f), Offset(w * 0.65f, h * 0.12f), sw)
            }
            QuickCalcMode.THREAD_LEAD -> {
                val path = Path().apply {
                    moveTo(w * 0.11f, h * 0.68f)
                    lineTo(w * 0.30f, h * 0.30f)
                    lineTo(w * 0.49f, h * 0.68f)
                    lineTo(w * 0.68f, h * 0.30f)
                    lineTo(w * 0.87f, h * 0.68f)
                }
                drawPath(path, color, style = st)
            }
            QuickCalcMode.BATCH_TIME -> {
                // Stopwatch clock
                drawCircle(color, w * 0.36f, Offset(w * 0.50f, h * 0.54f), style = st)
                drawLine(ink, Offset(w * 0.42f, h * 0.12f), Offset(w * 0.58f, h * 0.12f), sw, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.50f, h * 0.34f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.66f, h * 0.60f), sw, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun QuickCalcDetailHost(
    mode: QuickCalcMode,
    palette: WorkshopPalette,
    onBack: () -> Unit
) {
    // Saved states for all 12 calculators
    var chDia by rememberSaveable { mutableStateOf("40") }; var chLen by rememberSaveable { mutableStateOf("2") }
    var chAng by rememberSaveable { mutableStateOf("45") }; var chRad by rememberSaveable { mutableStateOf("0.8") }

    var tpBig by rememberSaveable { mutableStateOf("50") }; var tpSmall by rememberSaveable { mutableStateOf("30") }; var tpLen by rememberSaveable { mutableStateOf("80") }

    var rtFeed by rememberSaveable { mutableStateOf("0.15") }; var rtRad by rememberSaveable { mutableStateOf("0.4") }
    var rtRpm by rememberSaveable { mutableStateOf("1200") }; var rtLen by rememberSaveable { mutableStateOf("100") }; var rtTargetRa by rememberSaveable { mutableStateOf("1.6") }

    var stFlat by rememberSaveable { mutableStateOf("24") }
    var pcdDia by rememberSaveable { mutableStateOf("100") }; var pcdN by rememberSaveable { mutableStateOf("6") }; var pcdStart by rememberSaveable { mutableStateOf("0") }
    var cpDia by rememberSaveable { mutableStateOf("50") }; var cpVc by rememberSaveable { mutableStateOf("180") }; var cpAp by rememberSaveable { mutableStateOf("2.0") }; var cpFeed by rememberSaveable { mutableStateOf("0.25") }; var cpKc by rememberSaveable { mutableStateOf("2100") }

    var dpDia by rememberSaveable { mutableStateOf("10") }; var dpAng by rememberSaveable { mutableStateOf("118") }; var dpDepth by rememberSaveable { mutableStateOf("25") }
    var mlDia by rememberSaveable { mutableStateOf("12") }; var mlVc by rememberSaveable { mutableStateOf("120") }; var mlZ by rememberSaveable { mutableStateOf("4") }; var mlFz by rememberSaveable { mutableStateOf("0.05") }
    var arcR by rememberSaveable { mutableStateOf("50") }; var arcAng by rememberSaveable { mutableStateOf("60") }
    var hrcStr by rememberSaveable { mutableStateOf("45") }
    var btCycle by rememberSaveable { mutableStateOf("85") }; var btLoad by rememberSaveable { mutableStateOf("15") }; var btQty by rememberSaveable { mutableStateOf("120") }; var btSetup by rememberSaveable { mutableStateOf("25") }

    Column(modifier = Modifier.fillMaxSize().background(palette.bg)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(palette.card).padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) { BackChevronIcon(palette.textPrimary, Modifier.size(20.dp)) }
            Spacer(Modifier.width(8.dp))
            Text(mode.title, fontSize = 16.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        }
        HorizontalDivider(color = palette.border)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (mode) {
                QuickCalcMode.CHAMFER_COMP -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Наружный Ø (D)", chDia, { chDia = it }, "мм", palette, Modifier.weight(1f))
                            WsNumberField("Фаска по Z (C)", chLen, { chLen = it }, "мм", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Угол от оси", chAng, { chAng = it }, "°", palette, Modifier.weight(1f))
                            WsNumberField("Радиус пластины R", chRad, { chRad = it }, "мм", palette, Modifier.weight(1f))
                        }
                    }
                    QuickCalcEngine.calcChamferComp(parseWorkshopDouble(chDia) ?: 0.0, parseWorkshopDouble(chLen) ?: 0.0, parseWorkshopDouble(chAng) ?: 45.0, parseWorkshopDouble(chRad) ?: 0.0)?.let { res ->
                        WsCard(palette) {
                            WsKeyValueRow("Начальный Ø (с поправкой R)", "Ø ${wsFmt(res.startDiaComp)} мм", palette, palette.accent, true)
                            WsKeyValueRow("Ход по Z (с поправкой R)", "${wsFmt(res.compensatedZ)} мм", palette, palette.accent, true)
                            WsKeyValueRow("Начальный Ø (теория без R)", "Ø ${wsFmt(res.startDiaNoComp)} мм", palette)
                            WsKeyValueRow("ΔX по диаметру (с R)", "${wsFmt(res.compensatedXDia)} мм", palette, showDivider = false)
                        }
                    }
                }
                QuickCalcMode.TAPER_ANGLE -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Больший Ø (D)", tpBig, { tpBig = it }, "мм", palette, Modifier.weight(1f))
                            WsNumberField("Меньший Ø (d)", tpSmall, { tpSmall = it }, "мм", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        WsNumberField("Длина конуса (L)", tpLen, { tpLen = it }, "мм", palette)
                    }
                    val res = QuickCalcEngine.calcTaper(parseWorkshopDouble(tpBig) ?: 0.0, parseWorkshopDouble(tpSmall) ?: 0.0, parseWorkshopDouble(tpLen) ?: 0.0)
                    if (res != null) {
                        WsCard(palette) {
                            WsKeyValueRow("Угол на сторону (α/2)", "${wsFmt(res.halfAngleDeg)}°", palette, palette.accent, true)
                            WsKeyValueRow("Полный угол конуса (α)", "${wsFmt(res.fullAngleDeg)}°", palette, boldValue = true)
                            WsKeyValueRow("Конусность", "1 : ${wsFmt(res.taperRatioK)}", palette, palette.blue, true)
                            WsKeyValueRow("Уклон", "${MathEvaluator.formatNumber(res.slopePercent, 2)}%", palette)
                            WsKeyValueRow("Изменение Ø на 1 мм", "${MathEvaluator.formatNumber(res.diaChangePerMm, 4)} мм/мм", palette, showDivider = false)
                        }
                    } else {
                        WsCard(palette) { Text("Больший диаметр D должен быть строго больше меньшего d, а длина L > 0.", fontSize = 13.sp, color = palette.orange) }
                    }
                }
                QuickCalcMode.ROUGHNESS_TIME -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Подача (f)", rtFeed, { rtFeed = it }, "мм/об", palette, Modifier.weight(1f))
                            WsNumberField("Радиус R", rtRad, { rtRad = it }, "мм", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Обороты (n)", rtRpm, { rtRpm = it }, "об/м", palette, Modifier.weight(1f))
                            WsNumberField("Длина реза (L)", rtLen, { rtLen = it }, "мм", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        WsNumberField("Целевая чистота Ra", rtTargetRa, { rtTargetRa = it }, "мкм", palette)
                    }
                    QuickCalcEngine.calcRoughnessAndTime(parseWorkshopDouble(rtFeed) ?: 0.0, parseWorkshopDouble(rtRad) ?: 0.0, parseWorkshopDouble(rtRpm) ?: 0.0, parseWorkshopDouble(rtLen) ?: 0.0, parseWorkshopDouble(rtTargetRa) ?: 1.6)?.let { res ->
                        WsCard(palette) {
                            WsKeyValueRow("Расчётная Ra", "≈ ${MathEvaluator.formatNumber(res.raMicrons, 2)} мкм", palette, palette.accent, true)
                            WsKeyValueRow("Высота неровностей Rz", "${MathEvaluator.formatNumber(res.rzMicrons, 2)} мкм", palette)
                            WsKeyValueRow("Минутная подача Vf", "${MathEvaluator.formatNumber(res.feedMmPerMin, 1)} мм/мин", palette)
                            WsKeyValueRow("Время 1 прохода", "${MathEvaluator.formatNumber(res.passTimeSec, 1)} сек", palette, boldValue = true)
                            WsKeyValueRow("Макс. подача под Ra $rtTargetRa", "${wsFmt(res.recommendedFeedForRa)} мм/об", palette, palette.blue, true, showDivider = false)
                        }
                    }
                }
                QuickCalcMode.STOCK_HEX_SQ -> {
                    WsCard(palette) { WsNumberField("Размер под ключ / сторона (S)", stFlat, { stFlat = it }, "мм", palette) }
                    val s = parseWorkshopDouble(stFlat) ?: 0.0
                    val dH = QuickCalcEngine.calcStockMinRoundForHex(s); val dS = QuickCalcEngine.calcStockMinRoundForSquare(s)
                    if (dH != null && dS != null) {
                        WsCard(palette) {
                            WsKeyValueRow("Кругляк под шестигранник S$stFlat", "Ø ${wsFmt(dH)} мм", palette, palette.accent, true)
                            WsKeyValueRow("Кругляк под квадрат ${stFlat}×${stFlat}", "Ø ${wsFmt(dS)} мм", palette, palette.blue, true, showDivider = false)
                        }
                    }
                }
                QuickCalcMode.BOLT_CIRCLE -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WsNumberField("Ø центров (PCD)", pcdDia, { pcdDia = it }, "мм", palette, Modifier.weight(1.2f))
                            WsNumberField("Кол-во", pcdN, { pcdN = it.filter { c -> c.isDigit() } }, "шт", palette, Modifier.weight(0.9f))
                            WsNumberField("Старт", pcdStart, { pcdStart = it }, "°", palette, Modifier.weight(0.9f), allowNegative = true)
                        }
                    }
                    val pcdRes = QuickCalcEngine.calcBoltCircle(parseWorkshopDouble(pcdDia) ?: 0.0, pcdN.toIntOrNull() ?: 0, parseWorkshopDouble(pcdStart) ?: 0.0)
                    if (pcdRes == null) {
                        WsCard(palette) { Text("Укажите диаметр PCD > 0 и количество отверстий от 2 до 72.", fontSize = 13.sp, color = palette.orange) }
                    }
                    pcdRes?.let { res ->
                        WsCard(palette) {
                            WsKeyValueRow("Шаг угла", "${MathEvaluator.formatNumber(res.stepAngleDeg, 2)}°", palette)
                            WsKeyValueRow("Хорда между соседними", "${wsFmt(res.chordMm)} мм", palette, palette.accent, true)
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth()) {
                                Text("#", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary, modifier = Modifier.weight(0.5f))
                                Text("Угол", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                                Text("X, мм", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                                Text("Y, мм", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                            }
                            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))
                            res.holes.forEach { h ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                    Text("${h.index}", fontSize = 13.sp, color = palette.textMuted, modifier = Modifier.weight(0.5f))
                                    Text("${MathEvaluator.formatNumber(h.angleDeg, 1)}°", fontSize = 13.sp, color = palette.textSecondary, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                                    Text(wsFmt(h.xMm), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                                    Text(wsFmt(h.yMm), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                                }
                            }
                        }
                    }
                }
                QuickCalcMode.CUTTING_POWER -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Диаметр (D)", cpDia, { cpDia = it }, "мм", palette, Modifier.weight(1f))
                            WsNumberField("Скорость Vc", cpVc, { cpVc = it }, "м/мин", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Глубина (ap)", cpAp, { cpAp = it }, "мм", palette, Modifier.weight(1f))
                            WsNumberField("Подача (f)", cpFeed, { cpFeed = it }, "мм/об", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        WsNumberField("Сила резания kc (сталь ≈ 2100, Al ≈ 800)", cpKc, { cpKc = it }, "Н/мм²", palette)
                    }
                    QuickCalcEngine.calcCuttingPower(parseWorkshopDouble(cpDia) ?: 0.0, parseWorkshopDouble(cpVc) ?: 0.0, parseWorkshopDouble(cpAp) ?: 0.0, parseWorkshopDouble(cpFeed) ?: 0.0, parseWorkshopDouble(cpKc) ?: 2100.0)?.let { res ->
                        WsCard(palette) {
                            WsKeyValueRow("Обороты шпинделя (n)", "${res.rpm.roundToInt()} об/мин", palette, palette.accent, true)
                            WsKeyValueRow("Съём металла (Q)", "${MathEvaluator.formatNumber(res.mrrCm3Min, 1)} см³/мин", palette, boldValue = true)
                            WsKeyValueRow("Мощность (кВт, η=0.8)", "${MathEvaluator.formatNumber(res.powerKw, 2)} кВт", palette, palette.orange, true, showDivider = false)
                        }
                    }
                }
                QuickCalcMode.DRILL_POINT -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Диаметр сверла (D)", dpDia, { dpDia = it }, "мм", palette, Modifier.weight(1f))
                            WsNumberField("Цилиндр. глубина", dpDepth, { dpDepth = it }, "мм", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        WsNumberField("Угол заточки сверла", dpAng, { dpAng = it }, "°", palette)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("118", "130", "135", "140").forEach { a ->
                                WsChip("$a°", dpAng == a, palette, { dpAng = a }, Modifier.weight(1f))
                            }
                        }
                    }
                    QuickCalcEngine.calcDrillPoint(parseWorkshopDouble(dpDia) ?: 0.0, parseWorkshopDouble(dpAng) ?: 118.0, parseWorkshopDouble(dpDepth) ?: 0.0)?.let { res ->
                        WsCard(palette) {
                            WsKeyValueRow("Высота конуса сверла (заход)", "${wsFmt(res.tipLengthMm)} мм", palette, palette.blue, true)
                            WsKeyValueRow("Полная глубина сверления Z", "Z−${wsFmt(res.totalDepthMm)} мм", palette, palette.accent, true, showDivider = false)
                        }
                    }
                }
                QuickCalcMode.RIGHT_TRIANGLE -> WorkshopTriangleCalculator(palette)
                QuickCalcMode.CUTTING_SPEED, QuickCalcMode.FEED_CONVERSION,
                QuickCalcMode.THERMAL_EXPANSION, QuickCalcMode.THREAD_LEAD -> WorkshopAdditionalCalc(mode, palette)
                QuickCalcMode.MILLING_FEED -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Ø фрезы (D)", mlDia, { mlDia = it }, "мм", palette, Modifier.weight(1f))
                            WsNumberField("Скорость Vc", mlVc, { mlVc = it }, "м/мин", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Число зубьев (z)", mlZ, { mlZ = it.filter { c -> c.isDigit() } }, "шт", palette, Modifier.weight(1f))
                            WsNumberField("Подача на зуб fz", mlFz, { mlFz = it }, "мм/з", palette, Modifier.weight(1f))
                        }
                    }
                    QuickCalcEngine.calcMillingFeed(parseWorkshopDouble(mlDia) ?: 0.0, parseWorkshopDouble(mlVc) ?: 0.0, mlZ.toIntOrNull() ?: 0, parseWorkshopDouble(mlFz) ?: 0.0)?.let { res ->
                        WsCard(palette) {
                            WsKeyValueRow("Обороты шпинделя (S)", "${res.rpm.roundToInt()} об/мин", palette, palette.accent, true)
                            WsKeyValueRow("Минутная подача (F / Vf)", "${res.tableFeedMmMin.roundToInt()} мм/мин", palette, palette.blue, true)
                            WsKeyValueRow("Подача на оборот (f)", "${wsFmt(res.feedPerRevMm)} мм/об", palette, showDivider = false)
                        }
                    }
                }
                QuickCalcMode.ARC_CHORD -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Радиус дуги (R)", arcR, { arcR = it }, "мм", palette, Modifier.weight(1f))
                            WsNumberField("Центральный угол", arcAng, { arcAng = it }, "°", palette, Modifier.weight(1f))
                        }
                    }
                    val arcRes = QuickCalcEngine.calcArcChord(parseWorkshopDouble(arcR) ?: 0.0, parseWorkshopDouble(arcAng) ?: 0.0)
                    if (arcRes == null) {
                        WsCard(palette) { Text("Укажите радиус R > 0 и центральный угол от 0,1° до 359,9°.", fontSize = 13.sp, color = palette.orange) }
                    }
                    arcRes?.let { res ->
                        WsCard(palette) {
                            WsKeyValueRow("Длина хорды (L)", "${wsFmt(res.chordMm)} мм", palette, palette.accent, true)
                            WsKeyValueRow("Длина дуги", "${wsFmt(res.arcLengthMm)} мм", palette, palette.blue, true)
                            WsKeyValueRow("Стрелка сегмента (h)", "${wsFmt(res.sagittaHeightMm)} мм", palette, showDivider = false)
                        }
                    }
                }
                QuickCalcMode.HARDNESS_CONV -> {
                    WsCard(palette) {
                        WsNumberField("Твёрдость по Роквеллу (20–68 HRC)", hrcStr, { hrcStr = it }, "HRC", palette)
                    }
                    val res = QuickCalcEngine.convertFromHrc(parseWorkshopDouble(hrcStr) ?: 0.0)
                    if (res != null) {
                        WsCard(palette) {
                            WsKeyValueRow("Бринелль (HB)", "${res.hb.roundToInt()} HB", palette, palette.accent, true)
                            WsKeyValueRow("Виккерс (HV)", "${res.hv.roundToInt()} HV", palette, palette.blue, true)
                            WsKeyValueRow("Предел прочности σв (ориентир)", "≈ ${res.tensileMpa.roundToInt()} МПа", palette, showDivider = false)
                        }
                    } else {
                        WsCard(palette) { Text("Введите твёрдость в рабочем диапазоне таблицы ASTM E140: от 20 до 68 HRC.", fontSize = 13.sp, color = palette.orange) }
                    }
                }
                QuickCalcMode.BATCH_TIME -> {
                    WsCard(palette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Цикл программы", btCycle, { btCycle = it }, "сек", palette, Modifier.weight(1f))
                            WsNumberField("Смена детали", btLoad, { btLoad = it }, "сек", palette, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Партия", btQty, { btQty = it.filter { c -> c.isDigit() } }, "шт", palette, Modifier.weight(1f))
                            WsNumberField("Наладка", btSetup, { btSetup = it }, "мин", palette, Modifier.weight(1f))
                        }
                    }
                    QuickCalcEngine.calcBatchTime(parseWorkshopDouble(btCycle) ?: 0.0, parseWorkshopDouble(btLoad) ?: 0.0, btQty.toIntOrNull() ?: 0, parseWorkshopDouble(btSetup) ?: 0.0)?.let { res ->
                        WsCard(palette) {
                            WsKeyValueRow("Общее время партии", "${res.hours} ч ${res.remMinutes} мин", palette, palette.accent, true)
                            WsKeyValueRow("Всего в минутах", "${MathEvaluator.formatNumber(res.totalMinutes, 1)} мин", palette)
                            WsKeyValueRow("Производительность", "${MathEvaluator.formatNumber(res.partsPerHour, 1)} шт/час", palette, palette.blue, true, showDivider = false)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
