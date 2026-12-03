package com.cnc.calculator.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.model.HistoryItem
import com.cnc.calculator.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

@Composable
fun HistoryPanel(
    history: List<HistoryItem>,
    selectedId: Long?,
    onItemClick: (HistoryItem) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val dateFmt = remember { SimpleDateFormat("dd.MM.yy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LaunchedEffect(history.size) {
        if (history.isNotEmpty()) {
            listState.scrollToItem(history.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
            .padding(end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Журнал расчётов пуст",
                    fontSize = 14.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(history, key = { it.id }) { item ->
                    HistoryRowCard(
                        item = item,
                        isSelected = item.id == selectedId,
                        dateFmt = dateFmt,
                        timeFmt = timeFmt,
                        onClick = { onItemClick(item) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .padding(bottom = 4.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (history.isNotEmpty()) HistoryButtonBg else HistoryButtonBg.copy(alpha = 0.5f))
                .clickable(enabled = history.isNotEmpty()) { onClearHistory() }
                .padding(horizontal = 20.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Очистить журнал",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (history.isNotEmpty()) TextPrimary else TextMuted
            )
        }
    }
}

@Composable
private fun HistoryRowCard(
    item: HistoryItem,
    isSelected: Boolean,
    dateFmt: SimpleDateFormat,
    timeFmt: SimpleDateFormat,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val clipboardController = LocalClipboardPopupController.current
    val latestOnClick by rememberUpdatedState(onClick)
    val latestResult by rememberUpdatedState(item.result)

    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    val rowBg by animateColorAsState(
        targetValue = if (isSelected) DividerLight else Color.Transparent,
        label = "history_row_bg"
    )

    val (dateStr, timeStr) = remember(item.timestamp) {
        val d = Date(item.timestamp)
        dateFmt.format(d) to timeFmt.format(d)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { rowBounds = it.boundsInRoot() }
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .pointerInput(item.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pid = down.id
                    val start = down.position
                    var longPressed = false
                    var moved = false

                    val lpJob = if (clipboardController != null) {
                        scope.launch {
                            delay(380L)
                            longPressed = true
                            if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            clipboardController.show(
                                copyText = latestResult,
                                anchorBoundsInRoot = rowBounds,
                                onPaste = null
                            )
                        }
                    } else null

                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == pid } ?: break
                        if (ch.isConsumed) {
                            moved = true
                            break
                        }
                        if (!ch.pressed) break
                        if (hypot(ch.position.x - start.x, ch.position.y - start.y) > 14.dp.toPx()) {
                            moved = true
                            break
                        }
                    }

                    lpJob?.cancel()
                    if (!longPressed && !moved) {
                        latestOnClick()
                    }
                }
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left side: Date and Time (HH:mm without seconds)
        Column(
            modifier = Modifier.padding(end = 8.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dateStr,
                fontSize = 11.sp,
                color = TextMuted,
                maxLines = 1
            )
            Text(
                text = timeStr,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary,
                maxLines = 1
            )
        }

        // Right side: Expression & Green Result
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = item.expression,
                fontSize = 16.sp,
                color = TextPrimary.copy(alpha = 0.85f),
                textAlign = TextAlign.End
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = "=${item.result}",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = AccentGreen,
                textAlign = TextAlign.End
            )
        }
    }
}
