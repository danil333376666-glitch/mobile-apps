package com.cnc.calculator.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.model.ButtonGlowStyle
import com.cnc.calculator.ui.theme.*

private data class SciKeyDef(
    val label: String,
    val tooltip: String,
    val action: () -> Unit
)

@Composable
fun ScientificKeypad(
    isRadians: Boolean,
    isSecondFunction: Boolean,
    isInteractive: () -> Boolean,
    rowHeight: Dp = 38.dp,
    rowSpacing: Dp = 6.dp,
    onToggleSecond: () -> Unit,
    onToggleAngle: () -> Unit,
    onFunction: (String) -> Unit,
    onToggleSign: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows: List<List<SciKeyDef>> = if (!isSecondFunction) {
        // Primary Engineering Menu (matching reference 10843.jpg)
        listOf(
            listOf(
                SciKeyDef("⇄", "Второе меню функций", onToggleSecond),
                SciKeyDef(
                    label = if (isRadians) "Rad" else "Deg",
                    tooltip = if (isRadians) "Радианы (нажмите для Градусов)" else "Градусы (нажмите для Радиан)",
                    action = onToggleAngle
                ),
                SciKeyDef("√", "Квадратный корень") { onFunction("√(") },
                SciKeyDef("|x|", "Модуль числа") { onFunction("abs(") }
            ),
            listOf(
                SciKeyDef("sin", "Синус") { onFunction("sin(") },
                SciKeyDef("cos", "Косинус") { onFunction("cos(") },
                SciKeyDef("tan", "Тангенс") { onFunction("tan(") },
                SciKeyDef("π", "Число Пи (3,14159...)") { onFunction("π") }
            ),
            listOf(
                SciKeyDef("ln", "Натуральный логарифм") { onFunction("ln(") },
                SciKeyDef("log", "Десятичный логарифм") { onFunction("log(") },
                SciKeyDef("1/x", "Обратное число (1 ÷ x)") { onFunction("1/x") },
                SciKeyDef("e", "Число Эйлера (2,71828...)") { onFunction("e") }
            ),
            listOf(
                SciKeyDef("eˣ", "Экспонента (e в степени x)") { onFunction("eˣ") },
                SciKeyDef("x²", "Возведение в квадрат") { onFunction("x²") },
                SciKeyDef("xʸ", "Возведение в степень") { onFunction("xʸ") },
                SciKeyDef("+/−", "Смена знака числа", onToggleSign)
            )
        )
    } else {
        // Secondary Engineering Menu (exact layout from reference 13794.jpg)
        listOf(
            listOf(
                SciKeyDef("⇄", "Основное меню функций", onToggleSecond),
                SciKeyDef(
                    label = if (isRadians) "Rad" else "Deg",
                    tooltip = if (isRadians) "Радианы (нажмите для Градусов)" else "Градусы (нажмите для Радиан)",
                    action = onToggleAngle
                ),
                SciKeyDef("∛", "Кубический корень") { onFunction("∛(") },
                SciKeyDef("2ˣ", "2 в степени x") { onFunction("2ˣ") }
            ),
            listOf(
                SciKeyDef("sin⁻¹", "Арксинус") { onFunction("sin⁻¹(") },
                SciKeyDef("cos⁻¹", "Арккосинус") { onFunction("cos⁻¹(") },
                SciKeyDef("tan⁻¹", "Арктангенс") { onFunction("tan⁻¹(") },
                SciKeyDef("x³", "Возведение в куб") { onFunction("x³") }
            ),
            listOf(
                SciKeyDef("sinh", "Гиперболический синус") { onFunction("sinh(") },
                SciKeyDef("cosh", "Гиперболический косинус") { onFunction("cosh(") },
                SciKeyDef("tanh", "Гиперболический тангенс") { onFunction("tanh(") },
                SciKeyDef("x!", "Факториал числа") { onFunction("x!") }
            ),
            listOf(
                SciKeyDef("sinh⁻¹", "Обратный гиперболический синус") { onFunction("sinh⁻¹(") },
                SciKeyDef("cosh⁻¹", "Обратный гиперболический косинус") { onFunction("cosh⁻¹(") },
                SciKeyDef("tanh⁻¹", "Обратный гиперболический тангенс") { onFunction("tanh⁻¹(") },
                SciKeyDef("+/−", "Смена знака числа", onToggleSign)
            )
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { keyDef ->
                    val isHighlighted = (keyDef.label == "⇄" && isSecondFunction) || (keyDef.label == "Rad")
                    val fontSp = when {
                        keyDef.label.length >= 6 -> 13.8.sp
                        keyDef.label.length >= 4 -> 14.8.sp
                        else -> 16.8.sp
                    }
                    AnimatedCalcButton(
                        modifier = Modifier
                            .weight(1f)
                            .height(rowHeight),
                        text = keyDef.label,
                        fontSize = fontSp,
                        fontWeight = FontWeight.Light,
                        backgroundColor = if (isHighlighted) ScientificActiveBg else ScientificButtonBg,
                        contentColor = if (isHighlighted) AccentGreenPressedText else TextPrimary,
                        glowStyle = ButtonGlowStyle.GREEN,
                        tooltipText = keyDef.tooltip,
                        onClick = {
                            if (isInteractive()) keyDef.action()
                        }
                    )
                }
            }
        }
    }
}
