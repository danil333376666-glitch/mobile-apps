package com.cnc.calculator.ui.screens.workshop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.ui.theme.AccentBlue
import com.cnc.calculator.ui.theme.AppThemeState
import com.cnc.calculator.ui.theme.AccentGreen
import com.cnc.calculator.ui.theme.AccentGreenTint
import com.cnc.calculator.ui.theme.ConverterOrange

data class WorkshopPalette(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardAlt: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val blue: Color,
    val orange: Color
)

fun workshopPalette(isDark: Boolean): WorkshopPalette = if (isDark) {
    WorkshopPalette(
        isDark = true,
        bg = Color(0xFF0F1218),
        card = Color(0xFF1A1F28),
        cardAlt = Color(0xFF232936),
        border = Color(0xFF2C3444),
        textPrimary = Color(0xFFF3F6FA),
        textSecondary = Color(0xFFA0A8B8),
        textMuted = Color(0xFF6F7787),
        accent = AccentGreen,
        accentSoft = AccentGreenTint,
        blue = AccentBlue,
        orange = ConverterOrange
    )
} else {
    WorkshopPalette(
        isDark = false,
        bg = Color(0xFFF6F7FA),
        card = Color(0xFFFFFFFF),
        cardAlt = Color(0xFFF0F2F6),
        border = Color(0xFFE3E7EE),
        textPrimary = Color(0xFF1C1F24),
        textSecondary = Color(0xFF646C7A),
        textMuted = Color(0xFF8D95A3),
        accent = AccentGreen,
        accentSoft = AccentGreenTint,
        blue = AccentBlue,
        orange = ConverterOrange
    )
}

fun wsFmt(value: Double, minDigits: Int = 0): String {
    val digits = maxOf(AppThemeState.defaultPrecision, minDigits)
    return MathEvaluator.formatNumber(value, digits)
}

fun parseWorkshopDouble(raw: String): Double? {
    val clean = raw.trim().replace(',', '.').replace(" ", "")
    if (clean.isEmpty() || clean == "-" || clean == ".") return null
    return clean.toDoubleOrNull()?.takeIf { it.isFinite() }
}

fun Modifier.clearFocusOnKeyboardDismiss(): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    var keyboardAppearedSinceLastFocused by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    val imeIsVisible = imeBottom > 0
    val focusManager = LocalFocusManager.current

    LaunchedEffect(imeIsVisible, isFocused) {
        if (isFocused) {
            if (imeIsVisible) {
                keyboardAppearedSinceLastFocused = true
            } else if (keyboardAppearedSinceLastFocused) {
                focusManager.clearFocus()
            }
        }
    }

    onFocusEvent { state ->
        if (isFocused != state.isFocused) {
            isFocused = state.isFocused
            if (isFocused) {
                keyboardAppearedSinceLastFocused = imeIsVisible
            }
        }
    }
}

@Composable
fun WsCard(
    palette: WorkshopPalette,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun WsNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    palette: WorkshopPalette,
    modifier: Modifier = Modifier,
    allowNegative: Boolean = false,
    wholeNumbersOnly: Boolean = false
) {
    val focusManager = LocalFocusManager.current
    Column(modifier = modifier) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.cardAlt)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = value,
                onValueChange = { raw ->
                    if (wholeNumbersOnly && raw.any { it == '.' || it == ',' || it == '-' }) return@BasicTextField
                    val filtered = buildString {
                        var hasDot = false
                        raw.forEachIndexed { idx, ch ->
                            when {
                                ch.isDigit() -> append(ch)
                                (ch == '.' || ch == ',') && !hasDot -> {
                                    hasDot = true
                                    append('.')
                                }
                                ch == '-' && allowNegative && idx == 0 -> append(ch)
                            }
                        }
                    }
                    if (filtered.length <= 14) onValueChange(filtered)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (wholeNumbersOnly) KeyboardType.Number else KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() }
                ),
                textStyle = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .weight(1f)
                    .clearFocusOnKeyboardDismiss()
            )
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = unit,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
fun WsChip(
    text: String,
    selected: Boolean,
    palette: WorkshopPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) palette.accent else palette.cardAlt
    val fg = if (selected) Color.White else palette.textPrimary
    val borderCol = if (selected) palette.accent else palette.border
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun WsKeyValueRow(
    label: String,
    value: String,
    palette: WorkshopPalette,
    valueColor: Color = palette.textPrimary,
    boldValue: Boolean = false,
    showDivider: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            color = palette.textSecondary,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            text = value,
            fontSize = 14.5.sp,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.End
        )
    }
    if (showDivider) {
        HorizontalDivider(color = palette.border.copy(alpha = 0.65f), thickness = 0.8.dp)
    }
}
