package com.cnc.calculator

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cnc.calculator.model.CatalogTool
import com.cnc.calculator.model.ToolsCatalogRegistry
import com.cnc.calculator.model.WorkshopBottomTab
import com.cnc.calculator.ui.components.ClipboardPopupController
import com.cnc.calculator.ui.components.ClipboardPopupOverlay
import com.cnc.calculator.ui.components.LocalClipboardPopupController
import com.cnc.calculator.ui.components.LocalTooltipController
import com.cnc.calculator.ui.components.TooltipController
import com.cnc.calculator.ui.components.TooltipOverlay
import com.cnc.calculator.ui.components.incomingUnfoldBlurFraction
import com.cnc.calculator.ui.components.outgoingRecedeBlurFraction
import com.cnc.calculator.ui.components.rememberDuoBlurCache
import com.cnc.calculator.ui.screens.CalculatorScreen
import com.cnc.calculator.ui.screens.ToolDetailScreen
import com.cnc.calculator.ui.screens.ToolsCatalogScreen
import com.cnc.calculator.ui.screens.UnitConverterScreen
import com.cnc.calculator.ui.screens.WorkshopScreen
import com.cnc.calculator.ui.screens.isWorkshopHorizontalSwipe
import com.cnc.calculator.ui.screens.workshopSwipeSlop
import com.cnc.calculator.ui.theme.AppBackground
import com.cnc.calculator.ui.theme.CalculatorCNCTheme
import com.cnc.calculator.ui.theme.AppThemeState
import com.cnc.calculator.ui.theme.SurfaceWhite
import com.cnc.calculator.viewmodel.CalculatorViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

private enum class ActiveGestureMode {
    NONE,
    HISTORY_DRAG,
    SCIENTIFIC_DRAG,
    CONVERTER_DRAG,
    TOOLS_CATALOG_DRAG,
    WORKSHOP_DRAG
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val vm: CalculatorViewModel = viewModel()
            val uiState by vm.uiState.collectAsState()

            CalculatorCNCTheme(darkTheme = uiState.isDarkTheme) {
                val scope = rememberCoroutineScope()
                val view = LocalView.current
                val density = LocalDensity.current

                val tooltipController = remember(scope) { TooltipController(scope) }
                val clipboardController = remember(scope) { ClipboardPopupController(scope) }
                val catalogListState = rememberLazyListState()

                // Currently opened specialized tool inside the 2nd converter tab
                var activeTool by remember { mutableStateOf<CatalogTool?>(null) }
                val latestActiveTool by rememberUpdatedState(activeTool)
                var isWorkshopInnerOpen by remember { mutableStateOf(false) }
                val latestWsInnerOpen by rememberUpdatedState(isWorkshopInnerOpen)
                val workshopPagerState = rememberPagerState { WorkshopBottomTab.entries.size }

                // Staged progressive pre-warming so cold startup stays instant
                var isPanelsWarm by remember { mutableStateOf(false) }
                var isConverterWarm by remember { mutableStateOf(false) }
                var isToolsCatalogWarm by remember { mutableStateOf(false) }
                var isWorkshopWarm by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    delay(40L)
                    isPanelsWarm = true
                    delay(140L)
                    isConverterWarm = true
                    delay(160L)
                    isWorkshopWarm = true
                    delay(160L)
                    isToolsCatalogWarm = true
                }

                val blurCache = rememberDuoBlurCache(maxRadiusDp = 14f, steps = 24)

                val latestExprLen by rememberUpdatedState(uiState.expression.length)
                var transitionJob by remember { mutableStateOf<Job?>(null) }

                val historyProgress = remember { Animatable(0f) }
                val scientificProgress = remember { Animatable(0f) }
                val converterProgress = remember { Animatable(0f) }
                val toolsCatalogProgress = remember { Animatable(0f) }
                val workshopProgress = remember { Animatable(0f) }
                val workshopReady by remember { derivedStateOf { workshopProgress.value >= 0.99f } }


                LaunchedEffect(uiState.isDarkTheme) {
                    if (uiState.isDarkTheme) {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                        )
                    } else {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        )
                    }
                }
                LaunchedEffect(uiState.keepScreenOn) {
                    if (uiState.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
                LaunchedEffect(
                    uiState.accentColorId,
                    uiState.hapticsEnabled,
                    uiState.defaultPrecision,
                    uiState.charAnimationEnabled,
                    uiState.highlightOperatorsEnabled,
                    uiState.thousandsSeparatorEnabled,
                    uiState.tooltipsEnabled,
                    uiState.defaultCncBrandName,
                    uiState.defaultSpindleMaxRpm
                ) {
                    AppThemeState.accentColorId = uiState.accentColorId
                    AppThemeState.hapticsEnabled = uiState.hapticsEnabled
                    AppThemeState.defaultPrecision = uiState.defaultPrecision
                    AppThemeState.charAnimationEnabled = uiState.charAnimationEnabled
                    AppThemeState.highlightOperatorsEnabled = uiState.highlightOperatorsEnabled
                    AppThemeState.thousandsSeparatorEnabled = uiState.thousandsSeparatorEnabled
                    AppThemeState.tooltipsEnabled = uiState.tooltipsEnabled
                    AppThemeState.defaultCncBrandName = uiState.defaultCncBrandName
                    AppThemeState.defaultSpindleMaxRpm = uiState.defaultSpindleMaxRpm
                }

                val duoSpring = remember {
                    spring<Float>(
                        dampingRatio = 0.88f,
                        stiffness = 560f
                    )
                }

                fun animateHistoryTo(open: Boolean) {
                    if (open) isPanelsWarm = true
                    tooltipController.dismissImmediately()
                    clipboardController.dismiss()
                    vm.setHistoryVisible(open)
                    transitionJob?.cancel()
                    transitionJob = scope.launch {
                        if (open && scientificProgress.value > 0f) {
                            launch { scientificProgress.animateTo(0f, duoSpring) }
                        }
                        historyProgress.animateTo(if (open) 1f else 0f, duoSpring)
                    }
                }

                fun animateScientificTo(open: Boolean) {
                    if (open) isPanelsWarm = true
                    tooltipController.dismissImmediately()
                    clipboardController.dismiss()
                    vm.setScientificMode(open)
                    transitionJob?.cancel()
                    transitionJob = scope.launch {
                        if (open && historyProgress.value > 0f) {
                            launch { historyProgress.animateTo(0f, duoSpring) }
                        }
                        scientificProgress.animateTo(if (open) 1f else 0f, duoSpring)
                    }
                }

                fun animateConverterTo(open: Boolean) {
                    if (open) isConverterWarm = true
                    if (!open) activeTool = null
                    tooltipController.dismissImmediately()
                    clipboardController.dismiss()
                    vm.setConverterOpen(open)
                    transitionJob?.cancel()
                    transitionJob = scope.launch {
                        if (open && historyProgress.value > 0f) {
                            launch { historyProgress.animateTo(0f, duoSpring) }
                        }
                        if (open && workshopProgress.value > 0f) {
                            launch { workshopProgress.animateTo(0f, duoSpring) }
                        }
                        if (!open && toolsCatalogProgress.value > 0f) {
                            launch { toolsCatalogProgress.animateTo(0f, duoSpring) }
                        }
                        converterProgress.animateTo(if (open) 1f else 0f, duoSpring)
                    }
                }

                fun animateToolsCatalogTo(open: Boolean) {
                    if (open) {
                        isConverterWarm = true
                        isToolsCatalogWarm = true
                    } else {
                        activeTool = null
                    }
                    tooltipController.dismissImmediately()
                    clipboardController.dismiss()
                    transitionJob?.cancel()
                    transitionJob = scope.launch {
                        if (open && converterProgress.value < 1f) {
                            launch { converterProgress.animateTo(1f, duoSpring) }
                        }
                        toolsCatalogProgress.animateTo(if (open) 1f else 0f, duoSpring)
                    }
                }

                fun animateWorkshopTo(open: Boolean) {
                    if (open) isWorkshopWarm = true
                    tooltipController.dismissImmediately()
                    clipboardController.dismiss()
                    transitionJob?.cancel()
                    transitionJob = scope.launch {
                        if (open && historyProgress.value > 0f) {
                            launch { historyProgress.animateTo(0f, duoSpring) }
                        }
                        if (open && scientificProgress.value > 0f) {
                            launch { scientificProgress.animateTo(0f, duoSpring) }
                        }
                        if (open && toolsCatalogProgress.value > 0f) {
                            launch { toolsCatalogProgress.animateTo(0f, duoSpring) }
                        }
                        if (open && converterProgress.value > 0f) {
                            launch { converterProgress.animateTo(0f, duoSpring) }
                        }
                        workshopProgress.animateTo(if (open) 1f else 0f, duoSpring)
                    }
                }

                val hasOpenOverlay by remember {
                    derivedStateOf {
                        activeTool != null ||
                            workshopProgress.value > 0.5f ||
                            toolsCatalogProgress.value > 0.5f ||
                            converterProgress.value > 0.5f ||
                            historyProgress.value > 0.5f ||
                            scientificProgress.value > 0.5f ||
                            clipboardController.activeRequest != null ||
                            clipboardController.hasActiveSelection
                    }
                }

                BackHandler(enabled = hasOpenOverlay) {
                    when {
                        clipboardController.activeRequest != null || clipboardController.hasActiveSelection -> clipboardController.dismiss()
                        workshopProgress.value > 0.5f -> animateWorkshopTo(false)
                        activeTool != null -> activeTool = null
                        toolsCatalogProgress.value > 0.5f -> animateToolsCatalogTo(false)
                        converterProgress.value > 0.5f -> animateConverterTo(false)
                        historyProgress.value > 0.5f -> animateHistoryTo(false)
                        scientificProgress.value > 0.5f -> animateScientificTo(false)
                    }
                }

                val touchSlopPx = with(density) { 14.dp.toPx() }
                val topNotificationSafePx = with(density) { 52.dp.toPx() }
                val catalogHeaderSwipeZonePx = with(density) { 88.dp.toPx() }

                CompositionLocalProvider(
                    LocalTooltipController provides tooltipController,
                    LocalClipboardPopupController provides clipboardController
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AppBackground)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial
                                    )
                                    tooltipController.dismissIfReleased()
                                    val onSelectionHandle = clipboardController.isPointOnSelectionHandles(down.position)
                                    val onClipboardPopup = clipboardController.isPointInsidePopup(down.position)
                                    val onSelectionField = clipboardController.isPointInsideSelectionField(down.position)

                                    if (!onSelectionHandle && !onClipboardPopup) {
                                        if (onSelectionField) {
                                            clipboardController.dismissPopupOnly()
                                        } else {
                                            clipboardController.dismiss()
                                        }
                                    }

                                    // Don't hijack drag handles, clipboard menu, or inner specialized tool screens
                                    if (onSelectionHandle || onClipboardPopup || latestActiveTool != null) {
                                        return@awaitEachGesture
                                    }

                                    val workshopAtDown = workshopProgress.value
                                    val canCloseWorkshopFromHome = workshopAtDown >= 0.99f &&
                                        !latestWsInnerOpen &&
                                        workshopPagerState.settledPage == WorkshopBottomTab.HOME.ordinal &&
                                        !workshopPagerState.isScrollInProgress
                                    if (workshopAtDown > 0.05f && !canCloseWorkshopFromHome) {
                                        return@awaitEachGesture
                                    }

                                    val pointerId = down.id
                                    val startPos = down.position
                                    var lastPos = startPos
                                    var lastTime = down.uptimeMillis
                                    var velocityX = 0f
                                    var velocityY = 0f

                                    val screenW = size.width.toFloat().coerceAtLeast(1f)
                                    val screenH = size.height.toFloat().coerceAtLeast(1f)
                                    val dragDistX = screenW * 0.48f
                                    val dragDistY = screenH * 0.30f
                                    val gestureSlop = if (canCloseWorkshopFromHome) {
                                        maxOf(viewConfiguration.touchSlop, workshopSwipeSlop.toPx())
                                    } else touchSlopPx

                                    var mode = ActiveGestureMode.NONE
                                    var liveProgress = 0f
                                    var lastDetentEnd = -1

                                    while (true) {
                                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                                        if (!change.pressed) {
                                            if (mode != ActiveGestureMode.NONE) {
                                                change.consume()
                                                when (mode) {
                                                    ActiveGestureMode.HISTORY_DRAG -> {
                                                        val open = when {
                                                            velocityX > 420f -> true
                                                            velocityX < -420f -> false
                                                            else -> liveProgress >= 0.45f
                                                        }
                                                        animateHistoryTo(open)
                                                    }
                                                    ActiveGestureMode.SCIENTIFIC_DRAG -> {
                                                        val open = when {
                                                            velocityY < -420f -> true
                                                            velocityY > 420f -> false
                                                            else -> liveProgress >= 0.45f
                                                        }
                                                        animateScientificTo(open)
                                                    }
                                                    ActiveGestureMode.CONVERTER_DRAG -> {
                                                        val open = when {
                                                            velocityY > 420f -> true
                                                            velocityY < -420f -> false
                                                            else -> liveProgress >= 0.45f
                                                        }
                                                        animateConverterTo(open)
                                                    }
                                                    ActiveGestureMode.TOOLS_CATALOG_DRAG -> {
                                                        val open = when {
                                                            velocityY > 420f -> true
                                                            velocityY < -420f -> false
                                                            else -> liveProgress >= 0.45f
                                                        }
                                                        animateToolsCatalogTo(open)
                                                    }
                                                    ActiveGestureMode.WORKSHOP_DRAG -> {
                                                        val open = when {
                                                            velocityX < -420f -> true
                                                            velocityX > 420f -> false
                                                            else -> liveProgress >= 0.42f
                                                        }
                                                        animateWorkshopTo(open)
                                                    }
                                                    ActiveGestureMode.NONE -> Unit
                                                }
                                            }
                                            break
                                        }

                                        val pos = change.position
                                        val dx = pos.x - lastPos.x
                                        val dy = pos.y - lastPos.y
                                        val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1L)
                                        velocityX = dx * 1000f / dt
                                        velocityY = dy * 1000f / dt
                                        lastPos = pos
                                        lastTime = change.uptimeMillis

                                        val totalDx = pos.x - startPos.x
                                        val totalDy = pos.y - startPos.y

                                        if (mode == ActiveGestureMode.NONE) {
                                            val gestureDistance = if (canCloseWorkshopFromHome) {
                                                maxOf(abs(totalDx), abs(totalDy))
                                            } else hypot(totalDx, totalDy)
                                            if (gestureDistance > gestureSlop) {
                                                val isHorizontal = if (canCloseWorkshopFromHome) {
                                                    isWorkshopHorizontalSwipe(totalDx, totalDy)
                                                } else abs(totalDx) > abs(totalDy) * 1.15f
                                                val isVertical = abs(totalDy) > abs(totalDx) * 1.15f

                                                val curHist = historyProgress.value
                                                val curSci = scientificProgress.value
                                                val curConv = converterProgress.value
                                                val curCat = toolsCatalogProgress.value
                                                val curWs = workshopProgress.value

                                                val scrollingLongDisplay = latestExprLen > 16 &&
                                                    startPos.y > screenH * 0.10f &&
                                                    startPos.y < screenH * 0.42f

                                                if (canCloseWorkshopFromHome && (!isHorizontal || totalDx < 0f)) {
                                                    return@awaitEachGesture
                                                }

                                                if (isHorizontal && curConv < 0.05f && (canCloseWorkshopFromHome || !scrollingLongDisplay)) {
                                                    if (curWs > 0.05f) {
                                                        if (canCloseWorkshopFromHome && totalDx > 0f) {
                                                            transitionJob?.cancel()
                                                            tooltipController.dismissImmediately()
                                                            clipboardController.dismiss()
                                                            mode = ActiveGestureMode.WORKSHOP_DRAG
                                                            liveProgress = curWs
                                                            lastDetentEnd = if (curWs > 0.5f) 1 else 0
                                                        }
                                                    } else if (curHist <= 0.05f && totalDx < 0f) {
                                                        // Swipe left ANYWHERE on the calculator screen opens Workshop ("Мастерская")
                                                        transitionJob?.cancel()
                                                        isWorkshopWarm = true
                                                        tooltipController.dismissImmediately()
                                                        clipboardController.dismiss()
                                                        mode = ActiveGestureMode.WORKSHOP_DRAG
                                                        liveProgress = curWs
                                                        lastDetentEnd = 0
                                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                            if (scientificProgress.value > 0f) scientificProgress.snapTo(0f)
                                                        }
                                                    } else if ((totalDx > 0f && curHist < 0.99f) || (totalDx < 0f && curHist > 0.01f)) {
                                                        transitionJob?.cancel()
                                                        isPanelsWarm = true
                                                        tooltipController.dismissImmediately()
                                                        clipboardController.dismiss()
                                                        mode = ActiveGestureMode.HISTORY_DRAG
                                                        liveProgress = curHist
                                                        lastDetentEnd = if (curHist > 0.5f) 1 else 0
                                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                            if (scientificProgress.value > 0f) scientificProgress.snapTo(0f)
                                                        }
                                                    }
                                                } else if (isVertical && curWs < 0.05f) {
                                                    if (curCat > 0.5f) {
                                                        // 2nd tab (All Tools) is open: swipe UP from header or when list at bottom closes back to Converter
                                                        val canCloseCatalogBySwipe =
                                                            startPos.y <= catalogHeaderSwipeZonePx ||
                                                                !catalogListState.canScrollForward
                                                        if (totalDy < 0f && canCloseCatalogBySwipe) {
                                                            transitionJob?.cancel()
                                                            tooltipController.dismissImmediately()
                                                            clipboardController.dismiss()
                                                            mode = ActiveGestureMode.TOOLS_CATALOG_DRAG
                                                            liveProgress = curCat
                                                            lastDetentEnd = 1
                                                        }
                                                    } else if (curConv > 0.5f) {
                                                        // 1st tab (Unit Converter) is open:
                                                        // Repeated Swipe DOWN opens 2nd tab (Tools Catalog)!
                                                        // Swipe UP closes Converter back to Calculator!
                                                        if (totalDy > 0f && startPos.y > topNotificationSafePx) {
                                                            transitionJob?.cancel()
                                                            isToolsCatalogWarm = true
                                                            tooltipController.dismissImmediately()
                                                            clipboardController.dismiss()
                                                            mode = ActiveGestureMode.TOOLS_CATALOG_DRAG
                                                            liveProgress = curCat
                                                            lastDetentEnd = 0
                                                        } else if (totalDy < 0f) {
                                                            transitionJob?.cancel()
                                                            tooltipController.dismissImmediately()
                                                            clipboardController.dismiss()
                                                            mode = ActiveGestureMode.CONVERTER_DRAG
                                                            liveProgress = curConv
                                                            lastDetentEnd = 1
                                                        }
                                                    } else {
                                                        val insideHistoryList = curHist > 0.5f &&
                                                            startPos.y > screenH * 0.42f &&
                                                            startPos.x < screenW * 0.72f

                                                        if (!insideHistoryList) {
                                                            if ((totalDy < 0f && curSci < 0.99f) || (totalDy > 0f && curSci > 0.01f)) {
                                                                transitionJob?.cancel()
                                                                isPanelsWarm = true
                                                                tooltipController.dismissImmediately()
                                                                clipboardController.dismiss()
                                                                mode = ActiveGestureMode.SCIENTIFIC_DRAG
                                                                liveProgress = curSci
                                                                lastDetentEnd = if (curSci > 0.5f) 1 else 0
                                                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                                    if (historyProgress.value > 0f) historyProgress.snapTo(0f)
                                                                }
                                                            } else if (totalDy > 0f && curSci <= 0.05f && startPos.y > topNotificationSafePx) {
                                                                transitionJob?.cancel()
                                                                isConverterWarm = true
                                                                tooltipController.dismissImmediately()
                                                                clipboardController.dismiss()
                                                                mode = ActiveGestureMode.CONVERTER_DRAG
                                                                liveProgress = curConv
                                                                lastDetentEnd = 0
                                                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                                    if (historyProgress.value > 0f) historyProgress.snapTo(0f)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (mode != ActiveGestureMode.NONE) {
                                            change.consume()

                                            val deltaP = when (mode) {
                                                ActiveGestureMode.HISTORY_DRAG -> dx / dragDistX
                                                ActiveGestureMode.SCIENTIFIC_DRAG -> -dy / dragDistY
                                                ActiveGestureMode.CONVERTER_DRAG -> dy / dragDistY
                                                ActiveGestureMode.TOOLS_CATALOG_DRAG -> dy / dragDistY
                                                ActiveGestureMode.WORKSHOP_DRAG -> -dx / dragDistX
                                                ActiveGestureMode.NONE -> 0f
                                            }

                                            liveProgress = (liveProgress + deltaP).coerceIn(0f, 1f)

                                            if (liveProgress >= 0.99f && lastDetentEnd != 1) {
                                                lastDetentEnd = 1
                                                if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            } else if (liveProgress <= 0.01f && lastDetentEnd != 0) {
                                                lastDetentEnd = 0
                                                if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            }

                                            val targetSnap = liveProgress
                                            val activeMode = mode
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                when (activeMode) {
                                                    ActiveGestureMode.HISTORY_DRAG -> historyProgress.snapTo(targetSnap)
                                                    ActiveGestureMode.SCIENTIFIC_DRAG -> scientificProgress.snapTo(targetSnap)
                                                    ActiveGestureMode.CONVERTER_DRAG -> converterProgress.snapTo(targetSnap)
                                                    ActiveGestureMode.TOOLS_CATALOG_DRAG -> toolsCatalogProgress.snapTo(targetSnap)
                                                    ActiveGestureMode.WORKSHOP_DRAG -> workshopProgress.snapTo(targetSnap)
                                                    ActiveGestureMode.NONE -> Unit
                                                }
                                            }
                                        } else if (canCloseWorkshopFromHome) {
                                            val afterChildren = awaitPointerEvent(pass = PointerEventPass.Final)
                                            if (afterChildren.changes.any { it.id == pointerId && it.isConsumed }) {
                                                return@awaitEachGesture
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        // Base Layer: Main Calculator Screen
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val convP = converterProgress.value.coerceIn(0f, 1f)
                                    val wsP = workshopProgress.value.coerceIn(0f, 1f)
                                    val overlayP = maxOf(convP, wsP)
                                    // Background stays 100% locked in place (zero shift, zero scale!) and blurs smoothly
                                    translationX = 0f
                                    translationY = 0f
                                    scaleX = 1f
                                    scaleY = 1f
                                    clip = false
                                    if (overlayP >= 0.995f) {
                                        alpha = 0f
                                        renderEffect = null
                                    } else {
                                        alpha = (1f - overlayP * 1.15f).coerceIn(0f, 1f)
                                        renderEffect = if (overlayP > 0.005f) {
                                            blurCache.getForProgress(outgoingRecedeBlurFraction(overlayP))
                                        } else null
                                    }
                                }
                        ) {
                            CalculatorScreen(
                                uiState = uiState,
                                historyProgress = { historyProgress.value },
                                scientificProgress = { scientificProgress.value },
                                blurCache = blurCache,
                                isPanelsWarm = isPanelsWarm,
                                onToggleHistory = { animateHistoryTo(historyProgress.value < 0.5f) },
                                onOpenConverter = { animateConverterTo(true) },
                                onToggleScientific = { animateScientificTo(scientificProgress.value < 0.5f) },
                                onToggleSecond = vm::toggleSecondFunctions,
                                onToggleAngle = vm::toggleAngleUnit,
                                onClearLimitNotice = vm::clearLimitNotice,
                                onSetCursor = vm::setExpressionCursor,
                                onPasteExpression = vm::onPasteExpression,
                                onDigit = vm::onDigit,
                                onDecimalComma = vm::onDecimalComma,
                                onOperator = vm::onOperator,
                                onParentheses = vm::onParentheses,
                                onToggleSign = vm::onToggleSign,
                                onScientificFunction = vm::onScientificFunction,
                                onClear = vm::onClear,
                                onBackspace = vm::onBackspace,
                                onEquals = vm::onEquals,
                                onHistoryItemClick = vm::onHistoryItemClick,
                                onClearHistory = vm::clearHistory
                            )
                        }

                        // Layer 2: Primary Unit Converter (recedes & blurs cleanly when 2nd tab unfolds!)
                        if (isConverterWarm) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val convP = converterProgress.value.coerceIn(0f, 1f)
                                        val catP = toolsCatalogProgress.value.coerceIn(0f, 1f)
                                        clip = false
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationX = 0f
                                        if (convP <= 0.005f || catP >= 0.995f) {
                                            alpha = 0f
                                            translationY = if (convP <= 0.005f) -10000f else 0f
                                            renderEffect = null
                                        } else {
                                            translationY = 0f
                                            val inAlpha = ((convP - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                            val outAlpha = (1f - catP * 1.15f).coerceIn(0f, 1f)
                                            alpha = (inAlpha * outAlpha).coerceIn(0f, 1f)
                                            val blurFrac = maxOf(
                                                if (convP < 0.99f) incomingUnfoldBlurFraction(convP) else 0f,
                                                if (catP > 0.005f) outgoingRecedeBlurFraction(catP) else 0f
                                            )
                                            renderEffect = if (blurFrac > 0.01f) {
                                                blurCache.getForProgress(blurFrac)
                                            } else null
                                        }
                                    }
                            ) {
                                val favIdSet = remember(uiState.favoritePages) {
                                    uiState.favoritePages.flatten().toSet()
                                }
                                UnitConverterScreen(
                                    uiState = uiState,
                                    onBack = { animateConverterTo(false) },
                                    onOpenToolsCatalog = { animateToolsCatalogTo(true) },
                                    favoriteToolIds = favIdSet,
                                    onToggleCategoryFavorite = { cat ->
                                        val tool = ToolsCatalogRegistry.toolForPrimaryCategory(cat)
                                        if (tool != null) vm.toggleFavorite(tool.id) else false
                                    },
                                    onSelectCategory = vm::selectConverterCategory,
                                    onSelectTopUnit = vm::selectTopUnit,
                                    onSelectBottomUnit = vm::selectBottomUnit,
                                    onSetActiveField = vm::setConverterActiveField,
                                    onSetConverterFieldAndCursor = vm::setConverterFieldAndCursor,
                                    onPasteConverter = vm::onPasteConverter,
                                    onSelectTipField = vm::selectTipField,
                                    onSetTipFieldAndCursor = vm::setTipFieldAndCursor,
                                    onPasteTip = vm::onPasteTip,
                                    onSetTipPreset = vm::setTipPercentPreset,
                                    onKeyPress = vm::onConverterKey
                                )

                            }
                        }

                        // Layer 3: 2nd Converter Tab — Full Catalog of 48 Calculators & Converters (Duo Blur Unfold)
                        if (isToolsCatalogWarm) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val catP = toolsCatalogProgress.value.coerceIn(0f, 1f)
                                        clip = false
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationX = 0f
                                        if (catP <= 0.005f) {
                                            alpha = 0f
                                            translationY = -10000f
                                            renderEffect = null
                                        } else {
                                            translationY = 0f
                                            alpha = ((catP - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                            renderEffect = if (catP < 0.99f) {
                                                blurCache.getForProgress(incomingUnfoldBlurFraction(catP))
                                            } else null
                                        }
                                    }
                            ) {
                                ToolsCatalogScreen(
                                    listState = catalogListState,
                                    favoritePages = uiState.favoritePages,
                                    recentTools = uiState.recentTools,
                                    onBackToConverter = { animateToolsCatalogTo(false) },
                                    onSelectTool = { tool ->
                                        vm.recordRecentTool(tool.id)
                                        activeTool = tool
                                    },
                                    onAddFavorite = vm::addFavorite,
                                    onRemoveFavorite = vm::removeFavorite,
                                    onMoveFavorite = vm::moveFavoriteItem,
                                    onCompactFavoritePages = vm::compactFavoritePages
                                )

                            }
                        }

                        // Layer 4: Selected Tool Detail Screen (slides in smoothly over catalog)
                        AnimatedVisibility(
                            visible = activeTool != null,
                            enter = slideInHorizontally(tween(240)) { it / 2 } + fadeIn(tween(200)),
                            exit = slideOutHorizontally(tween(200)) { it / 2 } + fadeOut(tween(160))
                        ) {
                            activeTool?.let { tool ->
                                val isToolFav = remember(uiState.favoritePages, tool.id) {
                                    uiState.favoritePages.any { tool.id in it }
                                }
                                ToolDetailScreen(
                                    tool = tool,
                                    isFavorite = isToolFav,
                                    onToggleFavorite = {
                                        val added = vm.toggleFavorite(tool.id)
                                        clipboardController.showToast(
                                            if (added) "Добавлено в избранное" else "Убрано из избранного"
                                        )
                                    },
                                    onBack = { activeTool = null }
                                )
                            }
                        }


                        // Layer 5: "Мастерская" (Workshop) — Swipe from right edge to left with Duo Blur Unfold
                        if (isWorkshopWarm) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val wsP = workshopProgress.value.coerceIn(0f, 1f)
                                        clip = false
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationY = 0f
                                        if (wsP <= 0.005f) {
                                            alpha = 0f
                                            translationX = 10000f
                                            renderEffect = null
                                        } else {
                                            // Fullscreen seamless blur-focus cross-dissolve (ZERO moving side border, ZERO background shift!)
                                            translationX = 0f
                                            alpha = ((wsP - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                            renderEffect = if (wsP < 0.99f) {
                                                blurCache.getForProgress(incomingUnfoldBlurFraction(wsP))
                                            } else null
                                        }
                                    }
                            ) {
                                WorkshopScreen(
                                    pagerState = workshopPagerState,
                                    isOpen = workshopReady,
                                    blurCache = blurCache,
                                    isDarkTheme = uiState.isDarkTheme,
                                    accentColorId = uiState.accentColorId,
                                    soundEnabled = uiState.soundEnabled,
                                    soundVolumeLevel = uiState.soundVolumeLevel,
                                    hapticsEnabled = uiState.hapticsEnabled,
                                    keepScreenOn = uiState.keepScreenOn,
                                    liquidGlassEnabled = uiState.liquidGlassEnabled,
                                    isRadiansDefault = uiState.isRadians,
                                    charAnimationEnabled = uiState.charAnimationEnabled,
                                    highlightOperatorsEnabled = uiState.highlightOperatorsEnabled,
                                    thousandsSeparatorEnabled = uiState.thousandsSeparatorEnabled,
                                    tooltipsEnabled = uiState.tooltipsEnabled,
                                    defaultCncBrandName = uiState.defaultCncBrandName,
                                    workshopFavorites = uiState.workshopFavorites,
                                    favoriteThreads = uiState.favoriteThreads,
                                    onToggleDarkTheme = vm::setDarkTheme,
                                    onChangeAccentColor = vm::setAccentColorId,
                                    onToggleSound = vm::setSoundEnabled,
                                    onChangeSoundVolume = vm::setSoundVolumeLevel,
                                    onToggleHaptics = vm::setHapticsEnabled,
                                    onToggleKeepScreenOn = vm::setKeepScreenOn,
                                    onToggleLiquidGlass = vm::setLiquidGlassEnabled,
                                    onToggleRadiansDefault = vm::setDefaultRadians,
                                    onToggleCharAnimation = vm::setCharAnimationEnabled,
                                    onToggleHighlightOperators = vm::setHighlightOperatorsEnabled,
                                    onToggleThousandsSeparator = vm::setThousandsSeparatorEnabled,
                                    onToggleTooltips = vm::setTooltipsEnabled,
                                    onClearCalcHistory = vm::clearHistory,
                                    onResetSettings = vm::resetAllSettings,
                                    onToggleWorkshopFavorite = vm::toggleWorkshopFavorite,
                                    onToggleFavoriteThread = vm::toggleFavoriteThread,
                                    onInnerModuleOpenChange = { isWorkshopInnerOpen = it }
                                )

                            }
                        }

                        // Top-most Overlays: White Tooltips + Copy/Select All/Paste Bar & Toast
                        TooltipOverlay(controller = tooltipController)
                        ClipboardPopupOverlay(controller = clipboardController)
                    }
                }
            }
        }
    }
}
