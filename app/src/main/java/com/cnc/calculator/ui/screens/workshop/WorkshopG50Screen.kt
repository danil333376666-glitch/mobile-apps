package com.cnc.calculator.ui.screens.workshop

import androidx.compose.foundation.background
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
import com.cnc.calculator.logic.G50Result
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.logic.WorkshopG50Logic

private enum class G50Tab(val title: String) {
    CALC("Расчёт"),
    PICK("Подбор")
}

@Composable
fun WorkshopG50Screen(isDarkTheme: Boolean) {
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDarkTheme, accentId) { workshopPalette(isDarkTheme) }

    var activeTab by rememberSaveable { mutableStateOf(G50Tab.CALC) }

    var maxRpmStr by rememberSaveable { mutableStateOf(AppThemeState.defaultSpindleMaxRpm.toString()) }
    var vcStr by rememberSaveable { mutableStateOf("240") }
    var diamStr by rememberSaveable { mutableStateOf("130") }

    var pickDiamStr by rememberSaveable { mutableStateOf("80") }
    var pickRpmStr by rememberSaveable { mutableStateOf("800") }
    var pickMaxRpmStr by rememberSaveable { mutableStateOf(AppThemeState.defaultSpindleMaxRpm.toString()) }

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
            G50Tab.entries.forEach { tab ->
                WsChip(
                    text = tab.title,
                    selected = activeTab == tab,
                    palette = palette,
                    onClick = { activeTab = tab },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (activeTab) {
            G50Tab.CALC -> {
                val maxRpm = parseWorkshopDouble(maxRpmStr) ?: 0.0
                val vc = parseWorkshopDouble(vcStr) ?: 0.0
                val diam = parseWorkshopDouble(diamStr) ?: 0.0
                val result = remember(maxRpm, vc, diam) {
                    WorkshopG50Logic.calculate(maxRpm, vc, diam)
                }

                WsCard(palette = palette) {
                    Text(
                        text = "Параметры шпинделя (G50 / G96)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    WsNumberField(
                        label = "Макс. обороты G50 (S max)",
                        value = maxRpmStr,
                        onValueChange = { maxRpmStr = it },
                        unit = "об/мин",
                        palette = palette
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WsNumberField(
                            label = "Скорость резания (Vc)",
                            value = vcStr,
                            onValueChange = { vcStr = it },
                            unit = "м/мин",
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                        WsNumberField(
                            label = "Диаметр детали (D)",
                            value = diamStr,
                            onValueChange = { diamStr = it },
                            unit = "мм",
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (result != null) {
                    G50ResultSummaryCard(result, palette)
                    G50DiameterTableCard(result, palette)
                } else {
                    WsCard(palette = palette) {
                        Text(
                            text = "Введите положительные значения для G50 (S max), скорости резания Vc и диаметра детали D.",
                            fontSize = 13.sp,
                            color = palette.orange
                        )
                    }
                }
            }

            G50Tab.PICK -> {
                val pDiam = parseWorkshopDouble(pickDiamStr) ?: 0.0
                val pRpm = parseWorkshopDouble(pickRpmStr) ?: 0.0
                val pMax = parseWorkshopDouble(pickMaxRpmStr) ?: 0.0
                val pickRes = remember(pDiam, pRpm, pMax) {
                    WorkshopG50Logic.pickByTargetRpm(pDiam, pRpm, pMax)
                }

                WsCard(palette = palette) {
                    Text(
                        text = "Подбор скорости резания под нужные обороты",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Укажите диаметр и желаемые обороты на нём — калькулятор подберёт нужную Vc для G96",
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WsNumberField(
                            label = "Диаметр (D)",
                            value = pickDiamStr,
                            onValueChange = { pickDiamStr = it },
                            unit = "мм",
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                        WsNumberField(
                            label = "Нужные обороты",
                            value = pickRpmStr,
                            onValueChange = { pickRpmStr = it },
                            unit = "об/мин",
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    WsNumberField(
                        label = "Лимит шпинделя G50 (S max)",
                        value = pickMaxRpmStr,
                        onValueChange = { pickMaxRpmStr = it },
                        unit = "об/мин",
                        palette = palette
                    )
                }

                if (pickRes != null) {
                    WsCard(palette = palette) {
                        Text(
                            text = "Нужная скорость резания (Vc / S для G96)",
                            fontSize = 12.5.sp,
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "S${WorkshopG50Logic.formatRpm(pickRes.requiredVc)} (${MathEvaluator.formatNumber(pickRes.requiredVc, 1)} м/мин)",
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )

                        if (pickRes.isDesiredExceedingG50) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.orange.copy(alpha = 0.14f))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Внимание: желаемые ${WorkshopG50Logic.formatRpm(pickRes.desiredRpm)} об/мин выше лимита G50 S${WorkshopG50Logic.formatRpm(pickRes.maxRpm)}! Увеличьте лимит G50 минимум до S${WorkshopG50Logic.formatRpm(pickRes.desiredRpm)}.",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.orange
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = palette.border)
                        Spacer(modifier = Modifier.height(6.dp))

                        WsKeyValueRow(
                            label = "Обороты на Ø${MathEvaluator.formatNumber(pickRes.targetDiameterMm, 1)} мм",
                            value = "${WorkshopG50Logic.formatRpm(pickRes.g50Summary.actualRpmAtD)} об/мин",
                            palette = palette,
                            boldValue = true
                        )
                        WsKeyValueRow(
                            label = "Порог выхода на G50 S${WorkshopG50Logic.formatRpm(pickRes.maxRpm)}",
                            value = "Ø ${MathEvaluator.formatNumber(pickRes.g50Summary.transitionDiameterMm, 2)} мм",
                            palette = palette,
                            valueColor = palette.blue,
                            boldValue = true,
                            showDivider = false
                        )
                    }

                    G50DiameterTableCard(pickRes.g50Summary, palette)
                } else {
                    WsCard(palette = palette) {
                        Text(
                            text = "Введите положительные диаметр детали, желаемые обороты и лимит шпинделя G50.",
                            fontSize = 13.sp,
                            color = palette.orange
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun G50ResultSummaryCard(result: G50Result, palette: WorkshopPalette) {
    WsCard(palette = palette) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Обороты на Ø${MathEvaluator.formatNumber(result.startDiameterMm, 2)} мм",
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${WorkshopG50Logic.formatRpm(result.actualRpmAtD)} об/мин",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (result.isClampedAtD) palette.orange else palette.accent
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (result.isClampedAtD) palette.orange.copy(alpha = 0.16f)
                        else palette.accentSoft
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (result.isClampedAtD) "Лимит G50" else "Режим G96",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (result.isClampedAtD) palette.orange else palette.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.border)
        Spacer(modifier = Modifier.height(8.dp))

        WsKeyValueRow(
            label = "Диаметр перехода (порог G50)",
            value = "Ø ${wsFmt(result.transitionDiameterMm)} мм",
            palette = palette,
            valueColor = palette.blue,
            boldValue = true
        )
        WsKeyValueRow(
            label = "Расчётные без лимита на Ø${MathEvaluator.formatNumber(result.startDiameterMm, 1)}",
            value = "${WorkshopG50Logic.formatRpm(result.calculatedRpmAtD)} об/мин",
            palette = palette
        )
        WsKeyValueRow(
            label = "Фактическая Vc на Ø${MathEvaluator.formatNumber(result.startDiameterMm, 1)}",
            value = "${MathEvaluator.formatNumber(result.actualVcAtD, 1)} м/мин",
            palette = palette,
            showDivider = false
        )

        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.cardAlt)
                .padding(11.dp)
        ) {
            val dTrans = MathEvaluator.formatNumber(result.transitionDiameterMm, 2)
            val sMax = WorkshopG50Logic.formatRpm(result.maxRpm)
            val msg = if (result.startDiameterMm > result.transitionDiameterMm) {
                "При движении от Ø${MathEvaluator.formatNumber(result.startDiameterMm, 1)} к центру обороты плавно растут с ${WorkshopG50Logic.formatRpm(result.actualRpmAtD)} до $sMax об/мин. На Ø$dTrans мм шпиндель упирается в потолок G50 S$sMax, а ниже Ø$dTrans мм держит ровно $sMax об/мин."
            } else {
                "На Ø${MathEvaluator.formatNumber(result.startDiameterMm, 1)} мм обороты уже упёрлись в потолок G50 S$sMax. Изменение оборотов начнётся только при диаметре выше Ø$dTrans мм."
            }
            Text(
                text = msg,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = palette.textPrimary
            )
        }
    }
}

@Composable
private fun G50DiameterTableCard(result: G50Result, palette: WorkshopPalette) {
    WsCard(palette = palette) {
        Text(
            text = "Как меняются обороты по диаметру",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Text("Ø, мм", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(1.1f))
            Text("Обороты", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
            Text("Vc факт", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("Режим", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
        }
        HorizontalDivider(color = palette.border)
        result.steps.forEach { step ->
            val rowBg = if (step.isTransitionPoint) palette.blue.copy(alpha = 0.13f) else Color.Transparent
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(rowBg)
                    .padding(horizontal = 4.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (step.isTransitionPoint) "★ ${MathEvaluator.formatNumber(step.diameterMm, 2)}" else MathEvaluator.formatNumber(step.diameterMm, 1),
                    fontSize = 13.5.sp,
                    fontWeight = if (step.isTransitionPoint) FontWeight.Bold else FontWeight.Medium,
                    color = if (step.isTransitionPoint) palette.blue else palette.textPrimary,
                    modifier = Modifier.weight(1.1f)
                )
                Text(
                    text = WorkshopG50Logic.formatRpm(step.actualRpm),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (step.isClampedByG50) palette.orange else palette.textPrimary,
                    modifier = Modifier.weight(1.1f),
                    textAlign = TextAlign.End
                )
                Text(
                    text = "${MathEvaluator.formatNumber(step.actualVc, 0)} м/м",
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End
                )
                Text(
                    text = if (step.isTransitionPoint) "Порог" else if (step.isClampedByG50) "G50" else "G96",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        step.isTransitionPoint -> palette.blue
                        step.isClampedByG50 -> palette.orange
                        else -> palette.accent
                    },
                    modifier = Modifier.weight(0.9f),
                    textAlign = TextAlign.End
                )
            }
            HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 0.6.dp)
        }
    }
}
