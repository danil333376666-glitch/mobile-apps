package com.cnc.calculator.ui.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick as semanticsClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.saveable.rememberSaveable
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.cnc.calculator.data.ToolsPrefsStorage
import com.cnc.calculator.model.CatalogTool
import com.cnc.calculator.model.ToolId
import com.cnc.calculator.model.ToolSection
import com.cnc.calculator.model.ToolsCatalogRegistry
import com.cnc.calculator.ui.components.*
import com.cnc.calculator.ui.screens.workshop.clearFocusOnKeyboardDismiss
import com.cnc.calculator.ui.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

private val CatalogBg: Color get() = AppBackground
private val CatalogCardBg: Color get() = OperatorButtonBg
private val StarGold = Color(0xFFF0B418)
private val IndicatorActive: Color get() = TextPrimary
private val IndicatorInactive: Color get() = TextMuted
private val DropSlotBg = Color(0x2220A859)
private val DropSlotBorder = Color(0x8820A859)

private enum class QuickCardMode(val title: String) {
    FAVORITES("Избранное"),
    RECENTS("Недавние")
}

@Composable
fun ToolsCatalogScreen(
    listState: LazyListState,
    favoritePages: List<List<ToolId>>,
    recentTools: List<ToolId>,
    onBackToConverter: () -> Unit,
    onSelectTool: (CatalogTool) -> Unit,
    onAddFavorite: (ToolId, Int) -> Int,
    onRemoveFavorite: (ToolId) -> Unit,
    onMoveFavorite: (ToolId, Int, Int, Boolean) -> Unit,
    onCompactFavoritePages: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val clipboardController = LocalClipboardPopupController.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    // Measured heights to align whole rows cleanly to the bottom of the screen (zero half-clipped row!)
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var searchItemHeightPx by remember { mutableIntStateOf(0) }
    var favoritesCardHeightPx by remember { mutableIntStateOf(0) }
    var firstHeaderHeightPx by remember { mutableIntStateOf(0) }
    var cardMode by rememberSaveable { mutableStateOf(QuickCardMode.FAVORITES) }
    var isEditingFavorites by remember { mutableStateOf(false) }
    var isDraggingFavorite by remember { mutableStateOf(false) }

    val toolMap = remember {
        ToolsCatalogRegistry.allTools.associateBy { it.id }
    }

    val allFavoriteSet = remember(favoritePages) {
        favoritePages.flatten().toSet()
    }

    // Build displayed pages for Favorites:
    // Whenever the last page is full (9 items), always keep one ready extra page so:
    // 1) Home + dot indicator appears right away, 2) users can swipe to page 2/3/etc. or drag items onto it!
    val displayedFavPages: List<List<CatalogTool>> = remember(favoritePages, isDraggingFavorite) {
        val base = favoritePages.map { ids -> ids.mapNotNull { toolMap[it] } }
        val nonEmptyBase = if (base.isEmpty()) listOf(emptyList<CatalogTool>()) else base
        val last = nonEmptyBase.last()
        if (last.size >= ToolsPrefsStorage.ITEMS_PER_PAGE || (isDraggingFavorite && last.size >= 2)) {
            nonEmptyBase + listOf(emptyList<CatalogTool>())
        } else {
            nonEmptyBase
        }
    }

    val displayedRecentPages: List<List<CatalogTool>> = remember(recentTools) {
        val list = recentTools.mapNotNull { toolMap[it] }
        if (list.isEmpty()) listOf(emptyList<CatalogTool>()) else list.chunked(ToolsPrefsStorage.ITEMS_PER_PAGE)
    }

    val activePages = if (cardMode == QuickCardMode.FAVORITES) displayedFavPages else displayedRecentPages
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { activePages.size.coerceAtLeast(1) }
    )

    // Keep pager page within bounds if pages shrink
    LaunchedEffect(activePages.size) {
        if (pagerState.currentPage >= activePages.size && activePages.isNotEmpty()) {
            pagerState.scrollToPage(activePages.lastIndex)
        }
    }

    val groupedTools = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            ToolsCatalogRegistry.allTools
        } else {
            ToolsCatalogRegistry.allTools.filter {
                it.title.lowercase().contains(q) || it.section.title.lowercase().contains(q)
            }
        }
        ToolSection.entries.mapNotNull { sec ->
            val itemsInSec = filtered.filter { it.section == sec }
            if (itemsInSec.isEmpty()) null else sec to itemsInSec
        }
    }

    fun handleAddFavorite(id: ToolId) {
        val targetPage = onAddFavorite(id, pagerState.currentPage)
        clipboardController?.showToast("Добавлено в избранное")
        if (cardMode == QuickCardMode.FAVORITES) {
            scope.launch {
                val safeTarget = targetPage.coerceIn(0, (activePages.size).coerceAtLeast(0))
                if (safeTarget != pagerState.currentPage && safeTarget < pagerState.pageCount) {
                    pagerState.animateScrollToPage(safeTarget)
                }
            }
        }
    }

    fun handleRemoveFavorite(id: ToolId) {
        onRemoveFavorite(id)
        clipboardController?.showToast("Убрано из избранного")
    }

    // Compute exact whole-row height & top breathing space so the last visible row sits
    // cleanly inside the screen and the next row starts strictly below the fold (zero cut-off text).
    val (adaptiveRowHeightDp, extraHeaderGapDp) = remember(
        viewportHeightPx,
        searchItemHeightPx,
        favoritesCardHeightPx,
        firstHeaderHeightPx,
        searchQuery,
        density
    ) {
        val defaultRow = 52.dp
        if (searchQuery.isNotBlank() ||
            viewportHeightPx <= 0 ||
            searchItemHeightPx <= 0 ||
            favoritesCardHeightPx <= 0 ||
            firstHeaderHeightPx <= 0
        ) {
            defaultRow to 0.dp
        } else {
            val topPadPx = with(density) { 4.dp.roundToPx() }
            val baseGapPx = with(density) { 6.dp.roundToPx() }
            val remPx = viewportHeightPx - topPadPx - searchItemHeightPx - baseGapPx - favoritesCardHeightPx - firstHeaderHeightPx
            val remDp = with(density) { remPx.toDp().value }
            val fontScale = density.fontScale.coerceIn(1f, 1.3f)
            val minRow = 50f * fontScale
            val maxRow = 57f * fontScale

            if (remDp < minRow) {
                defaultRow to 0.dp
            } else {
                val visibleCount = floor(remDp / minRow).toInt().coerceAtLeast(1)
                val idealRow = remDp / visibleCount
                if (idealRow <= maxRow) {
                    idealRow.dp to 2.dp
                } else {
                    val leftover = (remDp - visibleCount * maxRow).coerceAtLeast(0f)
                    maxRow.dp to (leftover + 2f).dp
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CatalogBg)
            .pointerInput(Unit) { /* Keep taps on this panel above the calculator. */ }
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        // Clean Top Header ("< Все инструменты")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 16.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Назад" }
                    .clickable(role = Role.Button, onClick = onBackToConverter),
                contentAlignment = Alignment.Center
            ) {
                BackChevronIcon(color = TextPrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Все инструменты",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        // Scrollable Body (scroll paused while dragging inside Favorites for effortless vertical/diagonal drag!)
        LazyColumn(
            state = listState,
            userScrollEnabled = !isDraggingFavorite,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { sz ->
                    if (sz.height > 0) viewportHeightPx = sz.height
                },
            contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
        ) {
            // 1) Rounded Search Bar
            item(key = "search_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { sz ->
                            if (sz.height > 0) searchItemHeightPx = sz.height
                        }
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(CatalogCardBg)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchLoupeIcon(
                        color = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Поиск",
                                fontSize = 16.sp,
                                color = TextSecondary
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 16.sp, color = TextPrimary),
                            cursorBrush = SolidColor(AccentGreen),
                            modifier = Modifier.fillMaxWidth().clearFocusOnKeyboardDismiss().semantics { contentDescription = "Поиск инструментов" }
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = "Очистить поиск" }
                                .clickable { searchQuery = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            ClearSmallIcon(color = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // 2) Paginated Multi-Window Favorites / Recents Card
            if (searchQuery.isBlank()) {
                item(key = "favorites_card") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { sz ->
                                if (sz.height > 0) favoritesCardHeightPx = sz.height
                            }
                    ) {
                        FavoritesQuickCard(
                        mode = cardMode,
                        pages = activePages,
                        pagerState = pagerState,
                        allFavoriteSet = allFavoriteSet,
                        isEditing = isEditingFavorites && cardMode == QuickCardMode.FAVORITES,
                        onDraggingChanged = { isDraggingFavorite = it },
                        onSelectMode = { nextMode ->
                            cardMode = nextMode
                            if (nextMode != QuickCardMode.FAVORITES) isEditingFavorites = false
                            scope.launch { pagerState.scrollToPage(0) }
                        },
                        onToggleEdit = {
                            if (cardMode == QuickCardMode.FAVORITES) {
                                isEditingFavorites = !isEditingFavorites
                            }
                        },
                        onToolClick = onSelectTool,
                        onAddFavorite = ::handleAddFavorite,
                        onRemoveFavorite = ::handleRemoveFavorite,
                        onMoveFavorite = onMoveFavorite,
                        onCompactPages = onCompactFavoritePages
                    )
                    }
                    if (extraHeaderGapDp > 0.dp) {
                        Spacer(modifier = Modifier.height(extraHeaderGapDp))
                    }
                }
            }

            // 3) Full Categorized List of All 48 Tools (Long-Press ANY row -> "Добавить в избранное"!)
            groupedTools.forEachIndexed { secIndex, (section, tools) ->
                item(key = "header_${section.name}") {
                    Text(
                        text = section.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (secIndex == 0 && searchQuery.isBlank()) {
                                    Modifier.onSizeChanged { sz ->
                                        if (sz.height > 0) firstHeaderHeightPx = sz.height
                                    }
                                } else Modifier
                            )
                            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp)
                    )
                }

                items(tools, key = { it.id.name }) { tool ->
                    val isFav = tool.id in allFavoriteSet
                    CatalogToolRow(
                        tool = tool,
                        rowHeight = adaptiveRowHeightDp,
                        showFavoriteToggle = isEditingFavorites && cardMode == QuickCardMode.FAVORITES,
                        isFavorite = isFav,
                        onAddFavorite = { handleAddFavorite(tool.id) },
                        onRemoveFavorite = { handleRemoveFavorite(tool.id) },
                        onClick = { onSelectTool(tool) }
                    )
                }
            }

            if (groupedTools.isEmpty()) {
                item(key = "empty_search") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Ничего не найдено",
                            fontSize = 15.sp,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritesQuickCard(
    mode: QuickCardMode,
    pages: List<List<CatalogTool>>,
    pagerState: PagerState,
    allFavoriteSet: Set<ToolId>,
    isEditing: Boolean,
    onDraggingChanged: (Boolean) -> Unit,
    onSelectMode: (QuickCardMode) -> Unit,
    onToggleEdit: () -> Unit,
    onToolClick: (CatalogTool) -> Unit,
    onAddFavorite: (ToolId) -> Unit,
    onRemoveFavorite: (ToolId) -> Unit,
    onMoveFavorite: (ToolId, Int, Int, Boolean) -> Unit,
    onCompactPages: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var dropdownExpanded by remember { mutableStateOf(false) }

    // Smooth launcher-grade drag state shared across pages
    var draggingTool by remember { mutableStateOf<CatalogTool?>(null) }
    var dragFingerPos by remember { mutableStateOf(Offset.Zero) }
    var dragGrabOffset by remember { mutableStateOf(Offset.Zero) }
    var hoveredSlot by remember { mutableIntStateOf(-1) }
    var gridSize by remember { mutableStateOf(IntSize.Zero) }
    var edgeFlipJob by remember { mutableStateOf<Job?>(null) }

    // Context menu when user long-presses a tile without dragging
    var contextMenuTool by remember { mutableStateOf<CatalogTool?>(null) }
    var contextMenuOffset by remember { mutableStateOf(DpOffset.Zero) }

    val latestPages by rememberUpdatedState(pages)
    val latestMode by rememberUpdatedState(mode)
    val latestIsEditing by rememberUpdatedState(isEditing)
    val latestOnToolClick by rememberUpdatedState(onToolClick)
    val latestOnMove by rememberUpdatedState(onMoveFavorite)
    val latestOnCompact by rememberUpdatedState(onCompactPages)

    val gridHeightDp = 282.dp
    val edgeFlipZonePx = with(density) { 30.dp.toPx() }

    LaunchedEffect(draggingTool) {
        onDraggingChanged(draggingTool != null)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CatalogCardBg)
            .padding(horizontal = 8.dp, vertical = 9.dp)
    ) {
        // Card Header: "☆  Избранное ▾" on left, Edit pencil on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { dropdownExpanded = true }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StarOutlineIcon(color = TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(9.dp))
                    Text(
                        text = mode.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    SmallDropdownTriangle(color = TextSecondary, sizeDp = 8.dp)
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    containerColor = SurfaceWhite
                ) {
                    QuickCardMode.entries.forEach { m ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = m.title,
                                    color = if (m == mode) AccentGreen else TextPrimary,
                                    fontWeight = if (m == mode) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                dropdownExpanded = false
                                onSelectMode(m)
                            }
                        )
                    }
                }
            }

            if (mode == QuickCardMode.FAVORITES) {
                if (isEditing) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(AccentGreenTint)
                            .clickable { onToggleEdit() }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Готово",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentGreenPressedText
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { onToggleEdit() },
                        contentAlignment = Alignment.Center
                    ) {
                        EditPencilIcon(color = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Paginated 3x3 Grid with Unified Smooth Drag-and-Drop Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeightDp)
                .onSizeChanged { gridSize = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        val pointerId = down.id
                        val downPos = down.position
                        val slopPx = 10.dp.toPx()

                        val gw = size.width.toFloat().coerceAtLeast(1f)
                        val gh = size.height.toFloat().coerceAtLeast(1f)
                        val cellW = gw / 3f
                        val cellH = gh / 3f

                        val pageIdx = pagerState.currentPage.coerceIn(0, latestPages.lastIndex)
                        val pageItems = latestPages.getOrElse(pageIdx) { emptyList() }
                        val hitCol = (downPos.x / cellW).toInt().coerceIn(0, 2)
                        val hitRow = (downPos.y / cellH).toInt().coerceIn(0, 2)
                        val hitSlot = hitRow * 3 + hitCol
                        val hitTool = pageItems.getOrNull(hitSlot) ?: return@awaitEachGesture

                        // Let edit-mode "-" remove badge handle its own clicks in top-right corner of cell
                        if (latestIsEditing) {
                            val localX = downPos.x - hitCol * cellW
                            val localY = downPos.y - hitRow * cellH
                            if (localX > cellW * 0.68f && localY < cellH * 0.38f) {
                                return@awaitEachGesture
                            }
                        }

                        var longPressTriggered = false
                        var movedDuringDrag = false
                        var movedBeforeLongPress = false

                        val lpJob = scope.launch {
                            delay(280L)
                            longPressTriggered = true
                            if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            if (latestMode == QuickCardMode.FAVORITES) {
                                draggingTool = hitTool
                                hoveredSlot = hitSlot
                                dragFingerPos = downPos
                                val tileTopLeft = Offset(hitCol * cellW, hitRow * cellH)
                                dragGrabOffset = downPos - tileTopLeft
                            } else {
                                // In Recents tab: long-press opens context menu immediately
                                contextMenuTool = hitTool
                                contextMenuOffset = with(density) {
                                    val maxMenuX = (gw.toDp() - 210.dp).coerceAtLeast(8.dp)
                                    DpOffset(downPos.x.toDp().coerceIn(8.dp, maxMenuX), (downPos.y - gh).toDp())
                                }
                            }
                        }

                        var activeEdgeDir = 0 // -1 left, 0 none, +1 right

                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == pointerId } ?: break

                            if (!ch.pressed) {
                                if (longPressTriggered) ch.consume()
                                break
                            }

                            val pos = ch.position
                            if (!longPressTriggered) {
                                if (ch.isConsumed || hypot(pos.x - downPos.x, pos.y - downPos.y) > slopPx) {
                                    movedBeforeLongPress = true
                                    lpJob.cancel()
                                    break
                                }
                            } else if (latestMode == QuickCardMode.FAVORITES && draggingTool != null) {
                                ch.consume()
                                dragFingerPos = pos
                                if (hypot(pos.x - downPos.x, pos.y - downPos.y) > slopPx) {
                                    movedDuringDrag = true
                                }

                                // Compute tile center for accurate, intuitive slot selection!
                                val tileCenterX = (pos.x - dragGrabOffset.x + cellW / 2f).coerceIn(0f, gw - 1f)
                                val tileCenterY = (pos.y - dragGrabOffset.y + cellH / 2f).coerceIn(0f, gh - 1f)
                                val targetCol = (tileCenterX / cellW).toInt().coerceIn(0, 2)
                                val targetRow = (tileCenterY / cellH).toInt().coerceIn(0, 2)
                                val curPage = pagerState.currentPage.coerceIn(0, latestPages.lastIndex)
                                val curPageItems = latestPages.getOrElse(curPage) { emptyList() }
                                val maxSlotOnPage = if (hitTool in curPageItems) {
                                    (curPageItems.size - 1).coerceAtLeast(0)
                                } else {
                                    curPageItems.size.coerceAtMost(8)
                                }
                                val desiredSlot = (targetRow * 3 + targetCol).coerceIn(0, maxSlotOnPage)

                                if (desiredSlot != hoveredSlot) {
                                    hoveredSlot = desiredSlot
                                    latestOnMove(hitTool.id, curPage, desiredSlot, false)
                                    if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }

                                // Edge-hold page flip (drag near left/right edge for 420ms -> flip page smoothly!)
                                val desiredEdgeDir = when {
                                    pos.x > gw - edgeFlipZonePx && curPage < latestPages.lastIndex -> 1
                                    pos.x < edgeFlipZonePx && curPage > 0 -> -1
                                    else -> 0
                                }
                                if (desiredEdgeDir != activeEdgeDir) {
                                    activeEdgeDir = desiredEdgeDir
                                    edgeFlipJob?.cancel()
                                    if (desiredEdgeDir != 0) {
                                        val dir = desiredEdgeDir
                                        edgeFlipJob = scope.launch {
                                            delay(420L)
                                            val fromP = pagerState.currentPage
                                            val toP = (fromP + dir).coerceIn(0, latestPages.lastIndex)
                                            if (toP != fromP && draggingTool != null) {
                                                val destItems = latestPages.getOrElse(toP) { emptyList() }
                                                val dropIdx = destItems.size.coerceAtMost(8)
                                                latestOnMove(hitTool.id, toP, dropIdx, false)
                                                hoveredSlot = dropIdx
                                                if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                pagerState.animateScrollToPage(toP)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        lpJob.cancel()
                        edgeFlipJob?.cancel()
                        edgeFlipJob = null

                        if (longPressTriggered && latestMode == QuickCardMode.FAVORITES) {
                            val wasTool = draggingTool
                            draggingTool = null
                            hoveredSlot = -1
                            latestOnCompact()

                            // If user held & released without dragging, show context menu ("Убрать из избранного")
                            if (!movedDuringDrag && wasTool != null) {
                                contextMenuTool = wasTool
                                contextMenuOffset = with(density) {
                                    val maxMenuX = (gw.toDp() - 210.dp).coerceAtLeast(8.dp)
                                    DpOffset(downPos.x.toDp().coerceIn(8.dp, maxMenuX), (downPos.y - gh).toDp())
                                }
                            }
                        } else if (!longPressTriggered && !movedBeforeLongPress && !latestIsEditing) {
                            latestOnToolClick(hitTool)
                        }
                    }
                }
        ) {
            val cellW = (gridSize.width / 3f).roundToInt().coerceAtLeast(1)
            val cellH = (gridSize.height / 3f).roundToInt().coerceAtLeast(1)
            val cellWDp = with(density) { cellW.toDp() }
            val cellHDp = with(density) { cellH.toDp() }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = draggingTool == null,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageTools = pages.getOrElse(pageIndex) { emptyList() }
                val isCurrentPage = pageIndex == pagerState.currentPage

                Box(modifier = Modifier.fillMaxSize()) {
                    if (pageTools.isEmpty() && draggingTool == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (mode == QuickCardMode.FAVORITES) {
                                    "Зажмите любой инструмент ниже,\nчтобы добавить на эту страницу"
                                } else {
                                    "Пока нет недавно открытых инструментов"
                                },
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        // Visual Drop Target Highlight Slot during drag (makes exact placement crystal clear!)
                        if (draggingTool != null && isCurrentPage && hoveredSlot in 0..8 && gridSize.width > 0) {
                            val slotCol = hoveredSlot % 3
                            val slotRow = hoveredSlot / 3
                            val targetOffset by animateIntOffsetAsState(
                                targetValue = IntOffset(slotCol * cellW, slotRow * cellH),
                                animationSpec = spring(
                                    dampingRatio = 0.80f,
                                    stiffness = 620f
                                ),
                                label = "drop_slot_offset"
                            )
                            Box(
                                modifier = Modifier
                                    .offset { targetOffset }
                                    .size(width = cellWDp, height = cellHDp)
                                    .padding(horizontal = 5.dp, vertical = 3.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(DropSlotBg)
                                    .border(1.5.dp, DropSlotBorder, RoundedCornerShape(16.dp))
                            )
                        }

                        // Tiles placed via spring-animated IntOffset -> buttery smooth launcher reflow!
                        if (gridSize.width > 0) {
                            pageTools.forEachIndexed { slotIdx, tool ->
                                key(tool.id) {
                                    val isBeingDragged = draggingTool?.id == tool.id
                                    val col = slotIdx % 3
                                    val row = slotIdx / 3
                                    val animatedOffset by animateIntOffsetAsState(
                                        targetValue = IntOffset(col * cellW, row * cellH),
                                        animationSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = 500f
                                        ),
                                        label = "tile_reflow_${tool.id.name}"
                                    )

                                    Box(
                                        modifier = Modifier
                                            .offset { animatedOffset }
                                            .semantics(mergeDescendants = true) {
                                                if (!isEditing) {
                                                    role = Role.Button
                                                    semanticsClick { onToolClick(tool); true }
                                                }
                                            }
                                            .size(width = cellWDp, height = cellHDp)
                                            .graphicsLayer {
                                                alpha = if (isBeingDragged) 0f else 1f
                                            }
                                    ) {
                                        FavoriteToolTile(
                                            tool = tool,
                                            isEditing = isEditing,
                                            isFloating = false,
                                            onRemove = { onRemoveFavorite(tool.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating lifted copy of the dragged tile right under the user's finger (never clipped by pager!)
            val activeDragTool = draggingTool
            if (activeDragTool != null && gridSize.width > 0) {
                val liftScale by animateFloatAsState(
                    targetValue = 1.10f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
                    label = "drag_lift_scale"
                )
                val floatX = (dragFingerPos.x - dragGrabOffset.x).roundToInt()
                val floatY = (dragFingerPos.y - dragGrabOffset.y).roundToInt()

                Box(
                    modifier = Modifier
                        .zIndex(20f)
                        .offset { IntOffset(floatX, floatY) }
                        .size(width = cellWDp, height = cellHDp)
                        .graphicsLayer {
                            scaleX = liftScale
                            scaleY = liftScale
                            alpha = 0.96f
                        }
                ) {
                    FavoriteToolTile(
                        tool = activeDragTool,
                        isEditing = false,
                        isFloating = true,
                        onRemove = {}
                    )
                }
            }

            // White context menu for long-pressed tile in Favorites / Recents
            val menuTool = contextMenuTool
            DropdownMenu(
                expanded = menuTool != null,
                onDismissRequest = { contextMenuTool = null },
                offset = contextMenuOffset,
                containerColor = SurfaceWhite,
                shape = RoundedCornerShape(16.dp)
            ) {
                if (menuTool != null) {
                    val alreadyFav = menuTool.id in allFavoriteSet
                    DropdownMenuItem(
                        leadingIcon = {
                            if (alreadyFav) {
                                StarFilledIcon(color = StarGold, modifier = Modifier.size(18.dp))
                            } else {
                                StarOutlineIcon(color = TextPrimary, modifier = Modifier.size(18.dp))
                            }
                        },
                        text = {
                            Text(
                                text = if (alreadyFav) "Убрать из избранного" else "Добавить в избранное",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (alreadyFav) AccentRed else TextPrimary
                            )
                        },
                        onClick = {
                            contextMenuTool = null
                            if (alreadyFav) onRemoveFavorite(menuTool.id) else onAddFavorite(menuTool.id)
                        }
                    )
                }
            }
        }

        // Bottom Android-Style Home + Dots Page Indicator
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pageCount = pages.size.coerceAtLeast(1)
            for (idx in 0 until pageCount) {
                val isSelected = idx == pagerState.currentPage
                val tint by animateColorAsState(
                    targetValue = if (isSelected) IndicatorActive else IndicatorInactive,
                    animationSpec = tween(durationMillis = 180),
                    label = "page_ind_color_$idx"
                )

                Box(
                    modifier = Modifier
                        .padding(horizontal = 5.dp)
                        .clip(CircleShape)
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        }
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (idx == 0) {
                        val iconSize by animateDpAsState(
                            targetValue = if (isSelected) 12.dp else 10.5.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "home_ind_size"
                        )
                        HomePageIndicatorIcon(
                            color = tint,
                            modifier = Modifier.size(iconSize)
                        )
                    } else {
                        val dotSize by animateDpAsState(
                            targetValue = if (isSelected) 8.dp else 6.5.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "dot_ind_size_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(tint)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteToolTile(
    tool: CatalogTool,
    isEditing: Boolean,
    isFloating: Boolean,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 1.dp, vertical = 2.dp)
            .then(
                if (isFloating) {
                    Modifier
                        .shadow(
                            elevation = 12.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = Color.Black.copy(alpha = 0.16f),
                            spotColor = Color.Black.copy(alpha = 0.22f)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceWhite)
                } else {
                    Modifier.clip(RoundedCornerShape(14.dp))
                }
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = tool.iconRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = tool.title,
                style = TextStyle(
                    fontSize = 12.sp,
                    lineHeight = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tool.section.title,
                style = TextStyle(
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    letterSpacing = (-0.2).sp,
                    fontWeight = FontWeight.Normal,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isEditing) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 4.dp, top = 1.dp)
                    .size(21.dp)
                    .clip(CircleShape)
                    .background(AccentRed)
                    .clickable { onRemove() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "−",
                    color = PureWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CatalogToolRow(
    tool: CatalogTool,
    rowHeight: androidx.compose.ui.unit.Dp,
    showFavoriteToggle: Boolean,
    isFavorite: Boolean,
    onAddFavorite: () -> Unit,
    onRemoveFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var menuExpanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }

    val latestShowToggle by rememberUpdatedState(showFavoriteToggle)
    val latestIsFavorite by rememberUpdatedState(isFavorite)
    val latestOnAdd by rememberUpdatedState(onAddFavorite)
    val latestOnRemove by rememberUpdatedState(onRemoveFavorite)
    val latestOnClick by rememberUpdatedState(onClick)

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    semanticsClick {
                        if (showFavoriteToggle) {
                            if (isFavorite) onRemoveFavorite() else onAddFavorite()
                        } else onClick()
                        true
                    }
                }
                .pointerInput(tool.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        val pid = down.id
                        val downPos = down.position
                        val slop = 14.dp.toPx()
                        var longPressed = false
                        var moved = false

                        val lpJob = scope.launch {
                            delay(340L)
                            longPressed = true
                            if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            menuOffset = with(density) {
                                DpOffset(downPos.x.toDp().coerceIn(16.dp, 200.dp), 0.dp)
                            }
                            menuExpanded = true
                        }

                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == pid } ?: break
                            if (ch.isConsumed) {
                                moved = true
                                break
                            }
                            if (!ch.pressed) break
                            if (hypot(ch.position.x - downPos.x, ch.position.y - downPos.y) > slop) {
                                moved = true
                                break
                            }
                        }

                        lpJob.cancel()
                        if (!longPressed && !moved) {
                            if (latestShowToggle) {
                                if (latestIsFavorite) latestOnRemove() else latestOnAdd()
                            } else {
                                latestOnClick()
                            }
                        }
                    }
                }
                .height(rowHeight)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = tool.iconRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(35.dp)
            )

            Spacer(modifier = Modifier.width(18.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = tool.title,
                    style = TextStyle(
                        fontSize = 15.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tool.section.title,
                    style = TextStyle(
                        fontSize = 12.5.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showFavoriteToggle) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (isFavorite) onRemoveFavorite() else onAddFavorite()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isFavorite) {
                        StarFilledIcon(color = StarGold, modifier = Modifier.size(21.dp))
                    } else {
                        StarOutlineIcon(color = TextMuted, modifier = Modifier.size(21.dp))
                    }
                }
            }
        }

        // White Context Menu on Long-Press ("Добавить в избранное" / "Убрать из избранного")
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            offset = menuOffset,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(16.dp)
        ) {
            DropdownMenuItem(
                leadingIcon = {
                    if (isFavorite) {
                        StarFilledIcon(color = StarGold, modifier = Modifier.size(18.dp))
                    } else {
                        StarOutlineIcon(color = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                },
                text = {
                    Text(
                        text = if (isFavorite) "Убрать из избранного" else "Добавить в избранное",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isFavorite) AccentRed else TextPrimary
                    )
                },
                onClick = {
                    menuExpanded = false
                    if (isFavorite) onRemoveFavorite() else onAddFavorite()
                }
            )
        }
    }
}
