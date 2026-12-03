package com.cnc.calculator.ui.screens.workshop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cnc.calculator.ui.theme.AppThemeState
import com.cnc.calculator.logic.*
import com.cnc.calculator.ui.components.BackChevronIcon
import com.cnc.calculator.ui.components.SettingsGearIcon
import com.cnc.calculator.ui.theme.AccentRed

@Composable
fun WorkshopTolerancesScreen(
    isDarkTheme: Boolean,
    onExitModule: () -> Unit = {}
) {
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDarkTheme, accentId) { workshopPalette(isDarkTheme) }

    var stdMode by rememberSaveable { mutableStateOf(ToleranceStandardMode.NONE_ESDP) }
    var showStandardSettings by remember { mutableStateOf(false) }

    var nominalStr by rememberSaveable { mutableStateOf("20") }
    var esdpTarget by rememberSaveable { mutableStateOf(EsdpTargetMode.HOLE) }
    var holeLetter by rememberSaveable { mutableStateOf("H") }
    var holeGrade by rememberSaveable { mutableIntStateOf(7) }
    var shaftLetter by rememberSaveable { mutableStateOf("g") }
    var shaftGrade by rememberSaveable { mutableIntStateOf(6) }
    var pickerDialogForHole by remember { mutableStateOf<Boolean?>(null) }

    var gostDimType by rememberSaveable { mutableStateOf(Gost30893DimType.LINEAR) }
    var gostClass by rememberSaveable { mutableStateOf(Gost30893Class.M) }

    var ostElement by rememberSaveable { mutableStateOf(OstElementType.HOLE) }
    var ostGrade by rememberSaveable { mutableIntStateOf(14) }

    val nominal = parseWorkshopDouble(nominalStr) ?: 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        // Top Header with Settings Gear (GOST/OST hidden inside Settings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.card)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onExitModule),
                contentAlignment = Alignment.Center
            ) { BackChevronIcon(color = palette.textPrimary, modifier = Modifier.size(22.dp)) }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Допуски", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                if (stdMode != ToleranceStandardMode.NONE_ESDP) {
                    Text(stdMode.title, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = palette.accent)
                }
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (stdMode != ToleranceStandardMode.NONE_ESDP) palette.accentSoft else Color.Transparent)
                    .clickable { showStandardSettings = true },
                contentAlignment = Alignment.Center
            ) {
                SettingsGearIcon(
                    color = if (stdMode != ToleranceStandardMode.NONE_ESDP) palette.accent else palette.textPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        HorizontalDivider(color = palette.border, thickness = 1.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // 1. Clean Input Card
            WsCard(palette = palette, contentPadding = PaddingValues(13.dp)) {
                if (stdMode == ToleranceStandardMode.NONE_ESDP) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EsdpTargetMode.entries.forEach { t ->
                            WsChip(t.title, esdpTarget == t, palette, { esdpTarget = t }, Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        WsNumberField(
                            label = "Размер (0,1–3150)",
                            value = nominalStr,
                            onValueChange = { nominalStr = it },
                            unit = "мм",
                            palette = palette,
                            modifier = Modifier.weight(1.15f)
                        )
                        if (esdpTarget == EsdpTargetMode.HOLE || esdpTarget == EsdpTargetMode.FIT) {
                            ToleranceFieldButton(
                                label = "Отверстие",
                                value = "$holeLetter$holeGrade",
                                accent = palette.accent,
                                palette = palette,
                                onClick = { pickerDialogForHole = true },
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                        if (esdpTarget == EsdpTargetMode.SHAFT || esdpTarget == EsdpTargetMode.FIT) {
                            ToleranceFieldButton(
                                label = "Вал",
                                value = "$shaftLetter$shaftGrade",
                                accent = palette.blue,
                                palette = palette,
                                onClick = { pickerDialogForHole = false },
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                    val presets = when (esdpTarget) {
                        EsdpTargetMode.HOLE -> listOf("H7", "H8", "H9", "H11", "H14", "JS7", "K7", "M7", "P7")
                        EsdpTargetMode.SHAFT -> listOf("g6", "h6", "h7", "h8", "h9", "h14", "f7", "k6", "js6", "p6")
                        EsdpTargetMode.FIT -> listOf("H7/g6", "H7/h6", "H7/f7", "H8/e8", "H7/js6", "H7/k6", "H7/m6", "H7/p6", "H7/s6")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            val isCur = when (esdpTarget) {
                                EsdpTargetMode.HOLE -> preset == "$holeLetter$holeGrade"
                                EsdpTargetMode.SHAFT -> preset == "$shaftLetter$shaftGrade"
                                EsdpTargetMode.FIT -> preset == "$holeLetter$holeGrade/$shaftLetter$shaftGrade"
                            }
                            WsChip(preset, isCur, palette, onClick = {
                                when (esdpTarget) {
                                    EsdpTargetMode.HOLE -> {
                                        holeLetter = preset.takeWhile { it.isLetter() }
                                        holeGrade = preset.dropWhile { it.isLetter() }.toIntOrNull() ?: 7
                                    }
                                    EsdpTargetMode.SHAFT -> {
                                        shaftLetter = preset.takeWhile { it.isLetter() }
                                        shaftGrade = preset.dropWhile { it.isLetter() }.toIntOrNull() ?: 6
                                    }
                                    EsdpTargetMode.FIT -> {
                                        val parts = preset.split("/")
                                        if (parts.size == 2) {
                                            holeLetter = parts[0].takeWhile { it.isLetter() }
                                            holeGrade = parts[0].dropWhile { it.isLetter() }.toIntOrNull() ?: 7
                                            shaftLetter = parts[1].takeWhile { it.isLetter() }
                                            shaftGrade = parts[1].dropWhile { it.isLetter() }.toIntOrNull() ?: 6
                                        }
                                    }
                                }
                            })
                        }
                    }
                } else if (stdMode == ToleranceStandardMode.GOST_30893_1) {
                    val lbl = if (gostDimType == Gost30893DimType.ANGLE) "Короткая сторона угла" else "Номинальный размер"
                    WsNumberField(lbl, nominalStr, { nominalStr = it }, "мм", palette)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Gost30893DimType.entries.forEach { dt ->
                            val short = when (dt) {
                                Gost30893DimType.LINEAR -> "Линейный"
                                Gost30893DimType.CHAMFER_RADIUS -> "Фаска / R"
                                Gost30893DimType.ANGLE -> "Угол"
                            }
                            WsChip(short, gostDimType == dt, palette, { gostDimType = dt }, Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Gost30893Class.entries.forEach { cl ->
                            WsChip("${cl.code} (${cl.title.substringAfter("— ").take(5)}.)", gostClass == cl, palette, { gostClass = cl }, Modifier.weight(1f))
                        }
                    }
                } else {
                    val allowedGrades = if (stdMode == ToleranceStandardMode.OST_1_02578_86) listOf(12, 14, 16) else listOf(12, 14, 15)
                    if (ostGrade !in allowedGrades) ostGrade = 14
                    WsNumberField("Номинальный размер (0,1–3150)", nominalStr, { nominalStr = it }, "мм", palette)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OstElementType.entries.forEach { el ->
                            WsChip(el.title, ostElement == el, palette, { ostElement = el }, Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        allowedGrades.forEach { g ->
                            WsChip("IT$g", ostGrade == g, palette, { ostGrade = g }, Modifier.weight(1f))
                        }
                    }
                }
            }

            // 2. Practical CNC Result Cards (Zero confusing abstract graphs!)
            when (stdMode) {
                ToleranceStandardMode.NONE_ESDP -> {
                    when (esdpTarget) {
                        EsdpTargetMode.HOLE -> {
                            val res = remember(nominal, holeLetter, holeGrade) {
                                ToleranceEngine.calculateHole(nominal, holeLetter, holeGrade)
                            }
                            ToleranceHeroResultCard(res, "Отверстие", isHole = true, palette = palette)
                        }
                        EsdpTargetMode.SHAFT -> {
                            val res = remember(nominal, shaftLetter, shaftGrade) {
                                ToleranceEngine.calculateShaft(nominal, shaftLetter, shaftGrade)
                            }
                            ToleranceHeroResultCard(res, "Вал", isHole = false, palette = palette)
                        }
                        EsdpTargetMode.FIT -> {
                            val fit = remember(nominal, holeLetter, holeGrade, shaftLetter, shaftGrade) {
                                ToleranceEngine.calculateFit(nominal, holeLetter, holeGrade, shaftLetter, shaftGrade)
                            }
                            if (fit != null) {
                                WsCard(palette = palette) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ø${MathEvaluator.formatNumber(nominal, 3)} $holeLetter$holeGrade/$shaftLetter$shaftGrade",
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(palette.accentSoft)
                                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                        ) {
                                            Text(fit.fitType, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    val minClrLabel = if (fit.minClearanceUm >= 0.0) "Минимальный зазор" else "Максимальный натяг"
                                    val maxClrLabel = if (fit.maxClearanceUm >= 0.0) "Максимальный зазор" else "Минимальный натяг"
                                    WsKeyValueRow(
                                        label = maxClrLabel,
                                        value = "${ToleranceEngine.formatDeviationMm(fit.maxClearanceUm)} мм (${MathEvaluator.formatNumber(fit.maxClearanceUm, 1)} мкм)",
                                        palette = palette,
                                        valueColor = palette.accent,
                                        boldValue = true
                                    )
                                    WsKeyValueRow(
                                        label = minClrLabel,
                                        value = "${ToleranceEngine.formatDeviationMm(fit.minClearanceUm)} мм (${MathEvaluator.formatNumber(fit.minClearanceUm, 1)} мкм)",
                                        palette = palette,
                                        valueColor = palette.blue,
                                        boldValue = true,
                                        showDivider = false
                                    )
                                }
                                ToleranceHeroResultCard(fit.hole, "Отверстие $holeLetter$holeGrade", isHole = true, palette = palette)
                                ToleranceHeroResultCard(fit.shaft, "Вал $shaftLetter$shaftGrade", isHole = false, palette = palette)
                            } else {
                                ToleranceInvalidCard(palette)
                            }
                        }
                    }
                }

                ToleranceStandardMode.GOST_30893_1 -> {
                    val res = remember(gostDimType, gostClass, nominal) {
                        ToleranceEngine.calculateGost30893(gostDimType, gostClass, nominal)
                    }
                    if (res != null) {
                        WsCard(palette = palette) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("ГОСТ 30893.1 • класс «${res.accuracyClass.code}»", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text(res.rangeLabel, fontSize = 12.sp, color = palette.textSecondary)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (res.angleDeviationText != null) {
                                Text(res.angleDeviationText, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                            } else if (res.deviationMm != null && res.minMm != null && res.maxMm != null) {
                                Text("±${MathEvaluator.formatNumber(res.deviationMm, 3)} мм", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                Spacer(modifier = Modifier.height(10.dp))
                                CncPassFailStrip(
                                    minText = MathEvaluator.formatNumber(res.minMm, 3),
                                    midText = MathEvaluator.formatNumber(res.nominalMm, 3),
                                    maxText = MathEvaluator.formatNumber(res.maxMm, 3),
                                    palette = palette
                                )
                            }
                            if (res.note.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(res.note, fontSize = 12.sp, color = palette.orange)
                            }
                        }
                    }
                }

                ToleranceStandardMode.OST_1_02578_86,
                ToleranceStandardMode.OST_4G0_070_014 -> {
                    val res = remember(stdMode, ostElement, ostGrade, nominal) {
                        ToleranceEngine.calculateOst(stdMode, ostElement, ostGrade, nominal)
                    }
                    ToleranceHeroResultCard(res, stdMode.title, isHole = (ostElement != OstElementType.SHAFT), palette = palette)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    // Settings Dialog for Standards
    if (showStandardSettings) {
        Dialog(onDismissRequest = { showStandardSettings = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Стандарт допусков", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                ToleranceStandardMode.entries.forEach { mode ->
                    val chosen = mode == stdMode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (chosen) palette.accentSoft else Color.Transparent)
                            .clickable { stdMode = mode; showStandardSettings = false }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = chosen,
                            onClick = { stdMode = mode; showStandardSettings = false },
                            colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = palette.textSecondary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.title, fontSize = 15.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium, color = palette.textPrimary)
                            Text(mode.description, fontSize = 12.sp, lineHeight = 16.sp, color = palette.textSecondary)
                        }
                    }
                }
            }
        }
    }

    pickerDialogForHole?.let { isHole ->
        ToleranceFieldGridDialog(
            isHole = isHole,
            currentLetter = if (isHole) holeLetter else shaftLetter,
            currentGrade = if (isHole) holeGrade else shaftGrade,
            palette = palette,
            onApply = { l, g ->
                if (isHole) { holeLetter = l; holeGrade = g } else { shaftLetter = l; shaftGrade = g }
                pickerDialogForHole = null
            },
            onDismiss = { pickerDialogForHole = null }
        )
    }
}

@Composable
private fun ToleranceFieldButton(
    label: String,
    value: String,
    accent: Color,
    palette: WorkshopPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.textSecondary)
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f))
                .border(1.5.dp, accent, RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = accent)
            Text("▾", fontSize = 14.sp, color = accent)
        }
    }
}

@Composable
private fun ToleranceHeroResultCard(
    res: ToleranceResult?,
    title: String,
    isHole: Boolean,
    palette: WorkshopPalette
) {
    if (res == null) {
        ToleranceInvalidCard(palette)
        return
    }
    val midShiftUm = (res.upperDevUm + res.lowerDevUm) * 0.5
    WsCard(palette = palette) {
        // Blueprint-style Nominal + Upper/Lower Deviation Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 12.sp, color = palette.textSecondary)
                Text(res.designation, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${ToleranceEngine.formatDeviationMm(res.upperDevUm)} мм",
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )
                Text(
                    text = "${ToleranceEngine.formatDeviationMm(res.lowerDevUm)} мм",
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.blue
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Crystal-Clear CNC Machinist Control Strip: БРАК (−) | ГОДНО (Цель ЧПУ) | БРАК (+)
        CncPassFailStrip(
            minText = MathEvaluator.formatNumber(res.minMm, 4),
            midText = MathEvaluator.formatNumber(res.midMm, 4),
            maxText = MathEvaluator.formatNumber(res.maxMm, 4),
            palette = palette
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.border)
        Spacer(modifier = Modifier.height(6.dp))

        WsKeyValueRow(
            label = "Сдвиг середины от номинала (в корректор)",
            value = "${ToleranceEngine.formatDeviationMm(midShiftUm)} мм",
            palette = palette,
            valueColor = palette.accent,
            boldValue = true
        )
        WsKeyValueRow(
            label = "Ширина допуска (IT)",
            value = "${MathEvaluator.formatNumber(res.toleranceUm / 1000.0, 4)} мм (${MathEvaluator.formatNumber(res.toleranceUm, 1)} мкм)",
            palette = palette,
            boldValue = true
        )
        WsKeyValueRow(
            label = if (isHole) "Проходной / Непроходной калибр" else "Непроходной / Проходной калибр",
            value = if (isHole) "ПР ${MathEvaluator.formatNumber(res.minMm, 3)} / НЕ ${MathEvaluator.formatNumber(res.maxMm, 3)}"
            else "НЕ ${MathEvaluator.formatNumber(res.minMm, 3)} / ПР ${MathEvaluator.formatNumber(res.maxMm, 3)}",
            palette = palette,
            showDivider = res.note.isNotEmpty()
        )
        if (res.note.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(res.note, fontSize = 12.sp, lineHeight = 17.sp, color = palette.textSecondary)
        }
    }
}

/**
 * Unmistakable Shop-Floor Pass/Fail & CNC Target Size Strip:
 * Instantly shows Reject-Low | OK Zone (Min — Target Mid — Max) | Reject-High
 */
@Composable
private fun CncPassFailStrip(
    minText: String,
    midText: String,
    maxText: String,
    palette: WorkshopPalette
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 3-zone visual bar: БРАК (−) | ГОДНО | БРАК (+)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.24f)
                    .fillMaxHeight()
                    .background(AccentRed.copy(alpha = if (palette.isDark) 0.28f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text("Брак −", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentRed)
            }
            Box(
                modifier = Modifier
                    .weight(0.52f)
                    .fillMaxHeight()
                    .background(palette.accent.copy(alpha = if (palette.isDark) 0.30f else 0.18f))
                    .border(1.2.dp, palette.accent, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("ГОДНО • $minText – $maxText", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.accent, maxLines = 1)
            }
            Box(
                modifier = Modifier
                    .weight(0.24f)
                    .fillMaxHeight()
                    .background(AccentRed.copy(alpha = if (palette.isDark) 0.28f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text("Брак +", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentRed)
            }
        }

        // Exact 3-column numerical limits directly underneath
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.cardAlt)
                .padding(vertical = 10.dp, horizontal = 8.dp)
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Минимум", fontSize = 11.5.sp, color = palette.textMuted)
                Text(minText, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Цель ЧПУ", fontSize = 11.5.sp, color = palette.accent, fontWeight = FontWeight.Bold)
                Text(midText, fontSize = 17.5.sp, fontWeight = FontWeight.Bold, color = palette.accent)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Максимум", fontSize = 11.5.sp, color = palette.textMuted)
                Text(maxText, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            }
        }
    }
}

@Composable
private fun ToleranceFieldGridDialog(
    isHole: Boolean,
    currentLetter: String,
    currentGrade: Int,
    palette: WorkshopPalette,
    onApply: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var letter by remember { mutableStateOf(currentLetter) }
    var grade by remember { mutableIntStateOf(currentGrade) }
    val letters = if (isHole) ToleranceEngine.holeLetters else ToleranceEngine.shaftLetters

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.bg)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = (if (isHole) "Поле отверстия: " else "Поле вала: ") + "$letter$grade",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text("✕", fontSize = 18.sp, color = palette.textSecondary, modifier = Modifier.clip(CircleShape).clickable(onClick = onDismiss).padding(6.dp))
            }

            Text("1. Основное отклонение", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                letters.chunked(7).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { l -> WsChip(l, letter == l, palette, { letter = l }, Modifier.weight(1f)) }
                        repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Text("2. Квалитет точности (IT)", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ToleranceEngine.grades.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { g -> WsChip("$g", grade == g, palette, { grade = g }, Modifier.weight(1f)) }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accent)
                    .clickable { onApply(letter, grade) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Выбрать $letter$grade", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun ToleranceInvalidCard(palette: WorkshopPalette) {
    WsCard(palette = palette) {
        Text(
            text = "Для указанного размера или сочетания поля допуска и квалитета табличное значение отсутствует (проверьте диапазон 0,1–3150 мм и допустимый квалитет).",
            fontSize = 13.sp,
            color = palette.orange,
            textAlign = TextAlign.Start
        )
    }
}
