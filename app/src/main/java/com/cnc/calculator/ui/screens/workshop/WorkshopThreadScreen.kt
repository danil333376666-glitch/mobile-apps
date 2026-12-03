package com.cnc.calculator.ui.screens.workshop

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Paint
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cnc.calculator.R
import com.cnc.calculator.logic.*
import com.cnc.calculator.ui.components.BackChevronIcon
import com.cnc.calculator.ui.components.LocalClipboardPopupController
import com.cnc.calculator.ui.components.SettingsGearIcon
import com.cnc.calculator.ui.theme.AppThemeState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private enum class ThreadWizardStep {
    PICK_KIND,
    PICK_DIAMETER,
    PICK_PITCH,
    PICK_TOLERANCE,
    INFO_VIEW
}

fun buildThreadFavoriteKey(
    standard: ThreadStandard,
    kind: ThreadKind,
    size: ThreadSizeOption,
    pitch: ThreadPitchOption,
    tolerance: String
): String {
    val info = ThreadEngine.calculate(standard, kind, size, pitch, tolerance)
    return listOf(
        standard.name,
        kind.name,
        size.id,
        formatThreadDot(pitch.pitchMm, 4),
        tolerance,
        info.designation
    ).joinToString("|")
}

data class ParsedThreadFav(
    val key: String,
    val standard: ThreadStandard,
    val kind: ThreadKind,
    val sizeId: String,
    val pitchMm: Double,
    val tolerance: String,
    val displayLabel: String
)

fun parseThreadFavoriteKey(key: String): ParsedThreadFav? {
    val parts = key.split("|")
    if (parts.size < 6) return null
    val std = runCatching { ThreadStandard.valueOf(parts[0]) }.getOrNull() ?: return null
    val kind = runCatching { ThreadKind.valueOf(parts[1]) }.getOrNull() ?: return null
    val sizeId = parts[2]
    val pitch = parts[3].toDoubleOrNull() ?: return null
    val tol = parts[4]
    val label = parts[5]
    return ParsedThreadFav(key, std, kind, sizeId, pitch, tol, label)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WorkshopThreadScreen(
    isDarkTheme: Boolean,
    favoriteThreads: List<String>,
    initialFavoriteKey: String? = null,
    onToggleFavoriteThread: (String) -> Boolean,
    onExitModule: () -> Unit
) {
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDarkTheme, accentId) { workshopPalette(isDarkTheme) }
    val view = LocalView.current
    val context = LocalContext.current
    val toastController = LocalClipboardPopupController.current

    var selectedStandard by remember { mutableStateOf(ThreadStandard.METRIC) }
    var step by remember { mutableStateOf(ThreadWizardStep.PICK_KIND) }
    var selectedKind by remember { mutableStateOf(ThreadKind.EXTERNAL) }
    var selectedSize by remember { mutableStateOf(ThreadEngine.sizesFor(ThreadStandard.METRIC).first { it.nominalDiameterMm == 12.0 }) }
    var selectedPitch by remember { mutableStateOf(selectedSize.pitchOptions.first()) }
    var selectedTolerance by remember { mutableStateOf("6g") }
    var diameterQuery by remember { mutableStateOf("") }

    var showStandardDialog by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var isProfileFullscreen by remember { mutableStateOf(false) }
    var showNumericValuesOnDrawing by remember { mutableStateOf(false) }

    // Rotate device to horizontal landscape when fullscreen blueprint is open; restore portrait on exit
    DisposableEffect(isProfileFullscreen) {
        val activity = context.findActivity()
        if (isProfileFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    LaunchedEffect(initialFavoriteKey) {
        if (initialFavoriteKey != null) {
            val parsed = parseThreadFavoriteKey(initialFavoriteKey)
            if (parsed != null) {
                selectedStandard = parsed.standard
                selectedKind = parsed.kind
                val sizes = ThreadEngine.sizesFor(parsed.standard)
                val matchedSize = sizes.firstOrNull { it.id == parsed.sizeId } ?: sizes.first()
                selectedSize = matchedSize
                selectedPitch = matchedSize.pitchOptions.minByOrNull { abs(it.pitchMm - parsed.pitchMm) }
                    ?: matchedSize.pitchOptions.first()
                selectedTolerance = parsed.tolerance
                step = ThreadWizardStep.INFO_VIEW
            }
        }
    }

    fun navigateBack() {
        when {
            isProfileFullscreen -> {
                isProfileFullscreen = false
            }
            showProfileSheet -> {
                showProfileSheet = false
                isProfileFullscreen = false
            }
            step == ThreadWizardStep.PICK_KIND -> onExitModule()
            step == ThreadWizardStep.PICK_DIAMETER -> step = ThreadWizardStep.PICK_KIND
            step == ThreadWizardStep.PICK_PITCH -> step = ThreadWizardStep.PICK_DIAMETER
            step == ThreadWizardStep.PICK_TOLERANCE -> {
                if (selectedSize.pitchOptions.size <= 1) step = ThreadWizardStep.PICK_DIAMETER
                else step = ThreadWizardStep.PICK_PITCH
            }
            step == ThreadWizardStep.INFO_VIEW -> step = ThreadWizardStep.PICK_TOLERANCE
        }
    }

    BackHandler(enabled = showProfileSheet || isProfileFullscreen || step != ThreadWizardStep.PICK_KIND) {
        navigateBack()
    }

    fun handleLongPressFavorite(tol: String) {
        val key = buildThreadFavoriteKey(selectedStandard, selectedKind, selectedSize, selectedPitch, tol)
        if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val added = onToggleFavoriteThread(key)
        toastController?.showToast(
            if (added) "Резьба добавлена в Избранное" else "Удалено из Избранного"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        // Hide the normal portrait chrome while landscape fullscreen blueprint is active
        if (!isProfileFullscreen) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Single Top Header Bar: Settings gear ONLY on PICK_KIND; Compass ONLY on INFO_VIEW; NO star anywhere
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.card)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable { navigateBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        BackChevronIcon(color = palette.textPrimary, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        val title = when (step) {
                            ThreadWizardStep.PICK_KIND -> "Тип резьбы"
                            ThreadWizardStep.PICK_DIAMETER -> "Выберите диаметр"
                            ThreadWizardStep.PICK_PITCH -> "Выберите шаг"
                            ThreadWizardStep.PICK_TOLERANCE -> "Выберите допуск"
                            ThreadWizardStep.INFO_VIEW -> "Информация о резьбе"
                        }
                        Text(
                            text = title,
                            fontSize = if (step == ThreadWizardStep.PICK_KIND) 20.sp else 19.sp,
                            fontWeight = if (step == ThreadWizardStep.PICK_KIND) FontWeight.Bold else FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (step == ThreadWizardStep.PICK_KIND) {
                            Text(
                                text = "${selectedStandard.code}\n${selectedStandard.title}",
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                color = palette.textSecondary,
                                maxLines = 2
                            )
                        }
                    }

                    if (step == ThreadWizardStep.INFO_VIEW) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable {
                                    showProfileSheet = !showProfileSheet
                                    if (!showProfileSheet) isProfileFullscreen = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            CompassDraftIcon(
                                color = if (showProfileSheet) palette.accent else palette.textPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Settings gear ONLY on PICK_KIND screen!
                    if (step == ThreadWizardStep.PICK_KIND) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { showStandardDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            SettingsGearIcon(color = palette.textPrimary, modifier = Modifier.size(23.dp))
                        }
                    }
                }
                HorizontalDivider(color = palette.border, thickness = 1.dp)

                when (step) {
                    ThreadWizardStep.PICK_KIND -> {
                        // Cards & illustrations reduced by 10% and centered cleanly on screen
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 36.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ThreadKindBigCard(
                                title = "ВНУТРЕННЯЯ РЕЗЬБА",
                                imageRes = R.drawable.thread_internal_icon,
                                palette = palette,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .heightIn(min = 205.dp, max = 248.dp),
                                onClick = {
                                    selectedKind = ThreadKind.INTERNAL
                                    diameterQuery = ""
                                    step = ThreadWizardStep.PICK_DIAMETER
                                }
                            )
                            ThreadKindBigCard(
                                title = "НАРУЖНАЯ РЕЗЬБА",
                                imageRes = R.drawable.thread_external_icon,
                                palette = palette,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .heightIn(min = 205.dp, max = 248.dp),
                                onClick = {
                                    selectedKind = ThreadKind.EXTERNAL
                                    diameterQuery = ""
                                    step = ThreadWizardStep.PICK_DIAMETER
                                }
                            )
                        }
                    }

                    ThreadWizardStep.PICK_DIAMETER -> {
                        val allSizes = remember(selectedStandard) { ThreadEngine.sizesFor(selectedStandard) }
                        val filteredSizes = remember(allSizes, diameterQuery) {
                            val q = diameterQuery.trim().lowercase().replace(',', '.')
                            if (q.isEmpty()) allSizes
                            else allSizes.filter {
                                it.label.lowercase().contains(q) ||
                                    formatThreadDot(it.nominalDiameterMm).contains(q)
                            }
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.card)
                                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicTextField(
                                    value = diameterQuery,
                                    onValueChange = { diameterQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 16.sp),
                                    cursorBrush = SolidColor(palette.accent),
                                    modifier = Modifier.weight(1f).clearFocusOnKeyboardDismiss(),
                                    decorationBox = { inner ->
                                        if (diameterQuery.isEmpty()) {
                                            Text(
                                                text = when (selectedStandard) {
                                                    ThreadStandard.METRIC -> "Поиск диаметра (M1 – M600)..."
                                                    ThreadStandard.UNIFIED -> "Поиск (1/4, #10, 1/2...)"
                                                    ThreadStandard.TRAPEZOIDAL -> "Поиск (Tr10 – Tr300)..."
                                                    ThreadStandard.PIPE_G -> "Поиск (G 1/8 – G 6)..."
                                                },
                                                color = palette.textMuted,
                                                fontSize = 14.5.sp
                                            )
                                        }
                                        inner()
                                    }
                                )
                                if (diameterQuery.isNotEmpty()) {
                                    Text(
                                        text = "✕",
                                        fontSize = 16.sp,
                                        color = palette.textSecondary,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { diameterQuery = "" }
                                            .padding(6.dp)
                                    )
                                }
                            }

                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredSizes, key = { it.id }) { sz ->
                                    ThreadLargeSelectCard(
                                        text = sz.label,
                                        palette = palette,
                                        onClick = {
                                            selectedSize = sz
                                            if (sz.pitchOptions.size == 1) {
                                                selectedPitch = sz.pitchOptions.first()
                                                step = ThreadWizardStep.PICK_TOLERANCE
                                            } else {
                                                step = ThreadWizardStep.PICK_PITCH
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    ThreadWizardStep.PICK_PITCH -> {
                        val options = selectedSize.pitchOptions
                        val coarse = options.filter { it.group == PitchGroup.COARSE }
                        val fine = options.filter { it.group == PitchGroup.FINE }
                        val superFine = options.filter { it.group == PitchGroup.SUPER_FINE }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (coarse.isNotEmpty()) {
                                PitchBigSectionHeader(PitchGroup.COARSE.title, palette)
                                coarse.forEach { opt ->
                                    ThreadLargeSelectCard(
                                        text = opt.displayLabel,
                                        palette = palette,
                                        onClick = {
                                            selectedPitch = opt
                                            step = ThreadWizardStep.PICK_TOLERANCE
                                        }
                                    )
                                }
                            }
                            if (fine.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                PitchBigSectionHeader(PitchGroup.FINE.title, palette)
                                fine.forEach { opt ->
                                    ThreadLargeSelectCard(
                                        text = opt.displayLabel,
                                        palette = palette,
                                        onClick = {
                                            selectedPitch = opt
                                            step = ThreadWizardStep.PICK_TOLERANCE
                                        }
                                    )
                                }
                            }
                            if (superFine.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                PitchBigSectionHeader(PitchGroup.SUPER_FINE.title, palette)
                                superFine.forEach { opt ->
                                    ThreadLargeSelectCard(
                                        text = opt.displayLabel,
                                        palette = palette,
                                        onClick = {
                                            selectedPitch = opt
                                            step = ThreadWizardStep.PICK_TOLERANCE
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    ThreadWizardStep.PICK_TOLERANCE -> {
                        val classes = ThreadEngine.tolerancesFor(selectedStandard, selectedKind)
                        val prefix = if (selectedStandard == ThreadStandard.PIPE_G) selectedSize.label else selectedPitch.displayLabel
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(classes) { tol ->
                                val rowLabel = if (selectedStandard == ThreadStandard.PIPE_G && selectedKind == ThreadKind.INTERNAL) {
                                    "$prefix ($tol)"
                                } else {
                                    "$prefix - $tol"
                                }
                                val key = buildThreadFavoriteKey(selectedStandard, selectedKind, selectedSize, selectedPitch, tol)
                                val isSavedFav = key in favoriteThreads

                                ThreadLargeSelectCard(
                                    text = rowLabel,
                                    palette = palette,
                                    highlight = isSavedFav,
                                    onClick = {
                                        selectedTolerance = tol
                                        showProfileSheet = false
                                        isProfileFullscreen = false
                                        step = ThreadWizardStep.INFO_VIEW
                                    },
                                    onLongClick = { handleLongPressFavorite(tol) }
                                )
                            }
                            item {
                                Text(
                                    text = "Удерживайте палец на нужном пункте, чтобы добавить в Избранное",
                                    fontSize = 12.sp,
                                    color = palette.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                )
                            }
                        }
                    }

                    ThreadWizardStep.INFO_VIEW -> {
                        val info = remember(selectedStandard, selectedKind, selectedSize, selectedPitch, selectedTolerance) {
                            ThreadEngine.calculate(
                                standard = selectedStandard,
                                kind = selectedKind,
                                size = selectedSize,
                                pitchOption = selectedPitch,
                                toleranceClass = selectedTolerance
                            )
                        }
                        val currentFavKey = remember(selectedStandard, selectedKind, selectedSize, selectedPitch, selectedTolerance) {
                            buildThreadFavoriteKey(selectedStandard, selectedKind, selectedSize, selectedPitch, selectedTolerance)
                        }
                        val isFav = currentFavKey in favoriteThreads

                        ThreadInfoContent(
                            info = info,
                            isFav = isFav,
                            palette = palette,
                            bottomExtraPadding = if (showProfileSheet) 300.dp else 12.dp,
                            onLongPressHeaderCard = { handleLongPressFavorite(selectedTolerance) }
                        )
                    }
                }
            }
        }

        // Blueprint Sheet (small bottom sheet OR full-screen horizontal landscape matching 15463.jpg!)
        if (step == ThreadWizardStep.INFO_VIEW && (showProfileSheet || isProfileFullscreen)) {
            val info = remember(selectedStandard, selectedKind, selectedSize, selectedPitch, selectedTolerance) {
                ThreadEngine.calculate(
                    standard = selectedStandard,
                    kind = selectedKind,
                    size = selectedSize,
                    pitchOption = selectedPitch,
                    toleranceClass = selectedTolerance
                )
            }
            ThreadProfileOverlaySheet(
                info = info,
                palette = palette,
                isFullscreen = isProfileFullscreen,
                showNumericValues = showNumericValuesOnDrawing,
                onToggleFullscreen = {
                    isProfileFullscreen = !isProfileFullscreen
                    if (!isProfileFullscreen) showProfileSheet = true
                },
                onToggleValues = { showNumericValuesOnDrawing = !showNumericValuesOnDrawing },
                onClose = {
                    showProfileSheet = false
                    isProfileFullscreen = false
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Standard picker dialog ("Выбрать резьбу")
        if (showStandardDialog) {
            ThreadStandardPickerDialog(
                selectedStandard = selectedStandard,
                palette = palette,
                onSelect = { newStd ->
                    if (newStd != selectedStandard) {
                        selectedStandard = newStd
                        val firstSize = ThreadEngine.sizesFor(newStd).first()
                        selectedSize = firstSize
                        selectedPitch = firstSize.pitchOptions.first()
                        selectedTolerance = ThreadEngine.tolerancesFor(newStd, selectedKind).first()
                        showProfileSheet = false
                        isProfileFullscreen = false
                        step = ThreadWizardStep.PICK_KIND
                    }
                    showStandardDialog = false
                },
                onDismiss = { showStandardDialog = false }
            )
        }
    }
}

@Composable
private fun ThreadStandardPickerDialog(
    selectedStandard: ThreadStandard,
    palette: WorkshopPalette,
    onSelect: (ThreadStandard) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Выбрать резьбу",
                fontSize = 23.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            ThreadStandard.entries.forEach { std ->
                val chosen = std == selectedStandard
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(std) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = chosen,
                        onClick = { onSelect(std) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = palette.textPrimary,
                            unselectedColor = palette.textSecondary
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = std.code,
                            fontSize = 14.sp,
                            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                            color = palette.textPrimary
                        )
                        Text(
                            text = std.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadKindBigCard(
    title: String,
    imageRes: Int,
    palette: WorkshopPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .shadow(
                elevation = if (palette.isDark) 4.dp else 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.16f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .clip(shape)
            .background(palette.card)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = title,
            contentScale = ContentScale.Fit,
            colorFilter = if (palette.isDark) ColorFilter.tint(Color(0xFFE6ECF5)) else null,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThreadLargeSelectCard(
    text: String,
    palette: WorkshopPalette,
    highlight: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .shadow(
                elevation = if (palette.isDark) 2.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.12f),
                spotColor = Color.Black.copy(alpha = 0.16f)
            )
            .clip(shape)
            .background(palette.card)
            .border(
                width = if (highlight) 2.dp else 1.dp,
                color = if (highlight) palette.accent else palette.border,
                shape = shape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 18.dp, horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        // +7% larger font size (23.sp * 1.07 = 24.6.sp)
        Text(
            text = text,
            fontSize = 24.6.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PitchBigSectionHeader(title: String, palette: WorkshopPalette) {
    Text(
        text = title,
        fontSize = 21.sp,
        fontWeight = FontWeight.Normal,
        color = palette.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThreadInfoContent(
    info: ThreadInfoResult,
    isFav: Boolean,
    palette: WorkshopPalette,
    bottomExtraPadding: androidx.compose.ui.unit.Dp,
    onLongPressHeaderCard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomExtraPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Card 1: Designation + Full Description + Units + Key Specs (Тип шага shown once!)
        WsCard(
            palette = palette,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.combinedClickable(
                onClick = {},
                onLongClick = onLongPressHeaderCard
            )
        ) {
            Text(
                text = info.designation,
                fontSize = 27.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = info.fullSubtitle,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Единицы измерения: миллиметр",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (isFav) {
                Text(
                    text = "В избранном • удерживайте, чтобы убрать",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            ThreadCompactRow("Тип резьбы", info.kind.title, palette)
            ThreadCompactRow("Диаметр (номинальный)", formatThreadDot(info.diameterMm, 3), palette)
            ThreadCompactRow("Шаг", formatThreadDot(info.pitchMm, 3), palette)
            info.tpi?.let { tpi ->
                ThreadCompactRow("Ниток на дюйм (TPI)", formatThreadDot(tpi, 1), palette)
            }
            ThreadCompactRow("Глубина резьбы", formatThreadDot(info.threadDepthMm, 3), palette, valueColor = palette.accent, boldValue = true)
            ThreadCompactRow("Класс допуска", info.toleranceClass, palette)
            ThreadCompactRow("Тип шага", info.pitchGroup.shortTitle, palette, showDivider = false)
        }

        // Card 2: Exact Diameter Order & Clear Labels (External: d, d2, d1, d3 | Internal: D1, Drill, D2, D)
        WsCard(
            palette = palette,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (info.kind == ThreadKind.EXTERNAL) {
                ThreadDiameterBlock("d - Наружный диаметр", info.majorDim, palette)
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))
                ThreadDiameterBlock("d2 - Средний диаметр", info.pitchDim, palette)
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))
                ThreadDiameterBlock("d1 - Внутренний диаметр базового профиля", info.minorDim, palette)
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentSoft.copy(alpha = 0.72f))
                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    ThreadDiameterBlock("d3 - Диаметр по впадинам наружной резьбы", info.rootDim, palette, highlight = true)
                }
            } else {
                // Exact order matching 15478.jpg: D1 -> Диаметр отверстия под резьбу -> D2 -> D
                ThreadDiameterBlock("D1 - Внутренний диаметр", info.minorDim, palette)
                info.recommendedDrillMm?.let { drill ->
                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Диаметр отверстия под резьбу",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = formatThreadDot(drill, 3),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.blue
                        )
                    }
                }
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))
                ThreadDiameterBlock("D2 - Средний диаметр", info.pitchDim, palette)
                HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentSoft.copy(alpha = 0.72f))
                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    ThreadDiameterBlock("D - Наружный диаметр", info.majorDim, palette, highlight = true)
                }
            }
        }

        // Card 3: Complete Profile Geometry (normal uniform 8.dp spacing, NO empty gap!)
        WsCard(palette = palette) {
            WsKeyValueRow("H - Высота исходного треугольника профиля", formatThreadDot(info.hTriangle, 3), palette)
            WsKeyValueRow("5H/8 - Рабочая высота профиля", formatThreadDot(info.h58, 3), palette)
            WsKeyValueRow("H/8 - Усечение вершины", formatThreadDot(info.h18, 3), palette)
            WsKeyValueRow("H/4 - Усечение впадины", formatThreadDot(info.h14, 3), palette)
            WsKeyValueRow("3H/8 - Суммарное усечение", formatThreadDot(info.h38, 3), palette)
            WsKeyValueRow("P/2 - Полушаг", formatThreadDot(info.pHalf, 3), palette)
            WsKeyValueRow("P/4 - Четверть шага", formatThreadDot(info.pQuarter, 3), palette)
            WsKeyValueRow("P/8 - Одна восьмая шага", formatThreadDot(info.pEighth, 3), palette)
            WsKeyValueRow("Cmin - Минимальное усечение вершины", formatThreadDot(info.cMin, 3), palette)
            WsKeyValueRow("Cmax - Максимальное усечение вершины", formatThreadDot(info.cMax, 3), palette)
            WsKeyValueRow("Rmax - Макс. радиус закругления впадины", formatThreadDot(info.rMax, 3), palette)
            WsKeyValueRow("Rmin - Мин. радиус закругления впадины", formatThreadDot(info.rMin, 3), palette, showDivider = false)
        }
    }
}

@Composable
private fun ThreadCompactRow(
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
            .padding(vertical = 4.dp),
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
        HorizontalDivider(color = palette.border.copy(alpha = 0.55f), thickness = 0.7.dp)
    }
}

@Composable
private fun ThreadDiameterBlock(
    title: String,
    range: ThreadDimRange,
    palette: WorkshopPalette,
    highlight: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                lineHeight = 18.sp,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
                color = if (highlight) palette.accent else palette.textPrimary,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = formatThreadDot(range.nominal, 3),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            if (range.hasDeviation) {
                Spacer(modifier = Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.End) {
                    val hasUp = abs(range.upperDev) > 1e-6
                    val hasLo = abs(range.lowerDev) > 1e-6
                    if (hasUp) {
                        Text(fmtDevDot(range.upperDev), fontSize = 12.sp, lineHeight = 14.sp, color = palette.textSecondary)
                    }
                    if (hasLo) {
                        Text(fmtDevDot(range.lowerDev), fontSize = 12.sp, lineHeight = 14.sp, color = palette.textSecondary)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                Text("мин", fontSize = 12.sp, color = palette.textMuted)
                Text(formatThreadDot(range.min, 3), fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("сред.", fontSize = 12.sp, color = palette.textMuted)
                Text(formatThreadDot(range.avg, 3), fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = if (highlight) palette.accent else palette.textPrimary)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("макс", fontSize = 12.sp, color = palette.textMuted)
                Text(formatThreadDot(range.max, 3), fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            }
        }
    }
}

/**
 * Interactive Zoomable & Pannable CAD Thread Profile Overlay
 * - Small bottom sheet: [ ] fullscreen (top-left), X close (top-right), Symbols<->Values toggle (bottom-left)
 * - Landscape fullscreen (15463.jpg exact match): <- back arrow (top-left), Symbols<->Values toggle (bottom-left)
 * - Pinch-to-zoom (minScale = 1f, maxScale = 5f) + bounded pan + double-tap reset in BOTH modes!
 */
@Composable
private fun ThreadProfileOverlaySheet(
    info: ThreadInfoResult,
    palette: WorkshopPalette,
    isFullscreen: Boolean,
    showNumericValues: Boolean,
    onToggleFullscreen: () -> Unit,
    onToggleValues: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var zoomScale by remember(isFullscreen) { mutableFloatStateOf(1f) }
    var panOffset by remember(isFullscreen) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val sheetShape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val sheetBg = if (palette.isDark) Color(0xFF151921) else Color(0xFFFFFFFF)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxHeight(0.37f))
            .shadow(if (isFullscreen) 0.dp else 16.dp, sheetShape)
            .clip(sheetShape)
            .background(sheetBg)
            .then(if (isFullscreen) Modifier else Modifier.border(1.dp, palette.border, sheetShape))
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(isFullscreen) {
                detectTapGestures(
                    onDoubleTap = {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                    }
                )
            }
            .pointerInput(isFullscreen) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (zoomScale * zoom).coerceIn(1f, 5f)
                    if (nextScale <= 1.01f) {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                    } else {
                        val maxX = viewportSize.width * (nextScale - 1f) * 0.5f
                        val maxY = viewportSize.height * (nextScale - 1f) * 0.5f
                        zoomScale = nextScale
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                            y = (panOffset.y + pan.y).coerceIn(-maxY, maxY)
                        )
                    }
                }
            }
    ) {
        // Exact 60° CAD Blueprint Canvas with smooth hardware-accelerated zoom & pan
        ReferenceThreadBlueprintCanvas(
            info = info,
            palette = palette,
            isFullscreen = isFullscreen,
            showNumericValues = showNumericValues,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                }
        )

        if (isFullscreen) {
            // Landscape Fullscreen Chrome (exact match to 15463.jpg: <- top-left arrow + bottom-left value toggle)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(sheetBg.copy(alpha = 0.85f))
                    .clickable(onClick = onToggleFullscreen),
                contentAlignment = Alignment.Center
            ) {
                BackChevronIcon(color = palette.textPrimary, modifier = Modifier.size(23.dp))
            }
        } else {
            // Small Sheet Chrome: [ ] fullscreen (top-left) + X close (top-right)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(sheetBg.copy(alpha = 0.86f))
                    .clickable(onClick = onToggleFullscreen),
                contentAlignment = Alignment.Center
            ) {
                FullscreenCornerIcon(
                    expanded = false,
                    color = palette.textPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(sheetBg.copy(alpha = 0.86f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text("✕", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
            }
        }

        // Bottom-left Symbols <-> Numeric Values Toggle Button inside blueprint frame
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = 10.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(sheetBg.copy(alpha = 0.92f))
                .border(1.dp, palette.border, CircleShape)
                .clickable(onClick = onToggleValues),
            contentAlignment = Alignment.Center
        ) {
            LayersToggleIcon(
                showingValues = showNumericValues,
                color = if (showNumericValues) palette.accent else palette.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Exact 1-to-1 CAD Blueprint matching 15463.jpg (landscape) and 15459.jpg / 15457.jpg (portrait sheet):
 * Uses a SINGLE uniform virtual coordinate space (VW = 660, VH = 390) with exact 60° equilateral tooth geometry
 * (H = P * sqrt(3)/2) so angles, proportions, filled CAD arrows, and labels never distort or clip!
 */
@Composable
private fun ReferenceThreadBlueprintCanvas(
    info: ThreadInfoResult,
    palette: WorkshopPalette,
    isFullscreen: Boolean,
    showNumericValues: Boolean,
    modifier: Modifier = Modifier
) {
    val nutFill = if (palette.isDark) Color(0xFF28301D) else Color(0xFFF6FBD8)
    val boltFill = if (palette.isDark) Color(0xFF1F2B38) else Color(0xFFCCDCE8)
    val mainLine = if (palette.isDark) Color(0xFFE9EEF5) else Color(0xFF1A1F26)
    val dimLine = if (palette.isDark) Color(0xFF9EA8B8) else Color(0xFF3A424E)
    val labelArgb = mainLine.toArgb()

    val txtP = if (showNumericValues) formatThreadDot(info.pitchMm, 3) else "P"
    val txtP2 = if (showNumericValues) formatThreadDot(info.pHalf, 3) else "P/2"
    val txtP8 = if (showNumericValues) formatThreadDot(info.pEighth, 3) else "P/8"
    val txtH8 = if (showNumericValues) formatThreadDot(info.h18, 3) else "H/8"
    val txtH = if (showNumericValues) formatThreadDot(info.hTriangle, 3) else "H"
    val txt3H8 = if (showNumericValues) formatThreadDot(info.h38, 3) else "3H/8"
    val txtH3 = if (showNumericValues) formatThreadDot(info.threadDepthMm, 3) else if (info.kind == ThreadKind.EXTERNAL) "(h3) 17H/24" else "(H1) 5H/8"
    val txtH4 = if (showNumericValues) formatThreadDot(info.h14, 3) else "H/4"
    val txtP4 = if (showNumericValues) formatThreadDot(info.pQuarter, 3) else "P/4"
    val txtAngle = "${info.profileAngleDeg}°"
    val txtR = if (showNumericValues) "R ${formatThreadDot(info.rMin, 3)}-${formatThreadDot(info.rMax, 3)}" else "R"
    val txtC = if (showNumericValues) "${formatThreadDot(info.cMin, 3)}-${formatThreadDot(info.cMax, 3)}" else "C"

    fun rangeLabel(r: ThreadDimRange): String {
        val lo = formatThreadDot(r.min, 3)
        val hi = formatThreadDot(r.max, 3)
        return if (lo == hi) "Ø$lo" else "Ø$lo-$hi"
    }

    val isExternal = info.kind == ThreadKind.EXTERNAL
    val txtD3 = if (showNumericValues) rangeLabel(info.rootDim) else "d3"
    val txtD1 = if (showNumericValues) rangeLabel(info.minorDim) else if (isExternal) "d1" else "D1"
    val txtD2 = if (showNumericValues) rangeLabel(info.pitchDim) else if (isExternal) "d2" else "D2"
    val txtD = if (showNumericValues) rangeLabel(info.majorDim) else if (isExternal) "d" else "D"

    Canvas(modifier = modifier) {
        val cw = size.width
        val ch = size.height
        if (cw <= 1f || ch <= 1f) return@Canvas

        // Tight virtual CAD canvas: starts flush at x=30 (blue left edge) and ends tight at x=596 (right after d/D)
        val vLeft = if (isFullscreen) 12f else 32f
        val vRight = 594f
        val vw = vRight - vLeft
        val vh = 406f
        val padH = if (isFullscreen) cw * 0.04f else 0f
        val padV = if (isFullscreen) ch * 0.01f else 0f
        val sc = min((cw - padH * 2f) / vw, (ch - padV * 2f) / vh)
        val ox = if (isFullscreen) (cw - vw * sc) * 0.5f - vLeft * sc else -vLeft * sc
        val oy = if (isFullscreen) (ch - vh * sc) * 0.5f else (ch - vh * sc) * 0.5f

        fun vx(x: Float) = ox + x * sc
        fun vy(y: Float) = oy + y * sc
        fun vs(v: Float) = v * sc

        // Exact 60° equilateral thread triangle geometry in virtual units!
        val pV = 236f
        val hV = pV * (sqrt(3.0).toFloat() / 2f) // 204.38f — exact 60° flanks!
        val xMid = 266f                          // center of main tooth crest
        val xLeftRoot = xMid - pV * 0.50f        // 148f
        val xRightRoot = xMid + pV * 0.50f       // 384f
        val xFarLeft = xMid - pV * 0.86f         // 63f
        val xFarRight = xMid + pV * 0.78f        // 450f

        val yTopApex = 86f
        val yBotApex = yTopApex + hV             // 290.38f
        val yCrest = yTopApex + hV * (1f / 8f)   // 111.55f (d)
        val yPitch = yTopApex + hV * 0.50f       // 188.19f (d2)
        val yFlatRoot = yBotApex - hV * (1f / 4f)// 239.29f (d1)
        val yRoundRoot = yBotApex - hV * (1f / 6f)// 256.32f (d3)
        val yAxisBot = 402f                      // horizontal center axis line at bottom

        val xLeftPitch = xMid - pV * 0.25f       // 207f
        val xRightPitch = xMid + pV * 0.25f      // 325f
        val xNextPitch = xMid + pV * 0.75f       // 443f

        // Compute flank x-offset at any y: dx = (y - yTopApex) * tan(30 deg) = (y - yTopApex) / sqrt(3)
        val invSqrt3 = 1f / sqrt(3.0).toFloat()
        val halfCrestW = (yCrest - yTopApex) * invSqrt3 // P/16
        val halfFlatRootW = (yBotApex - yFlatRoot) * invSqrt3 // P/8 (full width = P/4)

        val dash = PathEffect.dashPathEffect(floatArrayOf(vs(7f), vs(4f)), 0f)
        val axisDash = PathEffect.dashPathEffect(floatArrayOf(vs(16f), vs(5f), vs(3f), vs(5f)), 0f)

        // 1. Organic light yellow-green Internal Thread region ("Внутренняя резьба")
        val nutPath = Path().apply {
            moveTo(vx(56f), vy(0f))
            lineTo(vx(454f), vy(0f))
            cubicTo(vx(468f), vy(65f), vx(464f), vy(140f), vx(xFarRight), vy(yTopApex + (xFarRight - xRightRoot) * sqrt(3f) - hV + hV))
            // Exact follow along right flank down into right root, over main tooth, into left root, up left flank
            lineTo(vx(xFarRight), vy(yCrest + hV * 0.25f))
            lineTo(vx(xRightRoot + halfFlatRootW), vy(yFlatRoot))
            quadraticTo(vx(xRightRoot), vy(yRoundRoot + 10f), vx(xRightRoot - halfFlatRootW), vy(yFlatRoot))
            lineTo(vx(xMid + halfCrestW), vy(yCrest))
            lineTo(vx(xMid - halfCrestW), vy(yCrest))
            lineTo(vx(xLeftRoot + halfFlatRootW), vy(yFlatRoot))
            quadraticTo(vx(xLeftRoot), vy(yRoundRoot + 10f), vx(xLeftRoot - halfFlatRootW), vy(yFlatRoot))
            lineTo(vx(xFarLeft), vy(yCrest + hV * 0.14f))
            cubicTo(vx(52f), vy(110f), vx(46f), vy(52f), vx(56f), vy(0f))
            close()
        }
        drawPath(nutPath, nutFill)

        // 2. Organic light blue-grey External Thread region ("Наружная резьба")
        val boltPath = Path().apply {
            moveTo(vx(xFarLeft), vy(yCrest + hV * 0.14f))
            lineTo(vx(xLeftRoot - halfFlatRootW), vy(yFlatRoot))
            quadraticTo(vx(xLeftRoot), vy(yRoundRoot + 10f), vx(xLeftRoot + halfFlatRootW), vy(yFlatRoot))
            lineTo(vx(xMid - halfCrestW), vy(yCrest))
            lineTo(vx(xMid + halfCrestW), vy(yCrest))
            lineTo(vx(xRightRoot - halfFlatRootW), vy(yFlatRoot))
            quadraticTo(vx(xRightRoot), vy(yRoundRoot + 10f), vx(xRightRoot + halfFlatRootW), vy(yFlatRoot))
            lineTo(vx(xFarRight), vy(yCrest + hV * 0.25f))
            cubicTo(vx(462f), vy(238f), vx(440f), vy(305f), vx(456f), vy(yAxisBot))
            lineTo(if (isFullscreen) vx(36f) else 0f, vy(yAxisBot))
            cubicTo(if (isFullscreen) vx(20f) else 0f, vy(328f), if (isFullscreen) vx(44f) else 0f, vy(250f), if (isFullscreen) vx(42f) else 0f, vy(195f))
            close()
        }
        drawPath(boltPath, boltFill)

        val thinW = vs(0.95f).coerceAtLeast(1f)
        val medW = vs(1.35f).coerceAtLeast(1.4f)
        val boldW = vs(2.1f).coerceAtLeast(2.0f)

        // 3. Theoretical sharp 60° apex triangles (thin lines)
        drawLine(dimLine, Offset(vx(xMid - halfCrestW), vy(yCrest)), Offset(vx(xMid), vy(yTopApex)), thinW)
        drawLine(dimLine, Offset(vx(xMid + halfCrestW), vy(yCrest)), Offset(vx(xMid), vy(yTopApex)), thinW)
        // Rounded internal root groove above bolt flat crest (just like 15463.jpg!)
        val topClearArc = Path().apply {
            moveTo(vx(xMid - halfCrestW), vy(yCrest))
            quadraticTo(vx(xMid), vy(yTopApex + 5f), vx(xMid + halfCrestW), vy(yCrest))
        }
        drawPath(topClearArc, mainLine, style = Stroke(medW))

        // Left & right sharp root V-apices
        drawLine(dimLine, Offset(vx(xLeftRoot - halfFlatRootW), vy(yFlatRoot)), Offset(vx(xLeftRoot), vy(yBotApex)), thinW)
        drawLine(dimLine, Offset(vx(xLeftRoot + halfFlatRootW), vy(yFlatRoot)), Offset(vx(xLeftRoot), vy(yBotApex)), thinW)
        drawLine(dimLine, Offset(vx(xRightRoot - halfFlatRootW), vy(yFlatRoot)), Offset(vx(xRightRoot), vy(yBotApex)), thinW)
        drawLine(dimLine, Offset(vx(xRightRoot + halfFlatRootW), vy(yFlatRoot)), Offset(vx(xRightRoot), vy(yBotApex)), thinW)

        // 4. Bold black main thread contour + flat root chords (H/4)
        val yFarLeftFlank = yBotApex - (xLeftRoot - xFarLeft) * sqrt(3f)
        val yFarRightFlank = yBotApex - (xFarRight - xRightRoot) * sqrt(3f)
        val mainContour = Path().apply {
            moveTo(vx(xFarLeft), vy(yFarLeftFlank))
            lineTo(vx(xLeftRoot - halfFlatRootW), vy(yFlatRoot))
            quadraticTo(vx(xLeftRoot), vy(yRoundRoot + 10f), vx(xLeftRoot + halfFlatRootW), vy(yFlatRoot))
            lineTo(vx(xMid - halfCrestW), vy(yCrest))
            lineTo(vx(xMid + halfCrestW), vy(yCrest))
            lineTo(vx(xRightRoot - halfFlatRootW), vy(yFlatRoot))
            quadraticTo(vx(xRightRoot), vy(yRoundRoot + 10f), vx(xRightRoot + halfFlatRootW), vy(yFlatRoot))
            lineTo(vx(xFarRight), vy(yFarRightFlank))
        }
        drawPath(mainContour, mainLine, style = Stroke(boldW, cap = StrokeCap.Round))

        // Horizontal H/4 root flat lines (exact match to 15463.jpg)
        drawLine(mainLine, Offset(vx(xLeftRoot - halfFlatRootW), vy(yFlatRoot)), Offset(vx(xLeftRoot + halfFlatRootW), vy(yFlatRoot)), medW)
        drawLine(mainLine, Offset(vx(xRightRoot - halfFlatRootW), vy(yFlatRoot)), Offset(vx(xRightRoot + halfFlatRootW), vy(yFlatRoot)), medW)

        // 5. Centerlines: Pitch line (d2), left-root vertical centerline, bottom shaft axis
        drawLine(dimLine, Offset(vx(52f), vy(yPitch)), Offset(vx(532f), vy(yPitch)), thinW, pathEffect = axisDash)
        drawLine(dimLine, Offset(vx(xLeftRoot), vy(145f)), Offset(vx(xLeftRoot), vy(yBotApex + 8f)), thinW, pathEffect = axisDash)
        drawLine(dimLine, Offset(vx(10f), vy(yAxisBot)), Offset(vx(660f), vy(yAxisBot)), thinW, pathEffect = axisDash)

        // 6. Top Horizontal Dimensions: P, P/2, P/8 + Vertical H/8
        val yDimP = 32f
        val yDimP2 = 52f
        val yDimP8 = 72f
        drawLine(dimLine, Offset(vx(xLeftPitch), vy(yPitch)), Offset(vx(xLeftPitch), vy(yDimP - 5f)), thinW)
        drawLine(dimLine, Offset(vx(xRightPitch), vy(yPitch)), Offset(vx(xRightPitch), vy(yDimP2 - 5f)), thinW)
        drawLine(dimLine, Offset(vx(xNextPitch), vy(yPitch)), Offset(vx(xNextPitch), vy(yDimP - 5f)), thinW)
        drawLine(dimLine, Offset(vx(xMid - halfCrestW), vy(yCrest)), Offset(vx(xMid - halfCrestW), vy(yDimP8 - 4f)), thinW)
        drawLine(dimLine, Offset(vx(xMid + halfCrestW), vy(yCrest)), Offset(vx(xMid + halfCrestW), vy(yDimP8 - 4f)), thinW)

        drawCadArrowLine(Offset(vx(xLeftPitch), vy(yDimP)), Offset(vx(xNextPitch), vy(yDimP)), dimLine, thinW, vs(6.5f))
        drawCadArrowLine(Offset(vx(xLeftPitch), vy(yDimP2)), Offset(vx(xRightPitch), vy(yDimP2)), dimLine, thinW, vs(6.5f))
        drawCadArrowLine(Offset(vx(xMid - halfCrestW), vy(yDimP8)), Offset(vx(xMid + halfCrestW), vy(yDimP8)), dimLine, thinW, vs(5.5f))

        // Vertical H/8 to the right of top apex
        val xH8 = xMid + 42f
        drawLine(dimLine, Offset(vx(xMid), vy(yTopApex)), Offset(vx(xH8 + 8f), vy(yTopApex)), thinW)
        drawLine(dimLine, Offset(vx(xMid + halfCrestW), vy(yCrest)), Offset(vx(580f), vy(yCrest)), thinW)
        drawCadArrowLine(Offset(vx(xH8), vy(yTopApex)), Offset(vx(xH8), vy(yCrest)), dimLine, thinW, vs(5.2f))

        // 7. Vertical H, 3H/8, and (h3) 17H/24
        drawLine(dimLine, Offset(vx(xMid), vy(yBotApex)), Offset(vx(xRightRoot + 6f), vy(yBotApex)), thinW)
        drawCadArrowLine(Offset(vx(xMid), vy(yTopApex)), Offset(vx(xMid), vy(yBotApex)), dimLine, thinW, vs(6.5f))

        val x3H8 = xMid + 88f
        drawCadArrowLine(Offset(vx(x3H8), vy(yCrest)), Offset(vx(x3H8), vy(yPitch)), dimLine, thinW, vs(6.0f))

        val xH3 = xRightRoot
        val yDepthEnd = if (isExternal) yRoundRoot + 4f else yFlatRoot
        drawCadArrowLine(Offset(vx(xH3), vy(yCrest)), Offset(vx(xH3), vy(yDepthEnd)), dimLine, thinW, vs(6.0f))

        // 8. Right-root H/4 and P/4
        val xH4 = xRightRoot - halfFlatRootW - 14f
        drawLine(dimLine, Offset(vx(xRightRoot - halfFlatRootW), vy(yFlatRoot)), Offset(vx(xH4 - 6f), vy(yFlatRoot)), thinW)
        drawCadArrowLine(Offset(vx(xH4), vy(yFlatRoot)), Offset(vx(xH4), vy(yBotApex)), dimLine, thinW, vs(5.5f))

        val yP4 = yBotApex + 18f
        drawLine(dimLine, Offset(vx(xRightRoot - halfFlatRootW), vy(yFlatRoot)), Offset(vx(xRightRoot - halfFlatRootW), vy(yP4 + 5f)), thinW)
        drawLine(dimLine, Offset(vx(xRightRoot + halfFlatRootW), vy(yFlatRoot)), Offset(vx(xRightRoot + halfFlatRootW), vy(yP4 + 5f)), thinW)
        drawCadArrowLine(Offset(vx(xRightRoot - halfFlatRootW), vy(yP4)), Offset(vx(xRightRoot + halfFlatRootW), vy(yP4)), dimLine, thinW, vs(5.5f))

        // 9. Left root: 60° angle arc, R radial arrow, and C vertical dimension
        val arcR = 54f
        drawArc(
            color = dimLine,
            startAngle = -120f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = Offset(vx(xLeftRoot - arcR), vy(yBotApex - arcR - 22f)),
            size = Size(vs(arcR * 2f), vs(arcR * 2f)),
            style = Stroke(thinW)
        )
        // R leader arrow pointing to left rounded root arc
        drawCadArrowLine(
            start = Offset(vx(xLeftRoot - 22f), vy(yRoundRoot + 2f)),
            end = Offset(vx(xLeftRoot - 6f), vy(yRoundRoot - 2f)),
            color = dimLine,
            strokeWidth = thinW,
            headLen = vs(5.0f),
            arrowStart = false,
            arrowEnd = true
        )
        // C vertical arrow to right of left root
        val xC = xLeftRoot + 20f
        drawLine(dimLine, Offset(vx(xLeftRoot), vy(yRoundRoot + 4f)), Offset(vx(xC + 6f), vy(yRoundRoot + 4f)), thinW)
        drawLine(dimLine, Offset(vx(xLeftRoot), vy(yBotApex)), Offset(vx(xC + 6f), vy(yBotApex)), thinW)
        drawCadArrowLine(Offset(vx(xC), vy(yRoundRoot + 4f)), Offset(vx(xC), vy(yBotApex)), dimLine, thinW, vs(5.0f))

        // 10. Right-side 4 diameter vertical lines down to bottom axis: d3, d1, d2, d (exact match to 15463.jpg!)
        val xD3 = 442f
        val xD1 = 486f
        val xD2 = 530f
        val xD = 574f

        if (isExternal) {
            drawLine(dimLine, Offset(vx(xRightRoot), vy(yRoundRoot + 4f)), Offset(vx(xD3 + 5f), vy(yRoundRoot + 4f)), thinW)
            drawCadArrowLine(Offset(vx(xD3), vy(yRoundRoot + 4f)), Offset(vx(xD3), vy(yAxisBot)), dimLine, thinW, vs(6.5f), arrowStart = true, arrowEnd = false)
        }
        drawLine(dimLine, Offset(vx(xRightRoot + halfFlatRootW), vy(yFlatRoot)), Offset(vx(xD1 + 5f), vy(yFlatRoot)), thinW)
        drawCadArrowLine(Offset(vx(xD1), vy(yFlatRoot)), Offset(vx(xD1), vy(yAxisBot)), dimLine, thinW, vs(6.5f), arrowStart = true, arrowEnd = false)
        drawCadArrowLine(Offset(vx(xD2), vy(yPitch)), Offset(vx(xD2), vy(yAxisBot)), dimLine, thinW, vs(6.5f), arrowStart = true, arrowEnd = false)
        drawCadArrowLine(Offset(vx(xD), vy(yCrest)), Offset(vx(xD), vy(yAxisBot)), dimLine, thinW, vs(6.5f), arrowStart = true, arrowEnd = false)

        // 11. All crisp CAD text annotations via Native Canvas
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = labelArgb
                textSize = vs(11.5f)
                textAlign = Paint.Align.CENTER
            }
            val pSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = labelArgb
                textSize = vs(if (showNumericValues) 9.4f else 11.0f)
                textAlign = Paint.Align.CENTER
            }
            val pLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = labelArgb
                textSize = vs(12.0f)
                textAlign = Paint.Align.LEFT
            }

            // Region labels matching 15463.jpg
            nc.drawText("Внутренняя резьба", vx(64f), vy(34f), pLeft)
            nc.drawText("Наружная резьба", vx(68f), vy(364f), pLeft)

            // Top P, P/2, P/8
            nc.drawText(txtP, vx((xLeftPitch + xNextPitch) * 0.5f), vy(yDimP - 4.5f), pText)
            nc.drawText(txtP2, vx((xLeftPitch + xRightPitch) * 0.5f), vy(yDimP2 - 4.5f), pText)
            nc.drawText(txtP8, vx(xMid), vy(yDimP8 - 4.5f), pSmall)

            // 60° angle
            nc.drawText(txtAngle, vx(xLeftRoot), vy(yBotApex - arcR - 26f), pSmall)

            // H/4 and P/4
            pText.textAlign = Paint.Align.RIGHT
            nc.drawText(txtH4, vx(xH4 - 5f), vy((yFlatRoot + yBotApex) * 0.5f + 4f), pText)
            nc.drawText(txtP4, vx(xRightRoot - halfFlatRootW - 5f), vy(yP4 + 4f), pText)

            // R and C
            pSmall.textAlign = Paint.Align.RIGHT
            nc.drawText(txtR, vx(xLeftRoot - 25f), vy(yRoundRoot + 6f), pSmall)
            pSmall.textAlign = Paint.Align.LEFT
            nc.drawText(txtC, vx(xC + 4f), vy((yRoundRoot + yBotApex) * 0.5f + 5f), pSmall)

            fun drawVert(txt: String, xV: Float, yV: Float, paint: Paint) {
                nc.save()
                nc.translate(vx(xV), vy(yV))
                nc.rotate(-90f)
                paint.textAlign = Paint.Align.CENTER
                nc.drawText(txt, 0f, 0f, paint)
                nc.restore()
            }

            drawVert(txtH8, xH8 - 5f, (yTopApex + yCrest) * 0.5f, pSmall)
            drawVert(txtH, xMid - 5f, (yTopApex + yBotApex) * 0.5f + 16f, pText)
            drawVert(txt3H8, x3H8 - 5f, (yCrest + yPitch) * 0.5f, pSmall)
            drawVert(txtH3, xH3 - 5f, (yCrest + yDepthEnd) * 0.5f, pSmall)

            val pDiam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = labelArgb
                textSize = vs(if (showNumericValues) 9.4f else 12.0f)
                textAlign = Paint.Align.CENTER
            }
            val pAvg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dimLine.toArgb()
                textSize = vs(7.6f)
                textAlign = Paint.Align.CENTER
            }
            fun drawDiamWithAvg(mainTxt: String, avgVal: Double, xV: Float, yCenterV: Float) {
                if (showNumericValues) {
                    drawVert(mainTxt, xV - 10f, yCenterV, pDiam)
                    drawVert("(сред. ${formatThreadDot(avgVal, 3)})", xV - 2.5f, yCenterV, pAvg)
                } else {
                    drawVert(mainTxt, xV - 6f, yCenterV, pDiam)
                }
            }
            if (isExternal) {
                drawDiamWithAvg(txtD3, info.rootDim.avg, xD3, (yRoundRoot + yAxisBot) * 0.5f + 6f)
            }
            drawDiamWithAvg(txtD1, info.minorDim.avg, xD1, (yFlatRoot + yAxisBot) * 0.5f + 6f)
            drawDiamWithAvg(txtD2, info.pitchDim.avg, xD2, (yPitch + yAxisBot) * 0.5f + 6f)
            drawDiamWithAvg(txtD, info.majorDim.avg, xD, (yCrest + yAxisBot) * 0.5f + 6f)
        }
    }
}

/**
 * Draws a crisp CAD dimension line with sharp filled triangular arrowheads (matching 15463.jpg).
 */
private fun DrawScope.drawCadArrowLine(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float,
    headLen: Float,
    arrowStart: Boolean = true,
    arrowEnd: Boolean = true
) {
    drawLine(color, start, end, strokeWidth)
    val dx = end.x - start.x
    val dy = end.y - start.y
    val angle = atan2(dy, dx)
    val spread = 0.27f

    if (arrowStart) {
        val p1 = Offset(start.x + headLen * cos(angle + spread), start.y + headLen * sin(angle + spread))
        val p2 = Offset(start.x + headLen * cos(angle - spread), start.y + headLen * sin(angle - spread))
        val tri = Path().apply { moveTo(start.x, start.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); close() }
        drawPath(tri, color)
    }
    if (arrowEnd) {
        val back = angle + PI.toFloat()
        val p1 = Offset(end.x + headLen * cos(back + spread), end.y + headLen * sin(back + spread))
        val p2 = Offset(end.x + headLen * cos(back - spread), end.y + headLen * sin(back - spread))
        val tri = Path().apply { moveTo(end.x, end.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); close() }
        drawPath(tri, color)
    }
}

@Composable
private fun CompassDraftIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.10f
        drawCircle(color, w * 0.12f, Offset(w * 0.50f, h * 0.22f), style = Stroke(sw))
        drawLine(color, Offset(w * 0.45f, h * 0.32f), Offset(w * 0.22f, h * 0.86f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.55f, h * 0.32f), Offset(w * 0.78f, h * 0.86f), sw, StrokeCap.Round)
        drawArc(
            color = color,
            startAngle = 25f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(w * 0.20f, h * 0.42f),
            size = Size(w * 0.60f, h * 0.30f),
            style = Stroke(sw * 0.85f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun FullscreenCornerIcon(expanded: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = size.minDimension * 0.11f
        val d = w * 0.26f
        val p = w * 0.14f
        if (!expanded) {
            drawLine(color, Offset(p, p + d), Offset(p, p), sw, StrokeCap.Round)
            drawLine(color, Offset(p, p), Offset(p + d, p), sw, StrokeCap.Round)
            drawLine(color, Offset(w - p - d, p), Offset(w - p, p), sw, StrokeCap.Round)
            drawLine(color, Offset(w - p, p), Offset(w - p, p + d), sw, StrokeCap.Round)
            drawLine(color, Offset(p, h - p - d), Offset(p, h - p), sw, StrokeCap.Round)
            drawLine(color, Offset(p, h - p), Offset(p + d, h - p), sw, StrokeCap.Round)
            drawLine(color, Offset(w - p - d, h - p), Offset(w - p, h - p), sw, StrokeCap.Round)
            drawLine(color, Offset(w - p, h - p), Offset(w - p, h - p - d), sw, StrokeCap.Round)
        } else {
            val m = w * 0.38f
            drawLine(color, Offset(p, m), Offset(m, m), sw, StrokeCap.Round)
            drawLine(color, Offset(m, p), Offset(m, m), sw, StrokeCap.Round)
            drawLine(color, Offset(w - p, m), Offset(w - m, m), sw, StrokeCap.Round)
            drawLine(color, Offset(w - m, p), Offset(w - m, m), sw, StrokeCap.Round)
            drawLine(color, Offset(p, h - m), Offset(m, h - m), sw, StrokeCap.Round)
            drawLine(color, Offset(m, h - p), Offset(m, h - m), sw, StrokeCap.Round)
            drawLine(color, Offset(w - p, h - m), Offset(w - m, h - m), sw, StrokeCap.Round)
            drawLine(color, Offset(w - m, h - p), Offset(w - m, h - m), sw, StrokeCap.Round)
        }
    }
}

@Composable
private fun LayersToggleIcon(showingValues: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = size.minDimension * 0.095f
        val top = Path().apply {
            moveTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.36f)
            lineTo(w * 0.50f, h * 0.56f)
            lineTo(w * 0.16f, h * 0.36f)
            close()
        }
        drawPath(top, color)
        val bot = Path().apply {
            moveTo(w * 0.16f, h * 0.56f)
            lineTo(w * 0.50f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.56f)
        }
        drawPath(bot, color, style = Stroke(sw, cap = StrokeCap.Round))
        if (!showingValues) {
            drawLine(color, Offset(w * 0.14f, h * 0.14f), Offset(w * 0.86f, h * 0.86f), sw * 1.1f, StrokeCap.Round)
        }
    }
}

private fun fmtDevDot(v: Double): String {
    if (abs(v) < 1e-6) return "0"
    val sign = if (v > 0.0) "+" else "-"
    return sign + formatThreadDot(abs(v), 3)
}
