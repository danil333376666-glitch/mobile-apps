package com.cnc.calculator.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cnc.calculator.R
import com.cnc.calculator.data.CncCodeItem
import com.cnc.calculator.data.CncControllerBrand
import com.cnc.calculator.data.CncControllersDatabase
import com.cnc.calculator.model.WorkshopBottomTab
import com.cnc.calculator.model.WorkshopModule
import com.cnc.calculator.model.WorkshopModuleId
import com.cnc.calculator.model.WorkshopRegistry
import com.cnc.calculator.ui.components.*
import com.cnc.calculator.ui.screens.workshop.*
import com.cnc.calculator.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val workshopPageAnimation = tween<Float>(durationMillis = 200)
private val workshopDockHeight = 68.dp
private val workshopDockPadding = 10.dp

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun WorkshopScreen(
    pagerState: PagerState,
    isOpen: Boolean,
    blurCache: DuoBlurCache,
    isDarkTheme: Boolean,
    accentColorId: Int,
    soundEnabled: Boolean,
    soundVolumeLevel: Int,
    hapticsEnabled: Boolean,
    keepScreenOn: Boolean,
    liquidGlassEnabled: Boolean,
    isRadiansDefault: Boolean,
    charAnimationEnabled: Boolean,
    highlightOperatorsEnabled: Boolean,
    thousandsSeparatorEnabled: Boolean,
    tooltipsEnabled: Boolean,
    defaultCncBrandName: String,
    workshopFavorites: Set<WorkshopModuleId>,
    favoriteThreads: List<String>,
    onToggleDarkTheme: (Boolean) -> Unit,
    onChangeAccentColor: (Int) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onChangeSoundVolume: (Int) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleLiquidGlass: (Boolean) -> Unit,
    onToggleRadiansDefault: (Boolean) -> Unit,
    onToggleCharAnimation: (Boolean) -> Unit,
    onToggleHighlightOperators: (Boolean) -> Unit,
    onToggleThousandsSeparator: (Boolean) -> Unit,
    onToggleTooltips: (Boolean) -> Unit,
    onClearCalcHistory: () -> Unit,
    onResetSettings: () -> Unit,
    onToggleWorkshopFavorite: (WorkshopModuleId) -> Boolean,
    onToggleFavoriteThread: (String) -> Boolean,
    onInnerModuleOpenChange: (Boolean) -> Unit = {}
) {
    val view = LocalView.current
    val toastController = LocalClipboardPopupController.current

    val scope = rememberCoroutineScope()
    val cncListState = rememberLazyListState()
    val tabs = WorkshopBottomTab.entries
    val selectedTab = tabs[pagerState.settledPage]
    val pagePosition = remember(pagerState) { { pagerState.currentPage + pagerState.currentPageOffsetFraction } }
    val pageDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val tabFling = PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = workshopPageAnimation)
    var pagerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var referenceTabStripCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val isInReferenceTabStrip: (Offset) -> Boolean = remember(pagerState) {
        { position ->
            val pager = pagerCoordinates
            val strip = referenceTabStripCoordinates
            pagerState.settledPage == WorkshopBottomTab.REFERENCE.ordinal &&
                pager?.isAttached == true && strip?.isAttached == true &&
                strip.boundsInRoot().contains(pager.localToRoot(position))
        }
    }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var activeModule by remember { mutableStateOf<WorkshopModule?>(null) }
    var activeCncTile by rememberSaveable { mutableStateOf<CncHubTile?>(null) }
    var pendingFavoriteThreadKey by remember { mutableStateOf<String?>(null) }
    val isCncInnerOpen = activeCncTile != null
    val hasDetail = activeModule != null || isCncInnerOpen || showSettingsDialog
    val canSwipeTabs = isOpen && !hasDetail
    val canOpenPageContent = isOpen && !pagerState.isScrollInProgress

    SideEffect {
        onInnerModuleOpenChange(hasDetail)
    }

    BackHandler(enabled = isOpen && (hasDetail || selectedTab != WorkshopBottomTab.HOME || pagerState.isScrollInProgress)) {
        when {
            showSettingsDialog -> showSettingsDialog = false
            activeModule != null -> {
                activeModule = null
                pendingFavoriteThreadKey = null
            }
            isCncInnerOpen -> activeCncTile = null
            else -> scope.launch { pagerState.animateScrollToPage(WorkshopBottomTab.HOME.ordinal, animationSpec = workshopPageAnimation) }
        }
    }

    val bgColor by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF0F1218) else Color(0xFFF6F7FA),
        animationSpec = tween(220),
        label = "ws_bg"
    )
    val surfaceColor by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF1A1F28) else Color(0xFFFFFFFF),
        animationSpec = tween(220),
        label = "ws_surface"
    )
    val primaryText by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFF3F6FA) else Color(0xFF1C1F24),
        animationSpec = tween(220),
        label = "ws_text_primary"
    )
    val secondaryText by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF9EA6B6) else Color(0xFF6B7280),
        animationSpec = tween(220),
        label = "ws_text_secondary"
    )
    val dividerColor by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF283040) else Color(0xFFE5E8EE),
        animationSpec = tween(220),
        label = "ws_divider"
    )

    fun handleTileLongPress(mod: WorkshopModule) {
        if (!canOpenPageContent) return
        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val added = onToggleWorkshopFavorite(mod.id)
        toastController?.showToast(
            if (added) "«${mod.title}» добавлено в Избранное" else "«${mod.title}» убрано из Избранного"
        )
    }

    val hideBottomDock = isCncInnerOpen && selectedTab == WorkshopBottomTab.CNC
    val safeInsets = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(safeInsets)
    ) {
        @Suppress("DEPRECATION")
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (hideBottomDock) 0.dp else workshopDockHeight + workshopDockPadding * 2)
                    .clipToBounds()
                    .onGloballyPositioned { pagerCoordinates = it }
                    .workshopTabSwipe(
                        enabled = canSwipeTabs,
                        pagerState = pagerState,
                        pageDirection = pageDirection,
                        flingBehavior = tabFling,
                        isInReferenceTabStrip = isInReferenceTabStrip,
                        scope = scope
                    ),
                userScrollEnabled = false
            ) { page ->
                val tab = tabs[page]
                Column(
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        val offset = pagePosition() - page
                        val distance = abs(offset).coerceIn(0f, 1f)
                        // The pager moves the layout; cancel that offset for the calculator's stationary blur transition.
                        translationX = offset * size.width * pageDirection
                        val outgoing = page == pagerState.settledPage
                        alpha = if (outgoing) (1f - distance * 1.10f).coerceAtLeast(0f)
                        else ((0.94f - distance) / 0.94f).coerceAtLeast(0f)
                        renderEffect = if (distance > 0.005f && alpha > 0.07f) {
                            val blur = if (outgoing) outgoingRecedeBlurFraction(distance)
                            else incomingUnfoldBlurFraction(1f - distance)
                            blurCache.getForProgress(blur)
                        } else null
                    }
                ) {
                    // Top Header (hidden cleanly when inside CNC G/M-codes full-screen list)
                    if (tab != WorkshopBottomTab.CNC || !isCncInnerOpen) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.title,
                                    fontSize = 26.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText
                                )
                                if (tab == WorkshopBottomTab.HOME) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Расчёты на каждый день",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = secondaryText
                                    )
                                }
                            }

                            if (tab == WorkshopBottomTab.HOME) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = canOpenPageContent) { showSettingsDialog = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    SettingsGearIcon(color = primaryText, modifier = Modifier.size(23.dp))
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (tab) {
                            WorkshopBottomTab.HOME -> {
                                WorkshopTilesGrid(
                                    modules = WorkshopRegistry.everydayModules,
                                    isDarkTheme = isDarkTheme,
                                    onModuleClick = {
                                        if (canOpenPageContent) {
                                            pendingFavoriteThreadKey = null
                                            activeModule = it
                                        }
                                    },
                                    onModuleLongClick = { handleTileLongPress(it) }
                                )
                            }
                            WorkshopBottomTab.REFERENCE -> {
                                WorkshopReferenceTab(
                                    isDarkTheme = isDarkTheme,
                                    modifier = Modifier,
                                    onTabStripPositioned = { referenceTabStripCoordinates = it }
                                )
                            }
                            WorkshopBottomTab.CNC -> {
                                WorkshopCncCodesTab(
                                    defaultBrandName = defaultCncBrandName,
                                    isDarkTheme = isDarkTheme,
                                    liquidGlassEnabled = liquidGlassEnabled,
                                    hapticsEnabled = hapticsEnabled,
                                    surfaceColor = surfaceColor,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    dividerColor = dividerColor,
                                    listState = cncListState,
                                    activeTile = activeCncTile,
                                    onActiveTileChange = { if (it == null || canOpenPageContent) activeCncTile = it },
                                    onModuleClick = {
                                        if (canOpenPageContent) {
                                            pendingFavoriteThreadKey = null
                                            activeModule = it
                                        }
                                    },
                                    onModuleLongClick = { handleTileLongPress(it) }
                                )
                            }
                            WorkshopBottomTab.FAVORITES -> {
                                val favModules = remember(workshopFavorites) {
                                    WorkshopRegistry.modules.filter { it.id in workshopFavorites }
                                }
                                val parsedFavThreads = remember(favoriteThreads) {
                                    favoriteThreads.mapNotNull { parseThreadFavoriteKey(it) }
                                }
                                if (favModules.isEmpty() && parsedFavThreads.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            StarOutlineIcon(color = secondaryText, modifier = Modifier.size(40.dp))
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text("В избранном пока пусто", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = primaryText)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Удерживайте карточку инструмента или резьбы, чтобы добавить её в избранное.",
                                                fontSize = 13.5.sp,
                                                color = secondaryText,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (favModules.isNotEmpty()) {
                                            Text("Сохранённые инструменты", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = secondaryText, modifier = Modifier.padding(horizontal = 4.dp))
                                            favModules.chunked(2).forEach { pair ->
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    pair.forEach { module ->
                                                        WorkshopPhotoTile(
                                                            module = module,
                                                            isDarkTheme = isDarkTheme,
                                                            onClick = {
                                                                if (canOpenPageContent) {
                                                                    pendingFavoriteThreadKey = null
                                                                    activeModule = module
                                                                }
                                                            },
                                                            onLongClick = { handleTileLongPress(module) },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                        if (parsedFavThreads.isNotEmpty()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text("Сохранённые резьбы (удерживайте, чтобы убрать)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = secondaryText, modifier = Modifier.padding(horizontal = 4.dp))
                                            parsedFavThreads.forEach { fav ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(surfaceColor)
                                                        .border(1.dp, dividerColor, RoundedCornerShape(14.dp))
                                                        .combinedClickable(
                                                            onClick = {
                                                                if (canOpenPageContent) {
                                                                    pendingFavoriteThreadKey = fav.key
                                                                    activeModule = WorkshopRegistry.modules.first { it.id == WorkshopModuleId.THREAD }
                                                                }
                                                            },
                                                            onLongClick = {
                                                                if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                                onToggleFavoriteThread(fav.key)
                                                                toastController?.showToast("Удалено из Избранного")
                                                            }
                                                        )
                                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(fav.displayLabel, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = primaryText)
                                                        Text("${fav.kind.title} • ${fav.standard.title}", fontSize = 12.sp, color = secondaryText)
                                                    }
                                                    Text("›", fontSize = 22.sp, color = secondaryText)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !hideBottomDock,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clipToBounds()
                .padding(workshopDockPadding)
        ) {
            LiquidGlassBottomBar(
                tabs = tabs,
                selectedTab = tabs[pagerState.currentPage],
                isDarkTheme = isDarkTheme,
                liquidGlassEnabled = liquidGlassEnabled,
                hapticsEnabled = hapticsEnabled,
                onSelectTab = { tab ->
                    if (isOpen && !hasDetail) scope.launch {
                        pagerState.animateScrollToPage(tab.ordinal, animationSpec = workshopPageAnimation)
                    }
                },
                title = { it.title },
                tabPosition = pagePosition
            ) { tab, tint, isSelected ->
                when (tab) {
                    WorkshopBottomTab.HOME -> HomePageIndicatorIcon(color = tint, modifier = Modifier.size(21.dp))
                    WorkshopBottomTab.REFERENCE -> BookReferenceIcon(color = tint, modifier = Modifier.size(21.dp))
                    WorkshopBottomTab.CNC -> CncMachineNavIcon(color = tint, modifier = Modifier.size(21.dp))
                    WorkshopBottomTab.FAVORITES -> {
                        if (isSelected) StarFilledIcon(color = tint, modifier = Modifier.size(21.dp))
                        else StarOutlineIcon(color = tint, modifier = Modifier.size(21.dp))
                    }
                }
            }
        }

        // Slide-over Module Detail Screen
        AnimatedVisibility(
            visible = activeModule != null,
            enter = slideInHorizontally(tween(240)) { it / 2 } + fadeIn(tween(180)),
            exit = slideOutHorizontally(tween(200)) { it / 2 } + fadeOut(tween(150))
        ) {
            activeModule?.let { mod ->
                WorkshopModuleDetailScreen(
                    module = mod,
                    isDarkTheme = isDarkTheme,
                    favoriteThreads = favoriteThreads,
                    initialFavoriteThreadKey = pendingFavoriteThreadKey,
                    onToggleFavoriteThread = onToggleFavoriteThread,
                    onBack = {
                        activeModule = null
                        pendingFavoriteThreadKey = null
                    }
                )
            }
        }

        // Expanded App Settings Dialog
        if (showSettingsDialog) {
            AppSettingsDialog(
                isDarkTheme = isDarkTheme,
                accentColorId = accentColorId,
                soundEnabled = soundEnabled,
                soundVolumeLevel = soundVolumeLevel,
                hapticsEnabled = hapticsEnabled,
                keepScreenOn = keepScreenOn,
                liquidGlassEnabled = liquidGlassEnabled,
                isRadiansDefault = isRadiansDefault,
                charAnimationEnabled = charAnimationEnabled,
                highlightOperatorsEnabled = highlightOperatorsEnabled,
                thousandsSeparatorEnabled = thousandsSeparatorEnabled,
                tooltipsEnabled = tooltipsEnabled,
                onToggleDarkTheme = onToggleDarkTheme,
                onChangeAccentColor = onChangeAccentColor,
                onToggleSound = onToggleSound,
                onChangeSoundVolume = onChangeSoundVolume,
                onToggleHaptics = onToggleHaptics,
                onToggleKeepScreenOn = onToggleKeepScreenOn,
                onToggleLiquidGlass = onToggleLiquidGlass,
                onToggleRadiansDefault = onToggleRadiansDefault,
                onToggleCharAnimation = onToggleCharAnimation,
                onToggleHighlightOperators = onToggleHighlightOperators,
                onToggleThousandsSeparator = onToggleThousandsSeparator,
                onToggleTooltips = onToggleTooltips,
                onClearCalcHistory = {
                    onClearCalcHistory()
                    toastController?.showToast("История калькулятора очищена")
                },
                onResetSettings = {
                    onResetSettings()
                    toastController?.showToast("Настройки сброшены по умолчанию")
                },
                onDismiss = { showSettingsDialog = false }
            )
        }
    }
}

@Composable
internal fun <T> LiquidGlassBottomBar(
    tabs: List<T>,
    selectedTab: T,
    isDarkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    hapticsEnabled: Boolean,
    onSelectTab: (T) -> Unit,
    title: (T) -> String,
    modifier: Modifier = Modifier,
    tabPosition: (() -> Float)? = null,
    icon: @Composable (T, Color, Boolean) -> Unit
) {
    val view = LocalView.current
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val dockShape = RoundedCornerShape(24.dp)

    val dockBgBrush = if (liquidGlassEnabled) {
        if (isDarkTheme) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF252C3A).copy(alpha = 0.86f),
                    Color(0xFF151922).copy(alpha = 0.92f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xFFFFFFFF).copy(alpha = 0.88f),
                    Color(0xFFF0F4FA).copy(alpha = 0.82f)
                )
            )
        }
    } else {
        val flat = if (isDarkTheme) Color(0xFF1A1F28) else Color(0xFFFFFFFF)
        Brush.verticalGradient(listOf(flat, flat))
    }

    val dockBorderBrush = if (isDarkTheme) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.95f),
                Color(0xFFCBD5E4).copy(alpha = 0.65f)
            )
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(workshopDockHeight)
            .shadow(
                elevation = if (isDarkTheme) 16.dp else 14.dp,
                shape = dockShape,
                ambientColor = Color.Black.copy(alpha = if (isDarkTheme) 0.55f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (isDarkTheme) 0.65f else 0.22f)
            )
            .clip(dockShape)
            .background(dockBgBrush)
            .border(1.1.dp, dockBorderBrush, dockShape)
            .padding(4.dp)
    ) {
        val slotWidth = maxWidth / tabs.size
        val animatedIndex = if (tabPosition == null) {
            animateFloatAsState(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "liquid_glass_pill_x"
            )
        } else null
        val readPosition: () -> Float = tabPosition ?: { animatedIndex?.value ?: selectedIndex.toFloat() }

        val pillShape = RoundedCornerShape(19.dp)
        val accentNow = AccentGreen
        val pillFillBrush = if (liquidGlassEnabled) {
            if (isDarkTheme) {
                Brush.verticalGradient(
                    listOf(
                        accentNow.copy(alpha = 0.26f),
                        accentNow.copy(alpha = 0.12f),
                        accentNow.copy(alpha = 0.20f)
                    )
                )
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.96f),
                        accentNow.copy(alpha = 0.14f),
                        accentNow.copy(alpha = 0.20f)
                    )
                )
            }
        } else {
            val c = if (isDarkTheme) accentNow.copy(alpha = 0.22f) else accentNow.copy(alpha = 0.14f)
            Brush.verticalGradient(listOf(c, c))
        }

        val pillRimBrush = Brush.verticalGradient(
            listOf(
                accentNow.copy(alpha = if (isDarkTheme) 0.78f else 0.62f),
                accentNow.copy(alpha = if (isDarkTheme) 0.25f else 0.18f),
                accentNow.copy(alpha = if (isDarkTheme) 0.65f else 0.52f)
            )
        )

        // Sliding Liquid Glass Active Pill
        Box(
            modifier = Modifier
                .offset {
                    val index = readPosition().coerceIn(0f, tabs.lastIndex.toFloat())
                    IntOffset((slotWidth.toPx() * index).roundToInt(), 0)
                }
                .width(slotWidth)
                .fillMaxHeight()
                .clip(pillShape)
                .background(pillFillBrush)
                .border(1.2.dp, pillRimBrush, pillShape)
        ) {
            if (liquidGlassEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.74f)
                        .height(2.dp)
                        .align(Alignment.TopCenter)
                        .padding(top = 1.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (isDarkTheme) 0.45f else 0.85f))
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxSize().selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = tab == selectedTab
                val interaction = remember { MutableInteractionSource() }
                val inactiveTint = if (isDarkTheme) Color(0xFFD3DAE6) else Color(0xFF4F5868)

                val pressScale = if (tabPosition == null) {
                    val isPressed by interaction.collectIsPressedAsState()
                    animateFloatAsState(
                        targetValue = when {
                            isPressed -> 0.88f
                            isSelected -> 1.03f
                            else -> 1f
                        },
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                        label = "tab_scale_$tab"
                    ).value
                } else 1f
                val tint = if (tabPosition != null) {
                    val emphasis = (1f - abs(tabPosition() - index)).coerceIn(0f, 1f)
                    lerp(inactiveTint, accentNow, emphasis)
                } else {
                    animateColorAsState(
                        targetValue = if (isSelected) accentNow else inactiveTint,
                        animationSpec = tween(180),
                        label = "tab_tint_$tab"
                    ).value
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(pillShape)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            interactionSource = interaction,
                            indication = null,
                            onClick = {
                                if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelectTab(tab)
                            }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    icon(tab, tint, isSelected)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = title(tab),
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AppSettingsDialog(
    isDarkTheme: Boolean,
    accentColorId: Int,
    soundEnabled: Boolean,
    soundVolumeLevel: Int,
    hapticsEnabled: Boolean,
    keepScreenOn: Boolean,
    liquidGlassEnabled: Boolean,
    isRadiansDefault: Boolean,
    charAnimationEnabled: Boolean,
    highlightOperatorsEnabled: Boolean,
    thousandsSeparatorEnabled: Boolean,
    tooltipsEnabled: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onChangeAccentColor: (Int) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onChangeSoundVolume: (Int) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleLiquidGlass: (Boolean) -> Unit,
    onToggleRadiansDefault: (Boolean) -> Unit,
    onToggleCharAnimation: (Boolean) -> Unit,
    onToggleHighlightOperators: (Boolean) -> Unit,
    onToggleThousandsSeparator: (Boolean) -> Unit,
    onToggleTooltips: (Boolean) -> Unit,
    onClearCalcHistory: () -> Unit,
    onResetSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = remember(isDarkTheme, accentColorId) { workshopPalette(isDarkTheme) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.bg)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.card)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Настройки приложения", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(palette.cardAlt).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("✕", fontSize = 16.sp, color = palette.textSecondary) }
            }
            HorizontalDivider(color = palette.border)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Section 1: Appearance & Accent Theme
                WsCard(palette) {
                    Text("Оформление и цвета", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                    Spacer(Modifier.height(6.dp))
                    SettingsToggleRow(
                        title = "Тёмная тема",
                        subtitle = "Включает тёмную тему для калькулятора, конвертера и всей Мастерской",
                        checked = isDarkTheme,
                        palette = palette,
                        onCheckedChange = onToggleDarkTheme
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                    Spacer(Modifier.height(9.dp))
                    Text("Акцентный цвет интерфейса", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppAccentPresets.forEach { preset ->
                            val isSelected = preset.id == accentColorId
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) preset.main.copy(alpha = 0.14f) else palette.cardAlt)
                                    .border(
                                        width = if (isSelected) 1.6.dp else 1.dp,
                                        color = if (isSelected) preset.main else palette.border,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onChangeAccentColor(preset.id) }
                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(preset.main)
                                        .then(
                                            if (isSelected) Modifier.border(2.dp, Color.White, CircleShape)
                                            else Modifier
                                        )
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = preset.title,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) preset.main else palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Эффект Liquid Glass",
                        subtitle = "Полупрозрачная стеклянная нижняя панель с перетекающей капсулой",
                        checked = liquidGlassEnabled,
                        palette = palette,
                        onCheckedChange = onToggleLiquidGlass
                    )
                }

                // Section 2: Calculator Display & Behavior
                WsCard(palette) {
                    Text("Калькулятор и отображение", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.blue)
                    Spacer(Modifier.height(6.dp))
                    SettingsToggleRow(
                        title = "Анимация появления цифр",
                        subtitle = "Плавный пружинный вылет каждого введённого символа на дисплее",
                        checked = charAnimationEnabled,
                        palette = palette,
                        onCheckedChange = onToggleCharAnimation
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Подсветка знаков операций",
                        subtitle = "Выделяет +, −, ×, ÷, %, ^ акцентным цветом в длинных выражениях",
                        checked = highlightOperatorsEnabled,
                        palette = palette,
                        onCheckedChange = onToggleHighlightOperators
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Разделять тысячи пробелами",
                        subtitle = "Показывать «1 000 000» вместо слитного «1000000»",
                        checked = thousandsSeparatorEnabled,
                        palette = palette,
                        onCheckedChange = onToggleThousandsSeparator
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Подсказки при удержании клавиш",
                        subtitle = "Всплывающие пояснения при долгом нажатии на функции",
                        checked = tooltipsEnabled,
                        palette = palette,
                        onCheckedChange = onToggleTooltips
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                    Spacer(Modifier.height(8.dp))
                    Text("Единицы углов в калькуляторе", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WsChip("Градусы (DEG)", !isRadiansDefault, palette, { onToggleRadiansDefault(false) }, Modifier.weight(1f))
                        WsChip("Радианы (RAD)", isRadiansDefault, palette, { onToggleRadiansDefault(true) }, Modifier.weight(1f))
                    }
                }

                // Section 3: Shop Floor Sound, Haptics & Screen
                WsCard(palette) {
                    Text("Удобство работы у станка", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.orange)
                    Spacer(Modifier.height(6.dp))
                    SettingsToggleRow(
                        title = "Звук нажатия клавиш",
                        subtitle = "Фирменный мягкий клик клавиш калькулятора",
                        checked = soundEnabled,
                        palette = palette,
                        onCheckedChange = onToggleSound
                    )
                    if (soundEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0 to "Тихо", 1 to "Средне", 2 to "Громко").forEach { (lvl, label) ->
                                WsChip(label, soundVolumeLevel == lvl, palette, { onChangeSoundVolume(lvl) }, Modifier.weight(1f))
                            }
                        }
                    }
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Виброотклик (Haptics)",
                        subtitle = "Тактильная отдача при нажатиях и удержании",
                        checked = hapticsEnabled,
                        palette = palette,
                        onCheckedChange = onToggleHaptics
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Не выключать экран",
                        subtitle = "Экран остаётся активным, пока открыто приложение (удобно на наладке)",
                        checked = keepScreenOn,
                        palette = palette,
                        onCheckedChange = onToggleKeepScreenOn
                    )
                }

                // Section 4: Data & Reset
                WsCard(palette) {
                    Text("Данные и сброс", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardAlt)
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                .clickable(onClick = onClearCalcHistory)
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Очистить историю", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentRed.copy(alpha = 0.14f))
                                .border(1.dp, AccentRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onResetSettings)
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Сбросить всё", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentRed)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Калькулятор ЧПУ • v3.3.0 (Мастерская v24)",
                        fontSize = 12.sp,
                        color = palette.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            HorizontalDivider(color = palette.border)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.card)
                    .padding(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accent)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Готово", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: WorkshopPalette,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
            Text(subtitle, fontSize = 12.sp, lineHeight = 16.sp, color = palette.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = AccentGreen
            )
        )
    }
}

@Composable
private fun WorkshopTilesGrid(
    modules: List<WorkshopModule>,
    isDarkTheme: Boolean,
    onModuleClick: (WorkshopModule) -> Unit,
    onModuleLongClick: (WorkshopModule) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        workshopTileRows(modules, isDarkTheme, onModuleClick, onModuleLongClick)
    }
}

private fun LazyListScope.workshopTileRows(
    modules: List<WorkshopModule>,
    isDarkTheme: Boolean,
    onModuleClick: (WorkshopModule) -> Unit,
    onModuleLongClick: (WorkshopModule) -> Unit
) {
    items(modules.chunked(2), key = { it.first().id.name }) { pair ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { module ->
                WorkshopPhotoTile(
                    module = module,
                    isDarkTheme = isDarkTheme,
                    onClick = { onModuleClick(module) },
                    onLongClick = { onModuleLongClick(module) },
                    modifier = Modifier.weight(1f),
                    aspectRatio = if (pair.size == 1) 3.05f else 1.56f
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkshopPhotoTile(
    module: WorkshopModule,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 1.56f
) {
    val view = LocalView.current
    val shape = RoundedCornerShape(15.dp)

    val darkPhotoFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.92f, 0f, 0f, 0f, -6f,
                    0f, 0.92f, 0f, 0f, -6f,
                    0f, 0f, 0.94f, 0f, -4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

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
            .then(
                if (isDarkTheme) Modifier.border(1.dp, Color.White.copy(alpha = 0.08f), shape)
                else Modifier.border(0.5.dp, Color.Black.copy(alpha = 0.06f), shape)
            )
            .combinedClickable(
                onClick = {
                    if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
                onLongClick = onLongClick
            )
    ) {
        Image(
            painter = painterResource(id = module.imageRes),
            contentDescription = module.title,
            contentScale = ContentScale.Crop,
            colorFilter = if (isDarkTheme) darkPhotoFilter else null,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.52f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = if (isDarkTheme) 0.82f else 0.72f))
                    )
                )
        )
        Text(
            text = module.title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

private enum class CncHubTile(val title: String) {
    G_CODES("G-коды"),
    M_CODES("M-коды"),
    PROGRAMS("Программы")
}

@Composable
private fun WorkshopCncCodesTab(
    defaultBrandName: String,
    isDarkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    hapticsEnabled: Boolean,
    surfaceColor: Color,
    primaryText: Color,
    secondaryText: Color,
    dividerColor: Color,
    listState: LazyListState,
    activeTile: CncHubTile?,
    onActiveTileChange: (CncHubTile?) -> Unit,
    onModuleClick: (WorkshopModule) -> Unit,
    onModuleLongClick: (WorkshopModule) -> Unit
) {
    val isDark = isDarkTheme
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDark, accentId) { workshopPalette(isDark) }
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    val toastController = LocalClipboardPopupController.current

    var brand by remember(defaultBrandName) {
        mutableStateOf(CncControllersDatabase.brandByNameOrDefault(defaultBrandName))
    }
    var query by remember { mutableStateOf("") }
    var expandedKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeTile) {
        if (activeTile == null) {
            query = ""
            expandedKey = null
        }
    }

    AnimatedContent(
        targetState = activeTile,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
        label = "cnc_tab_tile_switch"
    ) { tile ->
        if (tile == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item("codes") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HaasHubPhotoTile(
                            title = CncHubTile.G_CODES.title,
                            imageRes = R.drawable.cnc_tile_gcodes,
                            isDarkTheme = isDark,
                            onClick = {
                                if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onActiveTileChange(CncHubTile.G_CODES)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        HaasHubPhotoTile(
                            title = CncHubTile.M_CODES.title,
                            imageRes = R.drawable.cnc_tile_mcodes,
                            isDarkTheme = isDark,
                            onClick = {
                                if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onActiveTileChange(CncHubTile.M_CODES)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item("programs") {
                    HaasHubPhotoTile(
                        title = CncHubTile.PROGRAMS.title,
                        imageRes = R.drawable.cnc_tile_programs,
                        isDarkTheme = isDark,
                        onClick = {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onActiveTileChange(CncHubTile.PROGRAMS)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        aspectRatio = 2.15f
                    )
                }
                item("tools") {
                    Text(
                        "Расчёты и инструменты",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                    )
                }
                workshopTileRows(WorkshopRegistry.cncModules, isDark, onModuleClick, onModuleLongClick)
            }
        } else if (tile == CncHubTile.PROGRAMS) {
            MaterialTheme(
                colorScheme = MaterialTheme.colorScheme.copy(
                    secondaryContainer = palette.accentSoft,
                    onSecondaryContainer = palette.textPrimary,
                    surfaceContainerHigh = palette.card,
                    surfaceVariant = palette.cardAlt,
                    onSurfaceVariant = palette.textSecondary
                )
            ) {
                CncProgramLibraryScreen(
                    palette = palette,
                    liquidGlassEnabled = liquidGlassEnabled,
                    hapticsEnabled = hapticsEnabled,
                    onBack = { onActiveTileChange(null) }
                )
            }
        } else {
            val showMCodes = tile == CncHubTile.M_CODES
            val items: List<CncCodeItem> = remember(brand, showMCodes) {
                if (showMCodes) CncControllersDatabase.mCodesFor(brand)
                else CncControllersDatabase.gCodesFor(brand)
            }

            val q = query.trim().lowercase()
            val filtered = remember(items, q) {
                if (q.isEmpty()) items
                else items.filter {
                    it.code.lowercase().contains(q) ||
                        it.title.lowercase().contains(q) ||
                        it.description.lowercase().contains(q) ||
                        it.syntax.lowercase().contains(q)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Full-screen top bar inside G/M-codes (bottom dock is hidden!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(surfaceColor)
                            .border(1.dp, dividerColor, CircleShape)
                            .clickable {
                                onActiveTileChange(null)
                                query = ""
                                expandedKey = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        BackChevronIcon(color = primaryText, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${tile.title} • ${brand.title}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = brand.subtitle,
                            fontSize = 11.5.sp,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Scrollable Controller Selector: 8 CNC brands!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    CncControllerBrand.entries.forEach { b ->
                        WsChip(
                            text = b.title,
                            selected = brand == b,
                            palette = palette,
                            onClick = {
                                brand = b
                                expandedKey = null
                            }
                        )
                    }
                }

                // Instant Search Field
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(surfaceColor)
                        .border(1.dp, dividerColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = primaryText, fontSize = 14.sp),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.weight(1f).clearFocusOnKeyboardDismiss(),
                        decorationBox = { inner ->
                            if (query.isEmpty()) {
                                Text("Поиск (${brand.title})...", color = secondaryText.copy(alpha = 0.7f), fontSize = 13.5.sp)
                            }
                            inner()
                        }
                    )
                    if (query.isNotEmpty()) {
                        Text("✕", fontSize = 15.sp, color = secondaryText, modifier = Modifier.clip(CircleShape).clickable { query = "" }.padding(4.dp))
                    }
                }

                // Clean Code Cards (ZERO bottom subtitle lines, full-height bottom padding = 16.dp!)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filtered.forEach { item ->
                        val itemKey = "${brand.name}_${showMCodes}_${item.code}"
                        val isOpen = expandedKey == itemKey
                        val accentCol = if (showMCodes) AccentBlue else palette.accent

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(surfaceColor)
                                .border(1.dp, dividerColor, RoundedCornerShape(14.dp))
                                .clickable { expandedKey = if (isOpen) null else itemKey }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 76.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(accentCol.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = item.code,
                                        fontSize = 12.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = accentCol
                                    )
                                }
                                Text(
                                    text = item.title,
                                    fontSize = 13.8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText,
                                    maxLines = if (isOpen) 3 else 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(if (isOpen) "▴" else "▾", fontSize = 14.sp, color = secondaryText)
                            }

                            AnimatedVisibility(visible = isOpen) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    HorizontalDivider(color = dividerColor)
                                    Text(item.description, fontSize = 13.sp, lineHeight = 18.5.sp, color = primaryText)
                                    if (item.syntax.isNotEmpty()) {
                                        val highlighted = remember(item.syntax) { highlightGCode(item.syntax) }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isDark) Color(0xFF0E131B) else Color(0xFF19202B))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Пример (${brand.title}):", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF9DF0B8))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(Color.White.copy(alpha = 0.12f))
                                                        .clickable {
                                                            clipboard.setText(AnnotatedString(item.syntax))
                                                            toastController?.showToast("Код скопирован")
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text("Копировать", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                                }
                                            }
                                            Box(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                                Text(
                                                    text = highlighted,
                                                    fontSize = 12.sp,
                                                    lineHeight = 17.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        WsCard(palette) {
                            Text("По запросу «$query» для ${brand.title} ничего не найдено.", fontSize = 13.5.sp, color = secondaryText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkshopModuleDetailScreen(
    module: WorkshopModule,
    isDarkTheme: Boolean,
    favoriteThreads: List<String>,
    initialFavoriteThreadKey: String?,
    onToggleFavoriteThread: (String) -> Boolean,
    onBack: () -> Unit
) {
    val bgColor = if (isDarkTheme) Color(0xFF0F1218) else Color(0xFFF6F7FA)
    val primaryText = if (isDarkTheme) Color(0xFFF3F6FA) else Color(0xFF1C1F24)
    val dividerColor = if (isDarkTheme) Color(0xFF283040) else Color(0xFFE5E8EE)

    if (module.id == WorkshopModuleId.THREAD) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            WorkshopThreadScreen(
                isDarkTheme = isDarkTheme,
                favoriteThreads = favoriteThreads,
                initialFavoriteKey = initialFavoriteThreadKey,
                onToggleFavoriteThread = onToggleFavoriteThread,
                onExitModule = onBack
            )
        }
        return
    }

    if (module.id == WorkshopModuleId.TOLERANCES) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            WorkshopTolerancesScreen(
                isDarkTheme = isDarkTheme,
                onExitModule = onBack
            )
        }
        return
    }

    if (module.id == WorkshopModuleId.HAAS_ST10) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            WorkshopHaasScreen(
                isDarkTheme = isDarkTheme,
                onExitModule = onBack
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                BackChevronIcon(color = primaryText, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = module.title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = dividerColor, thickness = 1.dp)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (module.id) {
                WorkshopModuleId.RPM_G50 -> WorkshopG50Screen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.KNURLING -> WorkshopKnurlingScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.MASS -> WorkshopMassScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.TOLERANCES -> Unit
                WorkshopModuleId.MATERIALS -> WorkshopMaterialsScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.QUICK_CALC -> WorkshopQuickCalcScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.HAAS_ST10 -> Unit
                WorkshopModuleId.THREAD -> Unit
                WorkshopModuleId.BATCH_TIME -> WorkshopBatchTimeScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.BAR_CUT -> WorkshopBarCutScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.UNIT_PRICE -> WorkshopUnitPriceScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.RENOVATION -> WorkshopRenovationScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.DATES -> WorkshopDatesScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.TIMERS -> WorkshopTimersScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.TRIP_COST -> WorkshopTripCostScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.PHOTO_PRINT -> WorkshopPhotoPrintScreen(isDarkTheme = isDarkTheme)
                WorkshopModuleId.WORLD_TIME -> WorkshopWorldTimeScreen(isDarkTheme = isDarkTheme)
            }
        }
    }
}
