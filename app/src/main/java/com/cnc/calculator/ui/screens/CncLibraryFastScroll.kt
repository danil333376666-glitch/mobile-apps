package com.cnc.calculator.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.cnc.calculator.ui.screens.workshop.WorkshopPalette
import kotlin.math.roundToInt

internal val CncLibraryGutter = 16.dp

@Composable
internal fun CncFastScrollColumn(
    palette: WorkshopPalette,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    spacedBy: Arrangement.Vertical = Arrangement.Top,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    Box(modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = contentPadding,
            verticalArrangement = spacedBy,
            state = state,
            content = content
        )
        val scrollable by remember(state) {
            derivedStateOf { state.canScrollBackward || state.canScrollForward }
        }
        if (scrollable) {
            CncScrollHandle(state, palette, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(24.dp))
        }
    }
}

@Composable
private fun CncScrollHandle(state: LazyListState, palette: WorkshopPalette, modifier: Modifier) {
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val scrollPosition by remember(state) {
        derivedStateOf {
            when {
                !state.canScrollBackward -> 0f
                !state.canScrollForward -> 1f
                else -> {
                    val info = state.layoutInfo
                    val first = info.visibleItemsInfo.firstOrNull { it.index == state.firstVisibleItemIndex }
                    val last = info.visibleItemsInfo.lastOrNull()
                    val start = state.firstVisibleItemIndex +
                        (state.firstVisibleItemScrollOffset.toFloat() / (first?.size ?: 1).coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                    val end = if (last == null) start + 1 else last.index +
                        ((info.viewportEndOffset - last.offset).toFloat() / last.size.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                    val remaining = (info.totalItemsCount - end).coerceAtLeast(0f)
                    (start / (start + remaining).coerceAtLeast(1f)).coerceIn(0f, 1f)
                }
            }
        }
    }
    val animatedPosition by animateFloatAsState(
        targetValue = dragPosition ?: scrollPosition,
        animationSpec = if (dragPosition != null) snap() else tween(100, easing = LinearEasing),
        label = "cnc_scroll_thumb"
    )

    fun seek(fraction: Float) {
        val total = state.layoutInfo.totalItemsCount
        if (total > 0) state.requestScrollToItem(((total - 1) * fraction).roundToInt().coerceIn(0, total - 1))
    }

    BoxWithConstraints(
        modifier = modifier.padding(vertical = 5.dp).semantics {
            contentDescription = "Быстрая прокрутка"
            progressBarRangeInfo = ProgressBarRangeInfo(scrollPosition, 0f..1f)
            setProgress {
                seek(it.coerceIn(0f, 1f))
                true
            }
        }
    ) {
        val thumbHeight = minOf(40.dp, maxHeight)
        val trackHeightPx = constraints.maxHeight
        Box(
            Modifier.fillMaxSize().pointerInput(state, thumbHeight) {
                val halfThumb = thumbHeight.toPx() / 2f
                val travel = (size.height - halfThumb * 2f).coerceAtLeast(1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    try {
                        var pointer = down
                        while (pointer.pressed) {
                            val position = ((pointer.position.y - halfThumb) / travel).coerceIn(0f, 1f)
                            if (dragPosition != position) {
                                dragPosition = position
                                seek(position)
                            }
                            pointer.consume()
                            pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        }
                    } finally {
                        dragPosition = null
                    }
                }
            }
        ) {
            Box(
                Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)
                    .fillMaxHeight().width(2.dp).clip(CircleShape).background(palette.border)
            )
            Box(
                Modifier.align(Alignment.TopEnd).padding(end = 2.dp)
                    .offset {
                        val travel = (trackHeightPx - thumbHeight.roundToPx()).coerceAtLeast(0)
                        IntOffset(0, (travel * (dragPosition ?: animatedPosition)).roundToInt())
                    }
                    .width(if (dragPosition == null) 6.dp else 8.dp)
                    .height(thumbHeight).clip(CircleShape)
                    .background(if (dragPosition == null) palette.textSecondary else palette.accent)
            )
        }
    }
}
