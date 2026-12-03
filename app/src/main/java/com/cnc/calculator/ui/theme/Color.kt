package com.cnc.calculator.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

data class AccentPreset(
    val id: Int,
    val title: String,
    val main: Color,
    val pressedBg: Color,
    val pressedText: Color,
    val glow: Color,
    val tintLight: Color,
    val tintDark: Color
)

val AppAccentPresets: List<AccentPreset> = listOf(
    AccentPreset(0, "Изумруд", Color(0xFF20A859), Color(0xFF19934D), Color(0xFF168A47), Color(0xFF22B862), Color(0xFFEAF8F0), Color(0xFF153425)),
    AccentPreset(1, "Кобальт", Color(0xFF2F7CF6), Color(0xFF2266D6), Color(0xFF1D5EC9), Color(0xFF4B91FF), Color(0xFFEAF2FF), Color(0xFF162742)),
    AccentPreset(2, "Янтарь", Color(0xFFE67E22), Color(0xFFCA6B18), Color(0xFFB85F12), Color(0xFFF39237), Color(0xFFFFF3E6), Color(0xFF382414)),
    AccentPreset(3, "Аметист", Color(0xFF8B5CF6), Color(0xFF7645E0), Color(0xFF693AD1), Color(0xFFA07BFF), Color(0xFFF2ECFF), Color(0xFF261C40)),
    AccentPreset(4, "Бирюза", Color(0xFF0D9488), Color(0xFF0A7D73), Color(0xFF097067), Color(0xFF14B8A6), Color(0xFFE6FAF8), Color(0xFF123230))
)

object AppThemeState {
    var isDark by mutableStateOf(false)
    var accentColorId by mutableIntStateOf(0)
    var hapticsEnabled by mutableStateOf(true)
    var defaultPrecision by mutableIntStateOf(3)
    var charAnimationEnabled by mutableStateOf(true)
    var highlightOperatorsEnabled by mutableStateOf(true)
    var thousandsSeparatorEnabled by mutableStateOf(true)
    var tooltipsEnabled by mutableStateOf(true)
    var defaultCncBrandName by mutableStateOf("HAAS")
    var defaultSpindleMaxRpm by mutableIntStateOf(4000)

    val currentAccent: AccentPreset
        get() = AppAccentPresets.getOrElse(accentColorId) { AppAccentPresets[0] }
}

val PureWhite = Color(0xFFFFFFFF)

val AppBackground: Color
    get() = if (AppThemeState.isDark) Color(0xFF0F1218) else Color(0xFFF7F8FA)

val SurfaceWhite: Color
    get() = if (AppThemeState.isDark) Color(0xFF1A1F28) else Color(0xFFFFFFFF)

val OperatorButtonBg: Color
    get() = if (AppThemeState.isDark) Color(0xFF242B37) else Color(0xFFE7E9EE)

val ScientificButtonBg: Color
    get() = if (AppThemeState.isDark) Color(0xFF1E2636) else Color(0xFFE9EFF8)

val ScientificActiveBg: Color
    get() = if (AppThemeState.isDark) AppThemeState.currentAccent.tintDark else AppThemeState.currentAccent.tintLight

val HistoryButtonBg: Color
    get() = if (AppThemeState.isDark) Color(0xFF222834) else Color(0xFFEAECEF)

val DividerLight: Color
    get() = if (AppThemeState.isDark) Color(0xFF2A3140) else Color(0xFFE2E5EA)

val TextPrimary: Color
    get() = if (AppThemeState.isDark) Color(0xFFF3F6FA) else Color(0xFF22252A)

val TextSecondary: Color
    get() = if (AppThemeState.isDark) Color(0xFF9EA6B6) else Color(0xFF7B818C)

val TextMuted: Color
    get() = if (AppThemeState.isDark) Color(0xFF6B7384) else Color(0xFF9EA4B0)

val AccentGreen: Color
    get() = AppThemeState.currentAccent.main
val AccentGreenPressedBg: Color
    get() = AppThemeState.currentAccent.pressedBg
val AccentGreenPressedText: Color
    get() = AppThemeState.currentAccent.pressedText
val AccentGreenTint: Color
    get() = if (AppThemeState.isDark) AppThemeState.currentAccent.tintDark else AppThemeState.currentAccent.tintLight
val AccentGreenGlow: Color
    get() = AppThemeState.currentAccent.glow

val AccentBlue = Color(0xFF5D92FA)
val AccentBluePressedBg = Color(0xFF477CE8)
val AccentBlueGlow = Color(0xFF5D92FA)

val AccentRed = Color(0xFFD64545)
val AccentRedPressedText = Color(0xFFC23030)
val AccentRedTint: Color
    get() = if (AppThemeState.isDark) Color(0xFF3A1D21) else Color(0xFFFDECEC)
val AccentRedGlow = Color(0xFFE54848)

val ConverterOrange = Color(0xFFF07C38)
val ConverterOrangePressedBg = Color(0xFFD96A29)
val ConverterOrangeGlow = Color(0xFFF58A47)

val TooltipBg: Color
    get() = if (AppThemeState.isDark) Color(0xFF202632) else Color(0xFFFFFFFF)
val TooltipBorder: Color
    get() = if (AppThemeState.isDark) Color(0xFF343D4F) else Color(0xFFE0E4EC)
val TooltipText: Color
    get() = if (AppThemeState.isDark) Color(0xFFF3F6FA) else Color(0xFF22252A)
