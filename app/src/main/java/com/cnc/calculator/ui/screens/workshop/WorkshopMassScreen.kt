package com.cnc.calculator.ui.screens.workshop

import android.graphics.Paint
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cnc.calculator.data.MaterialInfo
import com.cnc.calculator.data.MaterialsDatabase
import com.cnc.calculator.logic.*
import com.cnc.calculator.ui.components.WeightBadgeIcon
import com.cnc.calculator.ui.theme.AppThemeState
import kotlin.math.sqrt
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WorkshopMassScreen(isDarkTheme: Boolean) {
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDarkTheme, accentId) { workshopPalette(isDarkTheme) }
    val view = LocalView.current

    var profile by rememberSaveable { mutableStateOf(StockProfile.ROUND_BAR) }
    var selectedMaterialId by rememberSaveable { mutableStateOf("st45") }
    var showMaterialPicker by remember { mutableStateOf(false) }
    var visualEditorProfile by remember { mutableStateOf<StockProfile?>(null) }

    var dimAStr by rememberSaveable { mutableStateOf("50") }
    var dimBStr by rememberSaveable { mutableStateOf("5") }
    var dimCStr by rememberSaveable { mutableStateOf("3") }
    var lengthStr by rememberSaveable { mutableStateOf("1000") }
    var qtyStr by rememberSaveable { mutableStateOf("1") }

    val material = remember(selectedMaterialId) { MaterialsDatabase.findById(selectedMaterialId) }
    val dimA = parseWorkshopDouble(dimAStr) ?: 0.0
    val dimB = parseWorkshopDouble(dimBStr) ?: 0.0
    val dimC = parseWorkshopDouble(dimCStr) ?: 0.0
    val lengthMm = parseWorkshopDouble(lengthStr) ?: 0.0
    val qty = (parseWorkshopDouble(qtyStr)?.toInt() ?: 1).coerceIn(1, 999999)

    val result = remember(profile, material.densityGcm3, dimA, dimB, dimC, lengthMm, qty) {
        MassEngine.calculate(profile, material.densityGcm3, dimA, dimB, dimC, lengthMm, qty)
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
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                StockProfile.entries.forEach { p ->
                    val selected = profile == p
                    Column(
                        modifier = Modifier.width(110.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) palette.accentSoft else palette.card)
                            .border(if (selected) 1.5.dp else 1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = { profile = p },
                                onLongClick = {
                                    if (AppThemeState.hapticsEnabled) {
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    }
                                    profile = p
                                    visualEditorProfile = p
                                }
                            )
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ProfileSectionPreview(p, palette, Modifier.fillMaxWidth().height(64.dp))
                        Text(p.shortTitle, fontSize = 12.sp, maxLines = 1, color = palette.textPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
            androidx.compose.material3.TextButton(onClick = { visualEditorProfile = profile }) {
                Text("Чертёж с размерами")
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .defaultMinSize(minHeight = 96.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                .clickable { showMaterialPicker = true }
        ) {
            Image(
                painter = painterResource(id = material.group.imageRes),
                contentDescription = material.group.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.52f))
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = material.group.title,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        color = Color.White.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = material.name,
                        fontSize = 17.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Плотность: ${MathEvaluator.formatNumber(material.densityGcm3, 2)} г/см³",
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF9DF0B8),
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.20f))
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Text("Сменить", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }

        WsCard(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Размеры: ${profile.title}", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accentSoft)
                        .clickable { visualEditorProfile = profile }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text("Чертёж ↗", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            when (profile) {
                StockProfile.ROUND_BAR -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WsNumberField("Диаметр (D)", dimAStr, { dimAStr = it }, "мм", palette, Modifier.weight(1f))
                        WsNumberField("Длина (L)", lengthStr, { lengthStr = it }, "мм", palette, Modifier.weight(1f))
                    }
                }
                StockProfile.ROUND_TUBE -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WsNumberField("Наружный Ø (D)", dimAStr, { dimAStr = it }, "мм", palette, Modifier.weight(1f))
                        WsNumberField("Стенка (S)", dimBStr, { dimBStr = it }, "мм", palette, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    WsNumberField("Длина (L)", lengthStr, { lengthStr = it }, "мм", palette)
                }
                StockProfile.RECTANGLE -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WsNumberField("Ширина (A)", dimAStr, { dimAStr = it }, "мм", palette, Modifier.weight(1f))
                        WsNumberField("Толщина / Высота (B)", dimBStr, { dimBStr = it }, "мм", palette, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    WsNumberField("Длина (L)", lengthStr, { lengthStr = it }, "мм", palette)
                }
                StockProfile.HEXAGON -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WsNumberField("Под ключ (S)", dimAStr, { dimAStr = it }, "мм", palette, Modifier.weight(1f))
                        WsNumberField("Длина (L)", lengthStr, { lengthStr = it }, "мм", palette, Modifier.weight(1f))
                    }
                }
                StockProfile.SQUARE -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WsNumberField("Сторона (A)", dimAStr, { dimAStr = it }, "мм", palette, Modifier.weight(1f))
                        WsNumberField("Длина (L)", lengthStr, { lengthStr = it }, "мм", palette, Modifier.weight(1f))
                    }
                }
                StockProfile.RECT_TUBE -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WsNumberField("Ширина A", dimAStr, { dimAStr = it }, "мм", palette, Modifier.weight(1f))
                        WsNumberField("Высота B", dimBStr, { dimBStr = it }, "мм", palette, Modifier.weight(1f))
                        WsNumberField("Стенка S", dimCStr, { dimCStr = it }, "мм", palette, Modifier.weight(0.9f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    WsNumberField("Длина (L)", lengthStr, { lengthStr = it }, "мм", palette)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WsNumberField(
                    label = "Количество заготовок",
                    value = qtyStr,
                    onValueChange = { s -> qtyStr = s.filter { it.isDigit() } },
                    unit = "шт",
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                QtyStepButton("−", palette) {
                    val cur = (qtyStr.toIntOrNull() ?: 1).coerceAtLeast(1)
                    if (cur > 1) qtyStr = (cur - 1).toString()
                }
                QtyStepButton("+", palette) {
                    val cur = (qtyStr.toIntOrNull() ?: 1).coerceAtMost(999998)
                    qtyStr = (cur + 1).toString()
                }
            }
        }

        // Result Card — Pure Frameless Transparent Photorealistic Object (zero box, zero border!)
        if (result != null) {
            WsCard(palette = palette) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WeightBadgeIcon(
                        tier = result.badgeTier,
                        tint = palette.textPrimary,
                        accent = palette.accent,
                        modifier = Modifier.size(76.dp)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (result.quantity > 1) "Общая масса (${result.quantity} шт.)" else "Масса заготовки",
                            fontSize = 12.5.sp,
                            color = palette.textSecondary
                        )
                        Text(
                            text = MassEngine.formatMassSmart(result.totalWeightKg),
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                        Text(
                            text = "${result.badgeTier.label} • ${result.badgeTier.comparisonHint}",
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = palette.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(6.dp))

                if (result.quantity > 1) {
                    WsKeyValueRow("Масса 1 штуки", MassEngine.formatMassSmart(result.singleWeightKg), palette, boldValue = true)
                }
                WsKeyValueRow("В килограммах (всего)", "${wsFmt(result.totalWeightKg)} кг", palette)
                WsKeyValueRow("Масса 1 погонного метра", "${wsFmt(result.weightPerMeterKg)} кг/м", palette)
                WsKeyValueRow("Объём 1 заготовки", "${wsFmt(result.singleVolumeCm3)} см³", palette, showDivider = false)
            }
        } else {
            WsCard(palette = palette) {
                Text(
                    text = "Проверьте размеры (толщина стенки S должна быть меньше половины наружного размера).",
                    fontSize = 13.5.sp,
                    color = palette.orange
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showMaterialPicker) {
        MaterialPickerDialog(
            palette = palette,
            currentMaterialId = selectedMaterialId,
            onSelect = {
                selectedMaterialId = it.id
                showMaterialPicker = false
            },
            onDismiss = { showMaterialPicker = false }
        )
    }

    visualEditorProfile?.let { editProf ->
        InteractiveProfileBlueprintDialog(
            profile = editProf,
            material = material,
            initialA = dimAStr,
            initialB = dimBStr,
            initialC = dimCStr,
            initialL = lengthStr,
            qty = qty,
            palette = palette,
            onApply = { a, b, c, l ->
                dimAStr = a; dimBStr = b; dimCStr = c; lengthStr = l
                visualEditorProfile = null
            },
            onDismiss = { visualEditorProfile = null }
        )
    }
}

/**
 * Rock-Solid Interactive 3D Isometric CAD Blueprint Editor:
 * - Fixed exact -30° isometric extrusion axis so cylinders, tubes, hexes & plates NEVER break at any L!
 * - Smooth spring-animated live scaling of D, S (wall / bore / across-flats), A, B, and L!
 * - Proper CAD witness lines + filled triangular arrowheads on both ends of every dimension!
 */
@Composable
private fun InteractiveProfileBlueprintDialog(
    profile: StockProfile,
    material: MaterialInfo,
    initialA: String,
    initialB: String,
    initialC: String,
    initialL: String,
    qty: Int,
    palette: WorkshopPalette,
    onApply: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var aStr by remember { mutableStateOf(initialA) }
    var bStr by remember { mutableStateOf(initialB) }
    var cStr by remember { mutableStateOf(initialC) }
    var lStr by remember { mutableStateOf(initialL) }

    val aVal = (parseWorkshopDouble(aStr) ?: 50.0).coerceIn(1.0, 5000.0)
    val bVal = (parseWorkshopDouble(bStr) ?: 10.0).coerceIn(0.2, 5000.0)
    val cVal = (parseWorkshopDouble(cStr) ?: 3.0).coerceIn(0.2, 1000.0)
    val lVal = (parseWorkshopDouble(lStr) ?: 500.0).coerceIn(1.0, 20000.0)

    // Logarithmic diameter/size scale so changing D from 10 -> 50 -> 200 visibly thickens the bar/tube/hex!
    val targetSizeScale = ((ln(aVal + 4.0) - ln(6.0)) / (ln(320.0) - ln(6.0))).toFloat().coerceIn(0.32f, 1.0f)
    val animSizeScale by animateFloatAsState(
        targetValue = targetSizeScale,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bp_size_scale"
    )

    // Smooth extrusion length scale based on L/D slenderness ratio (plus absolute L contribution)
    val slenderness = (lVal / aVal.coerceAtLeast(1.0)).coerceIn(0.15, 25.0)
    val targetLenFactor = ((ln(slenderness + 0.5) - ln(0.65)) / (ln(25.5) - ln(0.65))).toFloat().coerceIn(0.16f, 1.0f)
    val animLenFactor by animateFloatAsState(
        targetValue = targetLenFactor,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bp_len_factor"
    )

    // Aspect ratio for Rectangle / Rect Tube
    val animAspect by animateFloatAsState(
        targetValue = when (profile) {
            StockProfile.RECTANGLE, StockProfile.RECT_TUBE -> (aVal / bVal).toFloat().coerceIn(0.35f, 2.5f)
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bp_aspect"
    )

    // Exact inner-hole-to-outer-diameter ratio for Round Tube & Rect Tube (responds 1:1 to S!)
    val wallInvalid = when (profile) {
        StockProfile.ROUND_TUBE -> bVal * 2.0 >= aVal
        StockProfile.RECT_TUBE -> cVal * 2.0 >= aVal || cVal * 2.0 >= bVal
        else -> false
    }
    val targetInnerRatio = when (profile) {
        StockProfile.ROUND_TUBE -> if (wallInvalid) 0.0f else ((aVal - 2.0 * bVal) / aVal).toFloat().coerceIn(0.08f, 0.94f)
        StockProfile.RECT_TUBE -> if (wallInvalid) 0.0f else ((minOf(aVal, bVal) - 2.0 * cVal) / minOf(aVal, bVal)).toFloat().coerceIn(0.08f, 0.92f)
        else -> 0f
    }
    val animInnerRatio by animateFloatAsState(
        targetValue = targetInnerRatio,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bp_inner_ratio"
    )

    val liveMass = remember(profile, material.densityGcm3, aVal, bVal, cVal, lVal, qty) {
        MassEngine.calculate(profile, material.densityGcm3, aVal, bVal, cVal, lVal, qty)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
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
                Column {
                    Text(profile.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    Text("${material.name} (${MathEvaluator.formatNumber(material.densityGcm3, 2)} г/см³)", fontSize = 12.sp, color = palette.textSecondary)
                }
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(palette.cardAlt).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("✕", fontSize = 16.sp, color = palette.textSecondary) }
            }

            // Live Interactive 3D CAD Blueprint Canvas (generous clean height with zero pill overlap)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(18.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val dpPx = density
                    val ink = if (palette.isDark) Color(0xFFE4ECF7) else Color(0xFF1F2630)
                    val dimGreen = palette.accent
                    val dimBlue = palette.blue
                    val dimOrange = palette.orange
                    val sw = 1.8f * dpPx
                    val thinW = 1.15f * dpPx
                    val headLen = 7.5f * dpPx

                    // Fixed exact -30° isometric extrusion direction (guarantees 100% seamless geometry at ANY D and L!)
                    val isoAngleRad = Math.toRadians(-30.0)
                    val ux = cos(isoAngleRad).toFloat() // +0.8660
                    val uy = sin(isoAngleRad).toFloat() // -0.5000
                    // Unit perpendicular vector (pointing up-left at -120° and down-right at +60°)
                    val pxTop = cos(Math.toRadians(-120.0)).toFloat() // -0.5000
                    val pyTop = sin(Math.toRadians(-120.0)).toFloat() // -0.8660
                    val pxBot = -pxTop                                // +0.5000
                    val pyBot = -pyTop                                // +0.8660

                    val maxR = minOf(w, h) * 0.225f
                    val maxExtrudeLen = minOf(w * 0.34f, h * 0.50f)
                    val extLen = maxExtrudeLen * (0.24f + 0.76f * animLenFactor)
                    val extX = ux * extLen
                    val extY = uy * extLen

                    // Reserve safe left margin for Ø D / S / B labels & right margin for tube wall S label!
                    val idealCx = w * 0.54f - extX * 0.46f
                    val minSafeCx = maxR + 62f * dpPx
                    val maxSafeCx = w - extX - maxR - 18f * dpPx
                    val cx = idealCx.coerceIn(minOf(minSafeCx, maxSafeCx), maxOf(minSafeCx, maxSafeCx))
                    val cy = (h * 0.58f - extY * 0.46f).coerceIn(maxR + 34f * dpPx, h - maxR - 36f * dpPx)

                    val faceBrush = Brush.linearGradient(
                        listOf(Color(0xFFC0CFE0), Color(0xFF8396AD), Color(0xFF5D6F85)),
                        Offset(cx - maxR, cy - maxR), Offset(cx + maxR, cy + maxR)
                    )
                    val sideTopBrush = Brush.linearGradient(
                        listOf(Color(0xFFDAE4F0), Color(0xFFA7B8CC)),
                        Offset(cx, cy - maxR), Offset(cx + extX, cy + extY - maxR)
                    )
                    val sideMidBrush = Brush.linearGradient(
                        listOf(Color(0xFFAEC0D4), Color(0xFF7B8FA6)),
                        Offset(cx, cy), Offset(cx + extX, cy + extY)
                    )
                    val sideDarkBrush = Brush.linearGradient(
                        listOf(Color(0xFF7D90A8), Color(0xFF4F6075)),
                        Offset(cx, cy + maxR), Offset(cx + extX, cy + extY + maxR)
                    )
                    val boreDarkBrush = Brush.linearGradient(
                        listOf(Color(0xFF2B3442), Color(0xFF536278)),
                        Offset(cx - maxR, cy - maxR), Offset(cx + maxR, cy + maxR)
                    )

                    fun drawLabel(txt: String, x: Float, y: Float, col: Color, align: Paint.Align = Paint.Align.CENTER) {
                        drawIntoCanvas { c ->
                            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = col.toArgb()
                                textSize = 11.5f * dpPx
                                isFakeBoldText = true
                                textAlign = align
                            }
                            c.nativeCanvas.drawText(txt, x, y, p)
                        }
                    }

                    when (profile) {
                        StockProfile.ROUND_BAR, StockProfile.ROUND_TUBE -> {
                            val r = maxR * (0.42f + 0.58f * animSizeScale)
                            val backCx = cx + extX
                            val backCy = cy + extY

                            // Exact tangent points for -30° extrusion (-120° top-left, +60° bottom-right)
                            val fTop = Offset(cx + r * pxTop, cy + r * pyTop)
                            val fBot = Offset(cx + r * pxBot, cy + r * pyBot)
                            val bTop = Offset(backCx + r * pxTop, backCy + r * pyTop)
                            val bBot = Offset(backCx + r * pxBot, backCy + r * pyBot)

                            // Cylinder body (exact semicircle arc from -120° sweeping +180° to +60°!)
                            val cylBody = Path().apply {
                                moveTo(fTop.x, fTop.y)
                                lineTo(bTop.x, bTop.y)
                                arcTo(Rect(backCx - r, backCy - r, backCx + r, backCy + r), -120f, 180f, false)
                                lineTo(fBot.x, fBot.y)
                                close()
                            }
                            val cylShade = Brush.linearGradient(
                                listOf(Color(0xFFDAE4F0), Color(0xFF9EB1C7), Color(0xFF5C6E84)),
                                fTop, fBot
                            )
                            drawPath(cylBody, cylShade)
                            drawPath(cylBody, ink, style = Stroke(sw, join = StrokeJoin.Round))

                            // Front circular face
                            drawCircle(faceBrush, r, Offset(cx, cy))
                            drawCircle(ink, r, Offset(cx, cy), style = Stroke(sw))

                            if (profile == StockProfile.ROUND_TUBE && !wallInvalid) {
                                val rIn = (r * animInnerRatio).coerceIn(4f * dpPx, r - 3f * dpPx)
                                // Shaded hollow bore cavity
                                drawCircle(boreDarkBrush, rIn, Offset(cx, cy))
                                // Visible inner tube wall depth arc clipped inside front hole!
                                val holeClip = Path().apply {
                                    addOval(Rect(cx - rIn, cy - rIn, cx + rIn, cy + rIn))
                                }
                                clipPath(holeClip) {
                                    drawCircle(
                                        color = palette.card,
                                        radius = rIn,
                                        center = Offset(cx + extX * 0.55f, cy + extY * 0.55f)
                                    )
                                    drawCircle(
                                        color = ink.copy(alpha = 0.45f),
                                        radius = rIn,
                                        center = Offset(cx + extX * 0.55f, cy + extY * 0.55f),
                                        style = Stroke(thinW)
                                    )
                                }
                                drawCircle(ink, rIn, Offset(cx, cy), style = Stroke(sw))

                                // Wall thickness S CAD callout (two opposing arrows on right horizontal radius!)
                                val yWall = cy
                                val xInEdge = cx + rIn
                                val xOutEdge = cx + r
                                val sArrowLen = 5.5f * dpPx
                                drawLine(dimOrange, Offset(xInEdge - 14f * dpPx, yWall), Offset(xOutEdge + 22f * dpPx, yWall), thinW)
                                drawSingleArrowHead(Offset(xInEdge, yWall), 0f, dimOrange, sArrowLen)
                                drawSingleArrowHead(Offset(xOutEdge, yWall), PI.toFloat(), dimOrange, sArrowLen)
                                drawLabel("S=$bStr", xOutEdge + 26f * dpPx, yWall + 4f * dpPx, dimOrange, Paint.Align.LEFT)
                            } else if (profile == StockProfile.ROUND_TUBE && wallInvalid) {
                                drawLabel("2·S ≥ D!", cx, cy + 4f * dpPx, Color(0xFFD64545))
                            }

                            // Center axis crosshair on front face
                            val dash = PathEffect.dashPathEffect(floatArrayOf(6f * dpPx, 4f * dpPx), 0f)
                            drawLine(ink.copy(alpha = 0.35f), Offset(cx - r - 6f, cy), Offset(cx + r + 6f, cy), thinW * 0.7f, pathEffect = dash)
                            drawLine(ink.copy(alpha = 0.35f), Offset(cx, cy - r - 6f), Offset(cx, cy + r + 6f), thinW * 0.7f, pathEffect = dash)

                            // CAD Dimension 1: Outer Diameter Ø D (vertical on left with witness lines + filled arrowheads)
                            val dimX = cx - r - 18f * dpPx
                            drawLine(dimGreen, Offset(cx, cy - r), Offset(dimX - 4f * dpPx, cy - r), thinW * 0.85f)
                            drawLine(dimGreen, Offset(cx, cy + r), Offset(dimX - 4f * dpPx, cy + r), thinW * 0.85f)
                            drawBlueprintArrowLine(Offset(dimX, cy - r), Offset(dimX, cy + r), dimGreen, thinW, headLen)
                            drawLabel("Ø$aStr", dimX - 6f * dpPx, cy + 4f * dpPx, dimGreen, Paint.Align.RIGHT)

                            // CAD Dimension 2: Length L (parallel to top tangent line with witness lines + filled arrowheads)
                            val offDist = 17f * dpPx
                            val lStart = Offset(fTop.x + pxTop * offDist, fTop.y + pyTop * offDist)
                            val lEnd = Offset(bTop.x + pxTop * offDist, bTop.y + pyTop * offDist)
                            drawLine(dimBlue, fTop, Offset(fTop.x + pxTop * (offDist + 4f * dpPx), fTop.y + pyTop * (offDist + 4f * dpPx)), thinW * 0.85f)
                            drawLine(dimBlue, bTop, Offset(bTop.x + pxTop * (offDist + 4f * dpPx), bTop.y + pyTop * (offDist + 4f * dpPx)), thinW * 0.85f)
                            drawBlueprintArrowLine(lStart, lEnd, dimBlue, thinW, headLen)
                            val lMid = Offset((lStart.x + lEnd.x) * 0.5f + pxTop * 11f * dpPx, (lStart.y + lEnd.y) * 0.5f + pyTop * 11f * dpPx)
                            drawLabel("L=$lStr", lMid.x, lMid.y + 4f * dpPx, dimBlue)
                        }

                        StockProfile.HEXAGON -> {
                            // Completely redrawn regular Hexagon with FLAT TOP & BOTTOM horizontal faces!
                            // Across-flats S = vertical height between top flat and bottom flat -> circumradius R = S / sqrt(3)
                            val r = maxR * (0.45f + 0.55f * animSizeScale)
                            val halfS = r * 0.8660254f // vertical distance from center to flat top / bottom

                            // 6 vertices (0=right, 1=bot-right, 2=bot-left, 3=left, 4=top-left, 5=top-right)
                            fun hexPt(centerX: Float, centerY: Float, i: Int): Offset {
                                val a = Math.toRadians(i * 60.0)
                                return Offset(centerX + (r * cos(a)).toFloat(), centerY + (r * sin(a)).toFloat())
                            }

                            val fPts = Array(6) { hexPt(cx, cy, it) }
                            val bPts = Array(6) { hexPt(cx + extX, cy + extY, it) }

                            // Draw the 3 visible extruded side faces along -30° (top flat 4->5, upper-right 5->0, lower-right 0->1)
                            val visibleFaces = listOf(
                                Triple(4, 5, sideTopBrush),
                                Triple(5, 0, sideMidBrush),
                                Triple(0, 1, sideDarkBrush)
                            )
                            visibleFaces.forEach { (i1, i2, brush) ->
                                val quad = Path().apply {
                                    moveTo(fPts[i1].x, fPts[i1].y)
                                    lineTo(bPts[i1].x, bPts[i1].y)
                                    lineTo(bPts[i2].x, bPts[i2].y)
                                    lineTo(fPts[i2].x, fPts[i2].y)
                                    close()
                                }
                                drawPath(quad, brush)
                                drawPath(quad, ink, style = Stroke(sw, join = StrokeJoin.Round))
                            }

                            // Front hexagonal end face
                            val frontHex = Path().apply {
                                moveTo(fPts[0].x, fPts[0].y)
                                for (i in 1..5) lineTo(fPts[i].x, fPts[i].y)
                                close()
                            }
                            drawPath(frontHex, faceBrush)
                            drawPath(frontHex, ink, style = Stroke(sw, join = StrokeJoin.Round))
                            // Subtle machined chamfer circle on front hex face (like real hex bar!)
                            drawCircle(ink.copy(alpha = 0.25f), halfS * 0.92f, Offset(cx, cy), style = Stroke(thinW * 0.8f))

                            // CAD Dimension 1: Across-flats S (vertical on LEFT between top flat and bottom flat!)
                            val dimX = cx - r - 16f * dpPx
                            drawLine(dimGreen, fPts[4], Offset(dimX - 4f * dpPx, fPts[4].y), thinW * 0.85f)
                            drawLine(dimGreen, fPts[2], Offset(dimX - 4f * dpPx, fPts[2].y), thinW * 0.85f)
                            drawBlueprintArrowLine(Offset(dimX, fPts[4].y), Offset(dimX, fPts[2].y), dimGreen, thinW, headLen)
                            drawLabel("S=$aStr", dimX - 6f * dpPx, cy + 4f * dpPx, dimGreen, Paint.Align.RIGHT)

                            // CAD Dimension 2: Length L (parallel to top-left edge 4->b4 with witness lines + filled arrowheads!)
                            val offDist = 17f * dpPx
                            val lStart = Offset(fPts[4].x + pxTop * offDist, fPts[4].y + pyTop * offDist)
                            val lEnd = Offset(bPts[4].x + pxTop * offDist, bPts[4].y + pyTop * offDist)
                            drawLine(dimBlue, fPts[4], Offset(fPts[4].x + pxTop * (offDist + 4f * dpPx), fPts[4].y + pyTop * (offDist + 4f * dpPx)), thinW * 0.85f)
                            drawLine(dimBlue, bPts[4], Offset(bPts[4].x + pxTop * (offDist + 4f * dpPx), bPts[4].y + pyTop * (offDist + 4f * dpPx)), thinW * 0.85f)
                            drawBlueprintArrowLine(lStart, lEnd, dimBlue, thinW, headLen)
                            val lMid = Offset((lStart.x + lEnd.x) * 0.5f + pxTop * 11f * dpPx, (lStart.y + lEnd.y) * 0.5f + pyTop * 11f * dpPx)
                            drawLabel("L=$lStr", lMid.x, lMid.y + 4f * dpPx, dimBlue)
                        }

                        StockProfile.RECTANGLE, StockProfile.SQUARE, StockProfile.RECT_TUBE -> {
                            val maxBox = maxR * (1.20f + 0.72f * animSizeScale)
                            val baseW: Float
                            val baseH: Float
                            if (profile == StockProfile.SQUARE) {
                                baseW = maxBox; baseH = maxBox
                            } else if (animAspect >= 1f) {
                                baseW = maxBox * 1.15f
                                baseH = (baseW / animAspect).coerceIn(maxBox * 0.34f, maxBox * 1.05f)
                            } else {
                                baseH = maxBox * 1.05f
                                baseW = (baseH * animAspect).coerceIn(maxBox * 0.34f, maxBox * 1.15f)
                            }
                            val x0 = cx - baseW * 0.5f; val y0 = cy - baseH * 0.5f
                            val x1 = x0 + baseW; val y1 = y0 + baseH

                            val topFace = Path().apply {
                                moveTo(x0, y0); lineTo(x0 + extX, y0 + extY)
                                lineTo(x1 + extX, y0 + extY); lineTo(x1, y0); close()
                            }
                            val rightFace = Path().apply {
                                moveTo(x1, y0); lineTo(x1 + extX, y0 + extY)
                                lineTo(x1 + extX, y1 + extY); lineTo(x1, y1); close()
                            }
                            drawPath(topFace, sideTopBrush); drawPath(topFace, ink, style = Stroke(sw, join = StrokeJoin.Round))
                            drawPath(rightFace, sideDarkBrush); drawPath(rightFace, ink, style = Stroke(sw, join = StrokeJoin.Round))
                            drawRect(faceBrush, Offset(x0, y0), Size(baseW, baseH))
                            drawRect(ink, Offset(x0, y0), Size(baseW, baseH), style = Stroke(sw, join = StrokeJoin.Round))

                            if (profile == StockProfile.RECT_TUBE && !wallInvalid) {
                                val wallPx = (minOf(baseW, baseH) * (1f - animInnerRatio) * 0.5f).coerceIn(3f * dpPx, minOf(baseW, baseH) * 0.44f)
                                val ix0 = x0 + wallPx; val iy0 = y0 + wallPx
                                val iw = baseW - 2f * wallPx; val ih = baseH - 2f * wallPx
                                drawRect(boreDarkBrush, Offset(ix0, iy0), Size(iw, ih))
                                drawRect(ink, Offset(ix0, iy0), Size(iw, ih), style = Stroke(sw))
                                // Wall thickness S label
                                drawLabel("S=$cStr", cx, cy + 4f * dpPx, dimOrange)
                            } else if (profile == StockProfile.RECT_TUBE && wallInvalid) {
                                drawLabel("2·S ≥ A/B!", cx, cy + 4f * dpPx, Color(0xFFD64545))
                            }

                            // CAD Dimension 1: Width A (horizontal below front face with witness lines + filled arrowheads)
                            val yDimA = y1 + 17f * dpPx
                            drawLine(dimGreen, Offset(x0, y1), Offset(x0, yDimA + 4f * dpPx), thinW * 0.85f)
                            drawLine(dimGreen, Offset(x1, y1), Offset(x1, yDimA + 4f * dpPx), thinW * 0.85f)
                            drawBlueprintArrowLine(Offset(x0, yDimA), Offset(x1, yDimA), dimGreen, thinW, headLen)
                            drawLabel("A=$aStr", (x0 + x1) * 0.5f, yDimA + 13f * dpPx, dimGreen)

                            // CAD Dimension 2: Height B (vertical left of front face with witness lines + filled arrowheads)
                            if (profile != StockProfile.SQUARE) {
                                val xDimB = x0 - 16f * dpPx
                                drawLine(dimGreen, Offset(x0, y0), Offset(xDimB - 4f * dpPx, y0), thinW * 0.85f)
                                drawLine(dimGreen, Offset(x0, y1), Offset(xDimB - 4f * dpPx, y1), thinW * 0.85f)
                                drawBlueprintArrowLine(Offset(xDimB, y0), Offset(xDimB, y1), dimGreen, thinW, headLen)
                                drawLabel("B=$bStr", xDimB - 6f * dpPx, (y0 + y1) * 0.5f + 4f * dpPx, dimGreen, Paint.Align.RIGHT)
                            }

                            // CAD Dimension 3: Length L (parallel to top-left extrusion edge with witness lines + filled arrowheads)
                            val offDist = 15f * dpPx
                            val pF = Offset(x0, y0); val pB = Offset(x0 + extX, y0 + extY)
                            val lStart = Offset(pF.x + pxTop * offDist, pF.y + pyTop * offDist)
                            val lEnd = Offset(pB.x + pxTop * offDist, pB.y + pyTop * offDist)
                            drawLine(dimBlue, pF, Offset(pF.x + pxTop * (offDist + 4f * dpPx), pF.y + pyTop * (offDist + 4f * dpPx)), thinW * 0.85f)
                            drawLine(dimBlue, pB, Offset(pB.x + pxTop * (offDist + 4f * dpPx), pB.y + pyTop * (offDist + 4f * dpPx)), thinW * 0.85f)
                            drawBlueprintArrowLine(lStart, lEnd, dimBlue, thinW, headLen)
                            val lMid = Offset((lStart.x + lEnd.x) * 0.5f + pxTop * 11f * dpPx, (lStart.y + lEnd.y) * 0.5f + pyTop * 11f * dpPx)
                            drawLabel("L=$lStr", lMid.x, lMid.y + 4f * dpPx, dimBlue)
                        }
                    }
                }
            }

            // Clean Direct Input Grid right underneath the 3D Blueprint (never overlaps the drawing!)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val aLbl = when (profile) {
                    StockProfile.ROUND_BAR, StockProfile.ROUND_TUBE -> "Ø D"
                    StockProfile.HEXAGON -> "Под ключ S"
                    else -> "Ширина A"
                }
                WsNumberField(aLbl, aStr, { aStr = it }, "мм", palette, Modifier.weight(1f))
                if (profile == StockProfile.ROUND_TUBE) {
                    WsNumberField("Стенка S", bStr, { bStr = it }, "мм", palette, Modifier.weight(1f))
                } else if (profile == StockProfile.RECTANGLE || profile == StockProfile.RECT_TUBE) {
                    WsNumberField("Высота B", bStr, { bStr = it }, "мм", palette, Modifier.weight(1f))
                } else {
                    WsNumberField("Длина L", lStr, { lStr = it }, "мм", palette, Modifier.weight(1f))
                }
            }
            if (profile == StockProfile.ROUND_TUBE || profile == StockProfile.RECTANGLE || profile == StockProfile.RECT_TUBE) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (profile == StockProfile.RECT_TUBE) {
                        WsNumberField("Стенка S", cStr, { cStr = it }, "мм", palette, Modifier.weight(1f))
                    }
                    WsNumberField("Длина L", lStr, { lStr = it }, "мм", palette, Modifier.weight(1f))
                }
            }

            if (liveMass != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WeightBadgeIcon(liveMass.badgeTier, palette.textPrimary, palette.accent, Modifier.size(52.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(MassEngine.formatMassSmart(liveMass.totalWeightKg), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                        Text("${liveMass.badgeTier.label} • ${MathEvaluator.formatNumber(liveMass.weightPerMeterKg, 2)} кг/м", fontSize = 11.5.sp, color = palette.textSecondary)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accent)
                    .clickable { onApply(aStr, bStr, cStr, lStr) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Применить размеры", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun ProfileSectionPreview(profile: StockProfile, palette: WorkshopPalette, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.53f, h * 0.39f)
        val r = h * 0.26f
        val stroke = 1.35.dp.toPx()
        val grid = palette.border.copy(alpha = 0.65f)
        val material = palette.accent.copy(alpha = 0.19f)
        val ink = palette.textPrimary
        val dimension = if (palette.isDark) Color(0xFF91BCFF) else Color(0xFF24549A)
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx()))
        for (i in 1..7) {
            val x = w * i / 8
            drawLine(grid, Offset(x, h * 0.05f), Offset(x, h * 0.73f), 1f)
        }
        for (i in 1..4) {
            val y = h * i / 6
            drawLine(grid, Offset(w * 0.05f, y), Offset(w * 0.95f, y), 1f)
        }
        val halfWidth = when (profile) {
            StockProfile.RECTANGLE, StockProfile.RECT_TUBE -> r * 1.5f
            else -> r
        }
        val halfHeight = when (profile) {
            StockProfile.RECTANGLE, StockProfile.RECT_TUBE -> r * 0.65f
            StockProfile.HEXAGON -> r * sqrt(3f) / 2f
            else -> r
        }
        val left = center.x - halfWidth
        val right = center.x + halfWidth
        val top = center.y - halfHeight
        val bottom = center.y + halfHeight

        when (profile) {
            StockProfile.ROUND_BAR, StockProfile.ROUND_TUBE -> {
                drawCircle(material, r, center)
                drawCircle(ink, r, center, style = Stroke(stroke))
                if (profile == StockProfile.ROUND_TUBE) {
                    drawCircle(palette.card, r * 0.64f, center)
                    drawCircle(ink, r * 0.64f, center, style = Stroke(stroke))
                }
            }
            StockProfile.HEXAGON -> {
                val section = Path().apply {
                    repeat(6) { i ->
                        val angle = (PI * i / 3).toFloat()
                        val x = center.x + r * cos(angle)
                        val y = center.y + r * sin(angle)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(section, material)
                drawPath(section, ink, style = Stroke(stroke, join = StrokeJoin.Round))
            }
            else -> {
                val outer = Size(2 * halfWidth, 2 * halfHeight)
                drawRect(material, Offset(left, top), outer)
                drawRect(ink, Offset(left, top), outer, style = Stroke(stroke))
                if (profile == StockProfile.RECT_TUBE) {
                    val wall = h * 0.052f
                    val inner = Size(outer.width - 2 * wall, outer.height - 2 * wall)
                    drawRect(palette.card, Offset(left + wall, top + wall), inner)
                    drawRect(ink, Offset(left + wall, top + wall), inner, style = Stroke(stroke))
                }
            }
        }
        drawLine(ink.copy(alpha = 0.42f), Offset(center.x - halfWidth - 5.dp.toPx(), center.y),
            Offset(right + 5.dp.toPx(), center.y), stroke * 0.6f, pathEffect = dash)
        drawLine(ink.copy(alpha = 0.42f), Offset(center.x, top - 4.dp.toPx()),
            Offset(center.x, bottom + 4.dp.toPx()), stroke * 0.6f, pathEffect = dash)

        fun label(text: String, x: Float, y: Float) {
            drawIntoCanvas {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = dimension.toArgb()
                    textSize = 9.sp.toPx()
                    textAlign = Paint.Align.CENTER
                }
                it.nativeCanvas.drawText(text, x, y, paint)
            }
        }
        val vertical = profile == StockProfile.HEXAGON
        if (vertical) {
            val x = left - 11.dp.toPx()
            drawBlueprintArrowLine(Offset(x, top), Offset(x, bottom), dimension, stroke * 0.72f, 4.dp.toPx())
            label("S", x - 6.dp.toPx(), center.y + 3.dp.toPx())
        } else {
            val y = h * 0.77f
            drawLine(dimension, Offset(left, bottom), Offset(left, y + 2.dp.toPx()), stroke * 0.6f)
            drawLine(dimension, Offset(right, bottom), Offset(right, y + 2.dp.toPx()), stroke * 0.6f)
            drawBlueprintArrowLine(Offset(left, y), Offset(right, y), dimension, stroke * 0.72f, 4.dp.toPx())
            label(if (profile == StockProfile.ROUND_BAR || profile == StockProfile.ROUND_TUBE) "ØD" else "A",
                center.x, h * 0.97f)
        }
        if (profile == StockProfile.RECTANGLE || profile == StockProfile.RECT_TUBE) {
            val x = left - 9.dp.toPx()
            drawBlueprintArrowLine(Offset(x, top), Offset(x, bottom), dimension, stroke * 0.72f, 4.dp.toPx())
            label("B", x - 5.dp.toPx(), center.y + 3.dp.toPx())
        }
        if (profile == StockProfile.ROUND_TUBE || profile == StockProfile.RECT_TUBE) {
            val anchor = Offset(right - 3.dp.toPx(), center.y - h * 0.11f)
            val leader = Offset(right + 8.dp.toPx(), center.y - h * 0.22f)
            drawLine(dimension, anchor, leader, stroke * 0.72f)
            label("s", leader.x + 5.dp.toPx(), leader.y)
        }
    }
}

private fun DrawScope.drawBlueprintArrowLine(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float,
    headLen: Float
) {
    drawLine(color, start, end, strokeWidth, cap = StrokeCap.Round)
    val angle = atan2(end.y - start.y, end.x - start.x)
    drawSingleArrowHead(start, angle, color, headLen)
    drawSingleArrowHead(end, angle + PI.toFloat(), color, headLen)
}

private fun DrawScope.drawSingleArrowHead(
    tip: Offset,
    dirAwayFromTipRad: Float,
    color: Color,
    headLen: Float
) {
    val spread = 0.30f
    val p1 = Offset(tip.x + headLen * cos(dirAwayFromTipRad + spread), tip.y + headLen * sin(dirAwayFromTipRad + spread))
    val p2 = Offset(tip.x + headLen * cos(dirAwayFromTipRad - spread), tip.y + headLen * sin(dirAwayFromTipRad - spread))
    val tri = Path().apply {
        moveTo(tip.x, tip.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); close()
    }
    drawPath(tri, color)
}

@Composable
private fun QtyStepButton(symbol: String, palette: WorkshopPalette, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardAlt)
            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
    }
}

@Composable
private fun MaterialPickerDialog(
    palette: WorkshopPalette,
    currentMaterialId: String,
    onSelect: (MaterialInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var expandedGroup by remember { mutableStateOf(MaterialsDatabase.findById(currentMaterialId).group) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(20.dp))
                .background(palette.bg)
                .border(1.dp, palette.border, RoundedCornerShape(20.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.card)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Выберите материал", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text(
                    text = "✕",
                    fontSize = 18.sp,
                    color = palette.textSecondary,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onDismiss).padding(6.dp)
                )
            }
            HorizontalDivider(color = palette.border)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MaterialsDatabase.groups.forEach { group ->
                    val isExpanded = expandedGroup == group
                    val items = remember(group) { MaterialsDatabase.materialsInGroup(group) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.card)
                            .border(
                                width = if (isExpanded) 1.5.dp else 1.dp,
                                color = if (isExpanded) palette.accent else palette.border,
                                shape = RoundedCornerShape(14.dp)
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .clickable { expandedGroup = group }
                        ) {
                            Image(
                                painter = painterResource(id = group.imageRes),
                                contentDescription = group.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)))
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(group.title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                                Text("${items.size} марок", fontSize = 12.sp, color = Color.White.copy(alpha = 0.88f))
                            }
                        }

                        if (isExpanded) {
                            items.forEachIndexed { idx, mat ->
                                val chosen = mat.id == currentMaterialId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (chosen) palette.accentSoft else Color.Transparent)
                                        .clickable { onSelect(mat) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = mat.name,
                                            fontSize = 14.5.sp,
                                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (chosen) palette.accent else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = mat.analogs,
                                            fontSize = 11.5.sp,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (chosen) palette.accent.copy(alpha = 0.18f) else palette.cardAlt)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${MathEvaluator.formatNumber(mat.densityGcm3, 2)} г/см³",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (chosen) palette.accent else palette.textPrimary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                if (idx < items.lastIndex) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.5f), thickness = 0.7.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
