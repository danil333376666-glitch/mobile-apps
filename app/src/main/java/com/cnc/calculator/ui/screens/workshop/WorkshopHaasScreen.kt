package com.cnc.calculator.ui.screens.workshop

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cnc.calculator.R
import com.cnc.calculator.data.HaasAlarmCategory
import com.cnc.calculator.data.HaasAlarmEntry
import com.cnc.calculator.data.HaasCodeEntry
import com.cnc.calculator.data.HaasDatabase
import com.cnc.calculator.data.HaasDiagramRef
import com.cnc.calculator.data.HaasExampleProgram
import com.cnc.calculator.ui.components.BackChevronIcon
import com.cnc.calculator.ui.components.LocalClipboardPopupController
import com.cnc.calculator.ui.theme.AccentRed
import com.cnc.calculator.ui.theme.AppThemeState

private enum class HaasSection(val title: String, @DrawableRes val imageRes: Int) {
    G_CODES("G-коды", R.drawable.haas_tile_gcodes),
    M_CODES("M-коды", R.drawable.haas_tile_mcodes),
    ALARMS("Ошибки (Alarm)", R.drawable.haas_tile_alarms)
}

private enum class HaasGFilter(val title: String) {
    ALL("Все"),
    MOTION("Движение"),
    CYCLES("Циклы G70–G95"),
    DRILLING("Сверление / Метчик"),
    SETUP("Координаты / Режимы"),
    WITH_DIAGRAMS("С чертежами")
}

private fun matchesGFilter(entry: HaasCodeEntry, filter: HaasGFilter): Boolean = when (filter) {
    HaasGFilter.ALL -> true
    HaasGFilter.MOTION -> entry.code.startsWith("G00") || entry.code.startsWith("G01") ||
        entry.code.startsWith("G02") || entry.code.startsWith("G32") || entry.code.startsWith("G40")
    HaasGFilter.CYCLES -> entry.code.startsWith("G7") || entry.code.startsWith("G90") ||
        entry.code.startsWith("G92") || entry.code.startsWith("G94")
    HaasGFilter.DRILLING -> entry.code.startsWith("G8") || entry.code.startsWith("G95") ||
        entry.code.startsWith("G241")
    HaasGFilter.SETUP -> entry.code.startsWith("G04") || entry.code.startsWith("G09") ||
        entry.code.startsWith("G10") || entry.code.startsWith("G14") || entry.code.startsWith("G17") ||
        entry.code.startsWith("G20") || entry.code.startsWith("G28") || entry.code.startsWith("G31") ||
        entry.code.startsWith("G5") || entry.code.startsWith("G6") || entry.code.startsWith("G93") ||
        entry.code.startsWith("G96") || entry.code.startsWith("G98") || entry.code.startsWith("G10") ||
        entry.code.startsWith("G11") || entry.code.startsWith("G18") || entry.code.startsWith("G19") ||
        entry.code.startsWith("G200") || entry.code.startsWith("G211")
    HaasGFilter.WITH_DIAGRAMS -> entry.diagrams.isNotEmpty()
}

@Composable
fun WorkshopHaasScreen(
    isDarkTheme: Boolean,
    onExitModule: () -> Unit = {}
) {
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDarkTheme, accentId) { workshopPalette(isDarkTheme) }
    val focusManager = LocalFocusManager.current
    val view = LocalView.current

    var activeSection by rememberSaveable { mutableStateOf<HaasSection?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var gFilter by rememberSaveable { mutableStateOf(HaasGFilter.ALL) }
    var alarmCategory by rememberSaveable { mutableStateOf(HaasAlarmCategory.ALL) }
    var expandedCodeKey by remember { mutableStateOf<String?>(null) }
    var expandedAlarmNo by remember { mutableStateOf<Int?>(null) }
    var zoomDiagram by remember { mutableStateOf<HaasDiagramRef?>(null) }

    BackHandler(enabled = activeSection != null) {
        activeSection = null
        searchQuery = ""
        expandedCodeKey = null
        expandedAlarmNo = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        // Unified Single Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.card)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (activeSection != null) {
                            activeSection = null
                            searchQuery = ""
                        } else {
                            onExitModule()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                BackChevronIcon(color = palette.textPrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = activeSection?.let { "Haas ST-10 • ${it.title}" } ?: "Haas ST-10",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = palette.border)

        AnimatedContent(
            targetState = activeSection,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
            label = "haas_section_switch"
        ) { section ->
            if (section == null) {
                // Clean Photo Tiles Hub (ZERO bottom explanation captions!)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HaasHubPhotoTile(
                            title = HaasSection.G_CODES.title,
                            imageRes = HaasSection.G_CODES.imageRes,
                            isDarkTheme = isDarkTheme,
                            onClick = {
                                if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                activeSection = HaasSection.G_CODES
                            },
                            modifier = Modifier.weight(1f)
                        )
                        HaasHubPhotoTile(
                            title = HaasSection.M_CODES.title,
                            imageRes = HaasSection.M_CODES.imageRes,
                            isDarkTheme = isDarkTheme,
                            onClick = {
                                if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                activeSection = HaasSection.M_CODES
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HaasHubPhotoTile(
                            title = HaasSection.ALARMS.title,
                            imageRes = HaasSection.ALARMS.imageRes,
                            isDarkTheme = isDarkTheme,
                            onClick = {
                                if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                activeSection = HaasSection.ALARMS
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Instant Search Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(palette.card)
                            .border(1.dp, palette.border, RoundedCornerShape(13.dp))
                            .padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.5.sp),
                            cursorBrush = SolidColor(palette.accent),
                            modifier = Modifier.weight(1f).clearFocusOnKeyboardDismiss(),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = when (section) {
                                            HaasSection.G_CODES -> "Поиск G-кода (G71, G76, резьба, фаска...)"
                                            HaasSection.M_CODES -> "Поиск M-кода (M08, M19, SSV, подпрограмма...)"
                                            HaasSection.ALARMS -> "Поиск ошибки (102, 118, 315, патрон...)"
                                        },
                                        color = palette.textMuted,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                inner()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            Text(
                                text = "✕",
                                fontSize = 15.sp,
                                color = palette.textSecondary,
                                modifier = Modifier.clip(CircleShape).clickable { searchQuery = "" }.padding(4.dp)
                            )
                        }
                    }

                    val q = searchQuery.trim().lowercase()

                    when (section) {
                        HaasSection.G_CODES -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HaasGFilter.entries.forEach { flt ->
                                    WsChip(flt.title, gFilter == flt, palette, { gFilter = flt })
                                }
                            }
                            Spacer(Modifier.height(6.dp))

                            val filtered = remember(q, gFilter) {
                                HaasDatabase.gCodes.filter { entry ->
                                    matchesGFilter(entry, gFilter) && (
                                        q.isEmpty() ||
                                            entry.code.lowercase().contains(q) ||
                                            entry.title.lowercase().contains(q) ||
                                            entry.description.lowercase().contains(q) ||
                                            entry.allExamples.any { it.title.lowercase().contains(q) || it.code.lowercase().contains(q) }
                                        )
                                }
                            }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filtered, key = { it.code }) { entry ->
                                    val isOpen = expandedCodeKey == entry.code
                                    HaasCodeCard(
                                        entry = entry,
                                        expanded = isOpen,
                                        palette = palette,
                                        accent = palette.accent,
                                        onToggle = { expandedCodeKey = if (isOpen) null else entry.code },
                                        onZoomDiagram = { zoomDiagram = it }
                                    )
                                }
                                if (filtered.isEmpty()) {
                                    item {
                                        WsCard(palette) {
                                            Text("По запросу «$searchQuery» G-коды не найдены.", fontSize = 14.sp, color = palette.textSecondary)
                                        }
                                    }
                                }
                                item { Spacer(Modifier.height(14.dp)) }
                            }
                        }

                        HaasSection.M_CODES -> {
                            val filtered = remember(q) {
                                if (q.isEmpty()) HaasDatabase.mCodes
                                else HaasDatabase.mCodes.filter {
                                    it.code.lowercase().contains(q) ||
                                        it.title.lowercase().contains(q) ||
                                        it.description.lowercase().contains(q) ||
                                        it.allExamples.any { ex -> ex.code.lowercase().contains(q) }
                                }
                            }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filtered, key = { it.code }) { entry ->
                                    val isOpen = expandedCodeKey == entry.code
                                    HaasCodeCard(
                                        entry = entry,
                                        expanded = isOpen,
                                        palette = palette,
                                        accent = palette.blue,
                                        onToggle = { expandedCodeKey = if (isOpen) null else entry.code },
                                        onZoomDiagram = { zoomDiagram = it }
                                    )
                                }
                                item { Spacer(Modifier.height(14.dp)) }
                            }
                        }

                        HaasSection.ALARMS -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HaasAlarmCategory.entries.forEach { cat ->
                                    WsChip(cat.title, alarmCategory == cat, palette, { alarmCategory = cat })
                                }
                            }
                            Spacer(Modifier.height(6.dp))

                            val filteredAlarms = remember(q, alarmCategory) {
                                HaasDatabase.alarms.filter { al ->
                                    val matchCat = alarmCategory == HaasAlarmCategory.ALL || al.category == alarmCategory
                                    val matchQ = q.isEmpty() ||
                                        al.number.toString().contains(q) ||
                                        al.title.lowercase().contains(q) ||
                                        al.cause.lowercase().contains(q) ||
                                        al.solution.lowercase().contains(q)
                                    matchCat && matchQ
                                }
                            }

                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredAlarms, key = { it.number }) { alarm ->
                                    val isOpen = expandedAlarmNo == alarm.number
                                    HaasAlarmCard(
                                        alarm = alarm,
                                        expanded = isOpen,
                                        palette = palette,
                                        onToggle = { expandedAlarmNo = if (isOpen) null else alarm.number }
                                    )
                                }
                                if (filteredAlarms.isEmpty()) {
                                    item {
                                        WsCard(palette) {
                                            Text("Ошибка «$searchQuery» не найдена.", fontSize = 14.sp, color = palette.textSecondary)
                                        }
                                    }
                                }
                                item { Spacer(Modifier.height(14.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }

    // Pinch-to-Zoom Lightbox for any tapped PDF diagram / part drawing!
    zoomDiagram?.let { diag ->
        HaasDiagramZoomDialog(
            diagram = diag,
            palette = palette,
            onDismiss = { zoomDiagram = null }
        )
    }
}

@Composable
fun HaasHubPhotoTile(
    title: String,
    @DrawableRes imageRes: Int,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 1.56f
) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .shadow(
                elevation = if (isDarkTheme) 6.dp else 5.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDarkTheme) 0.45f else 0.18f),
                spotColor = Color.Black.copy(alpha = if (isDarkTheme) 0.55f else 0.22f)
            )
            .clip(shape)
            .border(
                width = if (isDarkTheme) 1.dp else 0.5.dp,
                color = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.52f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = if (isDarkTheme) 0.84f else 0.74f))
                    )
                )
        )
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 11.dp, vertical = 9.dp)
        )
    }
}

fun highlightGCode(raw: String, darkTheme: Boolean = true): AnnotatedString = buildAnnotatedString {
    val gColor = if (darkTheme) Color(0xFF67E8A5) else Color(0xFF126644)
    val mColor = if (darkTheme) Color(0xFF79B8FF) else Color(0xFF154C90)
    val axisColor = if (darkTheme) Color(0xFFFFCA7A) else Color(0xFF865313)
    val commentColor = if (darkTheme) Color(0xFF8B98AB) else Color(0xFF596578)
    val baseColor = if (darkTheme) Color(0xFFEAF0F7) else Color(0xFF20252E)
    val progColor = if (darkTheme) Color(0xFFD2A8FF) else Color(0xFF624080)

    val lines = raw.lines()
    lines.forEachIndexed { li, line ->
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '(' -> {
                    val close = line.indexOf(')', i)
                    val end = if (close == -1) line.length else close + 1
                    withStyle(SpanStyle(color = commentColor)) { append(line.substring(i, end)) }
                    i = end
                }
                (ch == 'G' || ch == 'M' || ch == 'T' || ch == 'O' || ch == 'o') &&
                    i + 1 < line.length && line[i + 1].isDigit() -> {
                    var j = i + 1
                    while (j < line.length && (line[j].isDigit() || line[j] == '.')) j++
                    val col = when (ch) {
                        'G' -> gColor
                        'M' -> mColor
                        'T' -> axisColor
                        else -> progColor
                    }
                    withStyle(SpanStyle(color = col, fontWeight = FontWeight.Bold)) {
                        append(line.substring(i, j))
                    }
                    i = j
                }
                ch in setOf('X', 'Z', 'U', 'W', 'I', 'K', 'R', 'F', 'S', 'D', 'P', 'Q', 'A') &&
                    i + 1 < line.length && (line[i + 1].isDigit() || line[i + 1] == '-' || line[i + 1] == '.') -> {
                    var j = i + 1
                    while (j < line.length && (line[j].isDigit() || line[j] == '-' || line[j] == '.')) j++
                    withStyle(SpanStyle(color = axisColor)) { append(line[i]) }
                    withStyle(SpanStyle(color = baseColor)) { append(line.substring(i + 1, j)) }
                    i = j
                }
                else -> {
                    withStyle(SpanStyle(color = baseColor)) { append(ch) }
                    i++
                }
            }
        }
        if (li < lines.lastIndex) append('\n')
    }
}

@Composable
private fun HaasCodeCard(
    entry: HaasCodeEntry,
    expanded: Boolean,
    palette: WorkshopPalette,
    accent: Color,
    onToggle: () -> Unit,
    onZoomDiagram: (HaasDiagramRef) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val toastController = LocalClipboardPopupController.current
    val examples = entry.allExamples

    WsCard(
        palette = palette,
        modifier = Modifier.clickable(onClick = onToggle),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp)
    ) {
        // Clean header row — ZERO bottom subtitle/explanation line!
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 66.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entry.code,
                    fontSize = 13.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Text(
                text = entry.title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = if (expanded) 4 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (expanded) "▴" else "▾",
                fontSize = 15.sp,
                color = palette.textSecondary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = palette.border)

                // Compact group + badges strip inside expanded view
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HaasMetaPill("Группа ${entry.group}", palette.cardAlt, palette.textSecondary)
                    if (entry.diagrams.isNotEmpty()) {
                        HaasMetaPill("Чертежи: ${entry.diagrams.size}", palette.accentSoft, palette.accent)
                    }
                    if (examples.isNotEmpty()) {
                        HaasMetaPill("Примеры: ${examples.size}", palette.blue.copy(alpha = 0.14f), palette.blue)
                    }
                }

                Text(
                    text = entry.description,
                    fontSize = 13.5.sp,
                    lineHeight = 19.5.sp,
                    color = palette.textPrimary
                )

                // Repaired Official PDF Diagrams & Example Part Drawings (tappable to pinch-zoom!)
                if (entry.diagrams.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        entry.diagrams.forEach { diag ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color.White)
                                    .border(1.dp, palette.border, RoundedCornerShape(13.dp))
                                    .clickable { onZoomDiagram(diag) }
                                    .padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = diag.imageRes),
                                    contentDescription = diag.caption,
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = diag.caption,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1F2630)
                                )
                                if (diag.legend.isNotEmpty()) {
                                    Text(
                                        text = diag.legend,
                                        fontSize = 11.2.sp,
                                        lineHeight = 15.5.sp,
                                        color = Color(0xFF4F5868)
                                    )
                                }
                                Text(
                                    text = "Нажмите на чертёж для увеличения",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF7B8596)
                                )
                            }
                        }
                    }
                }

                if (entry.parameters.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardAlt)
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Параметры / адреса:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                        entry.parameters.forEach { param ->
                            Text("• $param", fontSize = 12.5.sp, lineHeight = 17.5.sp, color = palette.textPrimary)
                        }
                    }
                }

                // All official examples with syntax highlighting & 1-tap Copy button!
                if (examples.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        examples.forEach { ex ->
                            HaasExampleCodeBox(
                                example = ex,
                                isDark = palette.isDark,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(ex.code))
                                    toastController?.showToast("Пример скопирован")
                                }
                            )
                        }
                    }
                }

                if (entry.note.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(palette.orange.copy(alpha = 0.13f))
                            .border(1.dp, palette.orange.copy(alpha = 0.30f), RoundedCornerShape(11.dp))
                            .padding(10.dp)
                    ) {
                        Text("Важно: ${entry.note}", fontSize = 12.2.sp, lineHeight = 17.5.sp, color = palette.orange, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun HaasMetaPill(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg)
    }
}

@Composable
private fun HaasExampleCodeBox(
    example: HaasExampleProgram,
    isDark: Boolean,
    onCopy: () -> Unit
) {
    val highlighted = remember(example.code) { highlightGCode(example.code) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isDark) Color(0xFF0E131B) else Color(0xFF19202B))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.05f))
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = example.title,
                fontSize = 11.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF9DF0B8),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onCopy)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text("Копировать", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 11.dp, vertical = 9.dp)
        ) {
            Text(
                text = highlighted,
                fontSize = 12.sp,
                lineHeight = 17.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun HaasAlarmCard(
    alarm: HaasAlarmEntry,
    expanded: Boolean,
    palette: WorkshopPalette,
    onToggle: () -> Unit
) {
    WsCard(
        palette = palette,
        modifier = Modifier.clickable(onClick = onToggle),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp)
    ) {
        // Clean header row — ZERO bottom subtitle line!
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AccentRed.copy(alpha = 0.14f))
                    .border(1.dp, AccentRed.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${alarm.number}",
                    fontSize = 14.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = AccentRed
                )
            }
            Text(
                text = alarm.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = if (expanded) 4 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(if (expanded) "▴" else "▾", fontSize = 15.sp, color = palette.textSecondary)
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = palette.border)
                Text("Причина:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentRed)
                Text(alarm.cause, fontSize = 13.sp, lineHeight = 19.sp, color = palette.textPrimary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.accentSoft)
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Как устранить:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                        Text(alarm.solution, fontSize = 13.sp, lineHeight = 19.sp, color = palette.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun HaasDiagramZoomDialog(
    diagram: HaasDiagramRef,
    palette: WorkshopPalette,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = diagram.caption,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (diagram.legend.isNotEmpty()) {
                        Text(
                            text = diagram.legend,
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", fontSize = 17.sp, color = Color.White)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            scale = 1f; offsetX = 0f; offsetY = 0f
                        })
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4.5f)
                            scale = nextScale
                            if (nextScale <= 1.02f) {
                                offsetX = 0f; offsetY = 0f
                            } else {
                                offsetX += pan.x
                                offsetY += pan.y
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = diagram.imageRes),
                    contentDescription = diagram.caption,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                )
            }
        }
    }
}
