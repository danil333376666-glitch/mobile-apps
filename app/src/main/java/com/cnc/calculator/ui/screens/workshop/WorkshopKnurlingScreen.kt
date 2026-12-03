package com.cnc.calculator.ui.screens.workshop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import com.cnc.calculator.ui.theme.AppThemeState
import com.cnc.calculator.logic.*
import kotlin.math.abs

@Composable
fun WorkshopKnurlingScreen(isDarkTheme: Boolean) {
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDarkTheme, accentId) { workshopPalette(isDarkTheme) }

    var pattern by rememberSaveable { mutableStateOf(KnurlPattern.STRAIGHT) }
    var method by rememberSaveable { mutableStateOf(KnurlMethod.FORMING) }
    var diamondAngle by rememberSaveable { mutableDoubleStateOf(30.0) }
    var diamStr by rememberSaveable { mutableStateOf("20") }
    var pitchStr by rememberSaveable { mutableStateOf("0.8") }

    val targetDiam = parseWorkshopDouble(diamStr) ?: 0.0
    val pitch = parseWorkshopDouble(pitchStr) ?: 0.0

    val result = remember(pattern, method, targetDiam, pitch, diamondAngle) {
        KnurlingEngine.calculate(pattern, method, targetDiam, pitch, diamondAngle)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KnurlPattern.entries.forEach { pat ->
                WsChip(
                    text = pat.title,
                    selected = pattern == pat,
                    palette = palette,
                    onClick = { pattern = pat },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        WsCard(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WsNumberField(
                    label = "Желаемый Ø детали",
                    value = diamStr,
                    onValueChange = { diamStr = it },
                    unit = "мм",
                    palette = palette,
                    modifier = Modifier.weight(1.1f)
                )
                WsNumberField(
                    label = "Шаг ролика (P)",
                    value = pitchStr,
                    onValueChange = { pitchStr = it },
                    unit = "мм",
                    palette = palette,
                    modifier = Modifier.weight(0.9f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Стандартные шаги (DIN 82 / ГОСТ):", fontSize = 12.sp, color = palette.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KnurlingEngine.standardPitches.forEach { p ->
                    val pText = MathEvaluator.formatNumber(p, 2)
                    WsChip(
                        text = pText,
                        selected = abs(pitch - p) < 1e-4,
                        palette = palette,
                        onClick = { pitchStr = pText }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KnurlMethod.entries.forEach { m ->
                    WsChip(
                        text = m.title,
                        selected = method == m,
                        palette = palette,
                        onClick = { method = m },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (pattern == KnurlPattern.DIAMOND) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Угол сетки:", fontSize = 12.5.sp, color = palette.textSecondary)
                    WsChip("30° (стандарт)", diamondAngle == 30.0, palette, { diamondAngle = 30.0 })
                    WsChip("45°", diamondAngle == 45.0, palette, { diamondAngle = 45.0 })
                }
            }
        }

        if (result != null) {
            val ideal = result.idealVariant
            val diffTarget = ideal.finishedDiameterMm - result.targetDiameterMm
            val diffSign = if (diffTarget >= 0.0) "+" else "−"

            WsCard(palette = palette) {
                Text(
                    text = "Идеальный диаметр проточки (точное попадание в зуб)",
                    fontSize = 12.5.sp,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "Ø ${wsFmt(ideal.blankDiameterMm)} мм",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.blue.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Z = ${ideal.teethCount} зуб.",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.blue
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                WsKeyValueRow(
                    label = "Итоговый Ø после накатки",
                    value = "Ø ${MathEvaluator.formatNumber(ideal.finishedDiameterMm, 3)} мм ($diffSign${MathEvaluator.formatNumber(abs(diffTarget), 2)})",
                    palette = palette,
                    boldValue = true
                )
                WsKeyValueRow(
                    label = "Шаг диаметра на 1 зуб (Pt / π)",
                    value = "${MathEvaluator.formatNumber(result.diameterStepPerToothMm, 3)} мм",
                    palette = palette
                )
                WsKeyValueRow(
                    label = "Подъём металла / Окружной шаг Pt",
                    value = "+${MathEvaluator.formatNumber(result.diameterRiseMm, 2)} мм / ${MathEvaluator.formatNumber(result.effectiveCircumferentialPitchMm, 3)} мм",
                    palette = palette,
                    showDivider = false
                )
            }

            WsCard(palette = palette) {
                Text(
                    text = "Сетка диаметров проточки (+2 / Идеал / −5)",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Каждая строка даёт целое число зубьев Z — без двоения и смазывания рисунка",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("Шаг", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(0.75f))
                    Text("Z", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(0.55f), textAlign = TextAlign.Center)
                    Text("Ø проточки", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(1.25f), textAlign = TextAlign.End)
                    Text("Ø после", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(1.05f), textAlign = TextAlign.End)
                }
                HorizontalDivider(color = palette.border)
                result.variants.forEach { v ->
                    val bg = if (v.isIdeal) palette.accentSoft else Color.Transparent
                    val stepTag = when {
                        v.isIdeal -> "Идеал"
                        v.offsetSteps > 0 -> "+${v.offsetSteps}"
                        else -> "${v.offsetSteps}"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .then(
                                if (v.isIdeal) Modifier.border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stepTag,
                            fontSize = 13.sp,
                            fontWeight = if (v.isIdeal) FontWeight.Bold else FontWeight.SemiBold,
                            color = when {
                                v.isIdeal -> palette.accent
                                v.offsetSteps > 0 -> palette.blue
                                else -> palette.textSecondary
                            },
                            modifier = Modifier.weight(0.75f)
                        )
                        Text(
                            text = "${v.teethCount}",
                            fontSize = 13.sp,
                            fontWeight = if (v.isIdeal) FontWeight.Bold else FontWeight.Normal,
                            color = if (v.isIdeal) palette.blue else palette.textSecondary,
                            modifier = Modifier.weight(0.55f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${wsFmt(v.blankDiameterMm)} мм",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (v.isIdeal) palette.accent else palette.textPrimary,
                            modifier = Modifier.weight(1.25f),
                            textAlign = TextAlign.End
                        )
                        Text(
                            text = "${MathEvaluator.formatNumber(v.finishedDiameterMm, 2)} мм",
                            fontSize = 13.sp,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1.05f),
                            textAlign = TextAlign.End
                        )
                    }
                    HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 0.6.dp)
                }
            }
        } else {
            WsCard(palette = palette) {
                Text(
                    text = "Введите диаметр детали (> 0,5 мм) и шаг ролика (> 0,05 мм) для расчёта накатки.",
                    fontSize = 13.sp,
                    color = palette.orange
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
