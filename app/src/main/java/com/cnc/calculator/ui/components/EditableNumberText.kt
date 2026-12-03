package com.cnc.calculator.ui.components

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import android.view.HapticFeedbackConstants
import com.cnc.calculator.ui.theme.AppThemeState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.ui.theme.AccentGreen
import com.cnc.calculator.ui.theme.TextMuted
import com.cnc.calculator.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

private class ActiveCharAnim(
    val id: Long,
    var nonSpaceIndex: Int,
    val progress: Animatable<Float, AnimationVector1D> = Animatable(0f)
)

private class CharAnimTracker(initialNonSpace: String) {
    var prevNonSpace: String = initialNonSpace
    var nextId: Long = 1L
    val anims = ArrayList<ActiveCharAnim>(4)
    val pendingLaunch = ArrayList<ActiveCharAnim>(4)
}

private enum class HandleDragTarget {
    NONE,
    START,
    END
}

private fun isHighlightableOperator(text: String, index: Int): Boolean {
    val ch = text[index]
    if (ch !in setOf('+', '−', '-', '×', '÷', '%', '^')) return false
    if ((ch == '+' || ch == '−' || ch == '-') && index > 0 && text[index - 1] == 'E') {
        return false
    }
    return true
}

private fun isNumericTokenChar(text: String, idx: Int): Boolean {
    if (idx !in text.indices) return false
    val c = text[idx]
    if (c.isDigit() || c == ',' || c == ' ' || c == '\u00A0' || c == 'E') return true
    // Allow '+'/'-'/'−' immediately after 'E' in scientific notation
    if ((c == '+' || c == '-' || c == '−') && idx > 0 && text[idx - 1] == 'E') return true
    return false
}

/**
 * Picks a smart initial selection range around [offset] on long-press:
 * - On a number inside an expression (e.g. "45,5" in "120+45,5×2"), selects just "45,5".
 * - On a function name (e.g. "sin("), selects that token.
 * - On a standalone operator/symbol, selects that character (user can drag handles to expand).
 */
private fun findSmartSelectionRange(displayText: String, offset: Int): TextRange {
    if (displayText.isEmpty()) return TextRange.Zero
    val len = displayText.length
    val probe = offset.coerceIn(0, len - 1)

    // Check if inside a multi-character function token
    var p = 0
    while (p < len) {
        val matched = MathEvaluator.FUNCTION_TOKENS.firstOrNull { displayText.startsWith(it, p) }
        if (matched != null) {
            val end = p + matched.length
            if (probe in p until end) {
                return TextRange(p, end)
            }
            p = end
        } else {
            p++
        }
    }

    // Check if on or adjacent to a numeric token
    val numProbe = when {
        isNumericTokenChar(displayText, probe) && displayText[probe] != ' ' -> probe
        probe > 0 && isNumericTokenChar(displayText, probe - 1) && displayText[probe - 1] != ' ' -> probe - 1
        probe + 1 < len && isNumericTokenChar(displayText, probe + 1) && displayText[probe + 1] != ' ' -> probe + 1
        else -> -1
    }

    if (numProbe != -1) {
        var start = numProbe
        while (start > 0 && isNumericTokenChar(displayText, start - 1)) start--
        var end = numProbe + 1
        while (end < len && isNumericTokenChar(displayText, end)) end++

        // Trim any accidental leading/trailing spaces
        while (start < end && (displayText[start] == ' ' || displayText[start] == '\u00A0')) start++
        while (end > start && (displayText[end - 1] == ' ' || displayText[end - 1] == '\u00A0')) end--

        if (start < end) return TextRange(start, end)
    }

    // Fallback: select the character under finger
    return TextRange(probe, (probe + 1).coerceAtMost(len))
}

/**
 * Interactive number display combining:
 * - Zero-flash per-character spring entrance animation.
 * - Exact TextMeasurer auto-fit so all 15 digits always fit visibly without clipping.
 * - Pixel-accurate tap-to-place virtual blinking cursor (no system keyboard).
 * - Long-press partial range selection with draggable teardrop handles so users can select
 *   and copy any exact number or substring (plus "Выбрать всё" and range-replacing "Вставить").
 */
@Composable
fun EditableNumberText(
    displayText: String,
    cursorDisplayIndex: Int,
    showCursor: Boolean,
    cursorColorProvider: () -> Color,
    copyText: String,
    onCursorTapped: (displayOffset: Int) -> Unit,
    modifier: Modifier = Modifier,
    highlightOperators: Boolean = false,
    animateChars: Boolean = true,
    suppressCharAnimation: Boolean = false,
    compactHandles: Boolean = false,
    placeholderText: String = "0",
    maxFontSizeSp: Float = 42f,
    minFontSizeSp: Float = 24f,
    fontWeight: FontWeight = FontWeight.Light,
    textColor: Color = TextPrimary,
    placeholderColor: Color = TextMuted,
    onPaste: ((text: String, replaceDisplayRange: TextRange?) -> Unit)? = null
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val textMeasurer = rememberTextMeasurer()
    val clipboardController = LocalClipboardPopupController.current
    val ownerId = remember { Any() }

    val latestOnCursorTapped by rememberUpdatedState(onCursorTapped)
    val latestCopyText by rememberUpdatedState(copyText)
    val latestOnPaste by rememberUpdatedState(onPaste)
    val latestDisplayText by rememberUpdatedState(displayText)
    val latestShowCursor by rememberUpdatedState(showCursor)

    val scrollState = rememberScrollState()
    var containerWidthPx by remember { mutableIntStateOf(0) }
    var fieldBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var canvasBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    // Partial selection state (display indices: start inclusive, end exclusive)
    var selectionRange by remember { mutableStateOf<TextRange?>(null) }
    val latestSelection by rememberUpdatedState(selectionRange)

    // Clear selection cleanly whenever text mutates or field loses focus
    LaunchedEffect(displayText, showCursor) {
        if (selectionRange != null) {
            selectionRange = null
            clipboardController?.unregisterSelection(ownerId)
        }
    }

    DisposableEffect(ownerId) {
        onDispose {
            clipboardController?.unregisterSelection(ownerId)
        }
    }

    val effectiveContainerWidthPx = if (containerWidthPx > 0) {
        containerWidthPx
    } else {
        with(density) { (config.screenWidthDp.dp - 56.dp).toPx().roundToInt().coerceAtLeast(120) }
    }

    // Reserve minimal horizontal room for cursor + handle clearance
    val sidePadDp = 16.dp
    val sidePadPx = with(density) { sidePadDp.toPx() }
    val handleRadiusDp = 8.5.dp
    val handleRadiusPx = with(density) { handleRadiusDp.toPx() }
    val handleHitRadiusPx = with(density) { 28.dp.toPx() }

    val cursorReservePx = with(density) { 10.dp.toPx() }
    val maxFitWidthPx = (effectiveContainerWidthPx - cursorReservePx).coerceAtLeast(60f)

    // Auto-fit font size so 15 digits stay large while fitting cleanly on screen
    val resolvedFontSizeSp = remember(displayText, effectiveContainerWidthPx, maxFontSizeSp, minFontSizeSp, fontWeight) {
        if (displayText.isEmpty()) {
            maxFontSizeSp
        } else {
            val measured = textMeasurer.measure(
                text = AnnotatedString(displayText),
                style = TextStyle(fontSize = maxFontSizeSp.sp, fontWeight = fontWeight),
                maxLines = 1,
                softWrap = false
            ).size.width.toFloat()

            if (measured <= maxFitWidthPx || measured <= 1f) {
                maxFontSizeSp
            } else {
                val fitted = maxFontSizeSp * (maxFitWidthPx / measured) * 0.985f
                fitted.coerceIn(minFontSizeSp, maxFontSizeSp)
            }
        }
    }

    val textStyle = remember(resolvedFontSizeSp, fontWeight, textColor) {
        TextStyle(
            fontSize = resolvedFontSizeSp.sp,
            fontWeight = fontWeight,
            color = textColor
        )
    }

    val placeholderStyle = remember(resolvedFontSizeSp, fontWeight, placeholderColor) {
        TextStyle(
            fontSize = resolvedFontSizeSp.sp,
            fontWeight = fontWeight,
            color = placeholderColor
        )
    }

    val nonSpaceText = remember(displayText) {
        displayText.filter { it != ' ' && it != '\u00A0' }
    }

    val nonSpaceToDisplayIndex = remember(displayText) {
        val list = IntArray(nonSpaceText.length)
        var k = 0
        for (i in displayText.indices) {
            val c = displayText[i]
            if (c != ' ' && c != '\u00A0') {
                list[k++] = i
            }
        }
        list
    }

    val cursorNonSpace = remember(displayText, cursorDisplayIndex) {
        val clamped = cursorDisplayIndex.coerceIn(0, displayText.length)
        var count = 0
        for (i in 0 until clamped) {
            val c = displayText[i]
            if (c != ' ' && c != '\u00A0') count++
        }
        count
    }

    // Zero-flash synchronous character entrance tracker
    val tracker = remember { CharAnimTracker(nonSpaceText) }
    var completionVersion by remember { mutableIntStateOf(0) }

    if (tracker.prevNonSpace != nonSpaceText) {
        val oldStr = tracker.prevNonSpace
        val newStr = nonSpaceText
        tracker.prevNonSpace = newStr

        if (!animateChars || suppressCharAnimation || newStr.isEmpty()) {
            tracker.anims.clear()
            tracker.pendingLaunch.clear()
        } else {
            val oldLen = oldStr.length
            val newLen = newStr.length

            fun queueAnim(nsIdx: Int) {
                val entry = ActiveCharAnim(id = tracker.nextId++, nonSpaceIndex = nsIdx)
                tracker.anims.add(entry)
                tracker.pendingLaunch.add(entry)
            }

            when {
                newLen > oldLen -> {
                    val delta = newLen - oldLen
                    val insertEnd = cursorNonSpace.coerceIn(delta, newLen)
                    val insertStart = (insertEnd - delta).coerceAtLeast(0)
                    for (a in tracker.anims) {
                        if (a.nonSpaceIndex >= insertStart) {
                            a.nonSpaceIndex += delta
                        }
                    }
                    for (idx in insertStart until insertEnd) {
                        queueAnim(idx)
                    }
                }
                newLen < oldLen -> {
                    val delta = oldLen - newLen
                    val delStart = cursorNonSpace.coerceIn(0, newLen)
                    val delEnd = delStart + delta
                    val iter = tracker.anims.iterator()
                    while (iter.hasNext()) {
                        val a = iter.next()
                        when {
                            a.nonSpaceIndex in delStart until delEnd -> iter.remove()
                            a.nonSpaceIndex >= delEnd -> a.nonSpaceIndex -= delta
                        }
                    }
                }
                else -> {
                    val changedIdx = (cursorNonSpace - 1).coerceIn(0, newLen - 1)
                    tracker.anims.removeAll { it.nonSpaceIndex == changedIdx }
                    queueAnim(changedIdx)
                }
            }
        }
    }

    SideEffect {
        if (tracker.pendingLaunch.isNotEmpty()) {
            val batch = ArrayList(tracker.pendingLaunch)
            tracker.pendingLaunch.clear()
            for (entry in batch) {
                scope.launch {
                    entry.progress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.60f,
                            stiffness = 680f
                        )
                    )
                    if (tracker.anims.remove(entry)) {
                        completionVersion++
                    }
                }
            }
        }
    }

    val animSnapshot = remember(displayText, completionVersion, tracker.anims.size) {
        if (tracker.anims.isEmpty()) emptyList() else tracker.anims.toList()
    }

    val animatingDisplaySet = remember(displayText, animSnapshot) {
        if (animSnapshot.isEmpty()) {
            emptySet()
        } else {
            buildSet {
                for (a in animSnapshot) {
                    val ns = a.nonSpaceIndex
                    if (ns in nonSpaceToDisplayIndex.indices) {
                        add(nonSpaceToDisplayIndex[ns])
                    }
                }
            }
        }
    }

    val fullLayout = remember(displayText, textStyle, placeholderText, placeholderStyle) {
        if (displayText.isEmpty()) {
            textMeasurer.measure(
                text = AnnotatedString(placeholderText),
                style = placeholderStyle,
                maxLines = 1,
                softWrap = false
            )
        } else {
            textMeasurer.measure(
                text = AnnotatedString(displayText),
                style = textStyle,
                maxLines = 1,
                softWrap = false
            )
        }
    }
    val latestFullLayout by rememberUpdatedState(fullLayout)

    val staticLayout = remember(displayText, textStyle, highlightOperators, animatingDisplaySet) {
        if (displayText.isEmpty()) {
            null
        } else {
            val annotated = buildAnnotatedString {
                for (i in displayText.indices) {
                    val ch = displayText[i]
                    val isMasked = i in animatingDisplaySet
                    val isOp = highlightOperators && isHighlightableOperator(displayText, i)
                    when {
                        isMasked -> withStyle(SpanStyle(color = Color.Transparent)) { append(ch) }
                        isOp -> withStyle(SpanStyle(color = AccentGreen)) { append(ch) }
                        else -> append(ch)
                    }
                }
            }
            textMeasurer.measure(
                text = annotated,
                style = textStyle,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    val activeCharLayouts = remember(displayText, textStyle, highlightOperators, animSnapshot) {
        if (animSnapshot.isEmpty() || displayText.isEmpty()) {
            emptyMap()
        } else {
            buildMap {
                for (a in animSnapshot) {
                    val ns = a.nonSpaceIndex
                    if (ns in nonSpaceToDisplayIndex.indices) {
                        val dispIdx = nonSpaceToDisplayIndex[ns]
                        val ch = displayText[dispIdx]
                        val isOp = highlightOperators && isHighlightableOperator(displayText, dispIdx)
                        val chStyle = if (isOp) textStyle.copy(color = AccentGreen) else textStyle
                        put(
                            a.id,
                            dispIdx to textMeasurer.measure(
                                text = AnnotatedString(ch.toString()),
                                style = chStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        )
                    }
                }
            }
        }
    }

    var cursorAlpha by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(showCursor, displayText, selectionRange, cursorDisplayIndex) {
        cursorAlpha = 1f
        if (showCursor && selectionRange == null) {
            while (true) {
                delay(540)
                cursorAlpha = if (cursorAlpha == 1f) 0f else 1f
            }
        }
    }

    val topPadDp = (resolvedFontSizeSp * 0.12f).dp
    val topPadPx = with(density) { topPadDp.toPx() }
    val bottomPadDp = if (compactHandles) {
        if (selectionRange != null) 22.dp else 6.dp
    } else {
        24.dp
    }

    // Helper: compute root-space handle centers & selection bounding rect for popup anchoring
    fun computeHandleCentersInRoot(sel: TextRange, layout: TextLayoutResult): Pair<Offset, Offset> {
        val textH = layout.size.height.toFloat()
        val vPad = textH * 0.08f
        val botY = (topPadPx + textH - vPad).coerceAtLeast(topPadPx + with(density) { 8.dp.toPx() })
        val safeStart = sel.min.coerceIn(0, layout.layoutInput.text.length)
        val safeEnd = sel.max.coerceIn(0, layout.layoutInput.text.length)
        val startX = sidePadPx + layout.getCursorRect(safeStart).left
        val endX = sidePadPx + layout.getCursorRect(safeEnd).left

        val leftCenter = Offset(
            x = canvasBoundsInRoot.left + startX - handleRadiusPx,
            y = canvasBoundsInRoot.top + botY + handleRadiusPx
        )
        val rightCenter = Offset(
            x = canvasBoundsInRoot.left + endX + handleRadiusPx,
            y = canvasBoundsInRoot.top + botY + handleRadiusPx
        )
        return leftCenter to rightCenter
    }

    fun computeSelectionAnchorInRoot(sel: TextRange, layout: TextLayoutResult): Rect {
        val safeStart = sel.min.coerceIn(0, layout.layoutInput.text.length)
        val safeEnd = sel.max.coerceIn(0, layout.layoutInput.text.length)
        val startX = canvasBoundsInRoot.left + sidePadPx + layout.getCursorRect(safeStart).left
        val endX = canvasBoundsInRoot.left + sidePadPx + layout.getCursorRect(safeEnd).left
        val textH = layout.size.height.toFloat()
        val top = canvasBoundsInRoot.top + topPadPx
        val bottom = top + textH + handleRadiusPx * 2.2f
        val left = startX.coerceIn(fieldBoundsInRoot.left, fieldBoundsInRoot.right)
        val right = endX.coerceIn(left, fieldBoundsInRoot.right)
        return Rect(left, top, right.coerceAtLeast(left + 12f), bottom)
    }

    fun showSelectionPopup(sel: TextRange) {
        val ctrl = clipboardController ?: return
        val text = latestDisplayText
        val layout = latestFullLayout
        if (text.isEmpty() || sel.collapsed) return

        val safeStart = sel.min.coerceIn(0, text.length)
        val safeEnd = sel.max.coerceIn(safeStart, text.length)
        if (safeStart >= safeEnd) return

        val selectedSubstring = text.substring(safeStart, safeEnd).trim()
        val isAllSelected = safeStart == 0 && safeEnd == text.length
        val anchorRect = computeSelectionAnchorInRoot(TextRange(safeStart, safeEnd), layout)

        val pasteCallback: ((String) -> Unit)? = latestOnPaste?.let { cb ->
            { pastedText -> cb(pastedText, TextRange(safeStart, safeEnd)) }
        }
        val selectAllCallback: (() -> Unit)? = if (!isAllSelected) {
            {
                val fullSel = TextRange(0, text.length)
                selectionRange = fullSel
                showSelectionPopup(fullSel)
            }
        } else null

        ctrl.show(
            copyText = selectedSubstring.ifEmpty { latestCopyText },
            anchorBoundsInRoot = anchorRect,
            onSelectAll = selectAllCallback,
            onPaste = pasteCallback
        )
    }

    // Keep MainActivity's gesture guard updated with exact root rects of both teardrop handles
    LaunchedEffect(selectionRange, canvasBoundsInRoot, fieldBoundsInRoot, fullLayout) {
        val sel = selectionRange
        val ctrl = clipboardController
        if (sel != null && !sel.collapsed && ctrl != null && canvasBoundsInRoot != Rect.Zero) {
            val (leftC, rightC) = computeHandleCentersInRoot(sel, fullLayout)
            val leftZone = Rect(
                leftC.x - handleHitRadiusPx,
                leftC.y - handleHitRadiusPx,
                leftC.x + handleHitRadiusPx,
                leftC.y + handleHitRadiusPx
            )
            val rightZone = Rect(
                rightC.x - handleHitRadiusPx,
                rightC.y - handleHitRadiusPx,
                rightC.x + handleHitRadiusPx,
                rightC.y + handleHitRadiusPx
            )
            ctrl.registerSelection(
                ownerId = ownerId,
                fieldBounds = fieldBoundsInRoot,
                handleRects = listOf(leftZone, rightZone),
                onClear = { selectionRange = null }
            )
        } else {
            ctrl?.unregisterSelection(ownerId)
        }
    }

    // Keep cursor smoothly scrolled into view when typing/moving cursor
    LaunchedEffect(cursorDisplayIndex, displayText, resolvedFontSizeSp, containerWidthPx) {
        if (scrollState.maxValue <= 0 || selectionRange != null) return@LaunchedEffect
        val clamped = cursorDisplayIndex.coerceIn(0, displayText.length)
        if (clamped >= displayText.length) {
            scrollState.animateScrollTo(scrollState.maxValue)
        } else {
            val cursorX = sidePadPx + fullLayout.getCursorRect(clamped).left
            val pad = with(density) { 28.dp.toPx() }
            val viewport = effectiveContainerWidthPx.toFloat()
            val curScroll = scrollState.value.toFloat()
            when {
                cursorX < curScroll + pad -> {
                    scrollState.animateScrollTo((cursorX - pad).roundToInt().coerceAtLeast(0))
                }
                cursorX > curScroll + viewport - pad -> {
                    scrollState.animateScrollTo(
                        (cursorX - viewport + pad).roundToInt().coerceIn(0, scrollState.maxValue)
                    )
                }
            }
        }
    }

    val canvasWidthDp = with(density) { (fullLayout.size.width + sidePadPx * 2f + 4.dp.toPx()).toDp() }
    val canvasHeightDp = with(density) { fullLayout.size.height.toDp() } + topPadDp + bottomPadDp

    Box(
        modifier = modifier
            .semantics { text = AnnotatedString(displayText.ifEmpty { placeholderText }) }
            .onSizeChanged { containerWidthPx = it.width }
            .onGloballyPositioned { fieldBoundsInRoot = it.boundsInRoot() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pointerId = down.id
                    val downPos = down.position
                    val downRoot = Offset(
                        x = fieldBoundsInRoot.left + downPos.x,
                        y = fieldBoundsInRoot.top + downPos.y
                    )

                    // 1) Check if user grabbed either selection handle!
                    val existingSel = latestSelection
                    var dragTarget = HandleDragTarget.NONE
                    if (existingSel != null && !existingSel.collapsed && latestDisplayText.isNotEmpty()) {
                        val (leftC, rightC) = computeHandleCentersInRoot(existingSel, latestFullLayout)
                        val dLeft = hypot(downRoot.x - leftC.x, downRoot.y - leftC.y)
                        val dRight = hypot(downRoot.x - rightC.x, downRoot.y - rightC.y)
                        dragTarget = when {
                            dLeft <= handleHitRadiusPx && dLeft <= dRight -> HandleDragTarget.START
                            dRight <= handleHitRadiusPx -> HandleDragTarget.END
                            else -> HandleDragTarget.NONE
                        }
                    }

                    if (dragTarget != HandleDragTarget.NONE) {
                        down.consume()
                        clipboardController?.dismissPopupOnly()
                        if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

                        var currentSel = existingSel!!
                        var activeDrag = dragTarget

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()

                            val text = latestDisplayText
                            val layout = latestFullLayout
                            if (text.isEmpty()) break

                            // Convert finger X into text-local X (with slight inward bias toward handle tip)
                            val fingerRootX = fieldBoundsInRoot.left + change.position.x
                            val tipBias = if (activeDrag == HandleDragTarget.START) handleRadiusPx * 0.65f else -handleRadiusPx * 0.65f
                            val localX = fingerRootX - canvasBoundsInRoot.left - sidePadPx + tipBias
                            val localY = (layout.size.height / 2f).coerceAtLeast(1f)

                            val rawIdx = when {
                                localX <= 0f -> 0
                                localX >= layout.size.width -> text.length
                                else -> layout.getOffsetForPosition(Offset(localX, localY))
                                    .coerceIn(0, text.length)
                            }

                            val newSel = when (activeDrag) {
                                HandleDragTarget.START -> {
                                    when {
                                        rawIdx < currentSel.max -> TextRange(rawIdx, currentSel.max)
                                        rawIdx > currentSel.max -> {
                                            activeDrag = HandleDragTarget.END
                                            TextRange(currentSel.max, rawIdx)
                                        }
                                        else -> TextRange((currentSel.max - 1).coerceAtLeast(0), currentSel.max)
                                    }
                                }
                                HandleDragTarget.END -> {
                                    when {
                                        rawIdx > currentSel.min -> TextRange(currentSel.min, rawIdx)
                                        rawIdx < currentSel.min -> {
                                            activeDrag = HandleDragTarget.START
                                            TextRange(rawIdx, currentSel.min)
                                        }
                                        else -> TextRange(currentSel.min, (currentSel.min + 1).coerceAtMost(text.length))
                                    }
                                }
                                HandleDragTarget.NONE -> currentSel
                            }

                            if (newSel != currentSel && !newSel.collapsed) {
                                currentSel = newSel
                                selectionRange = newSel
                                if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        }

                        // Re-open Copy / Select All / Paste bar above the freshly adjusted selection!
                        if (!currentSel.collapsed) {
                            showSelectionPopup(currentSel)
                        }
                        return@awaitEachGesture
                    }

                    // 2) Normal Tap (move virtual cursor) OR Long-Press (select smart token & show handles + popup)
                    val slopPx = 14.dp.toPx()
                    var longPressed = false
                    var movedOrCancelled = false

                    val lpJob = if (clipboardController != null) {
                        scope.launch {
                            delay(340L)
                            longPressed = true
                            if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            val text = latestDisplayText
                            val layout = latestFullLayout
                            if (text.isEmpty()) {
                                // Empty field: still allow Paste if clipboard has content
                                clipboardController.show(
                                    copyText = "",
                                    anchorBoundsInRoot = fieldBoundsInRoot,
                                    onSelectAll = null,
                                    onPaste = latestOnPaste?.let { cb -> { pasted -> cb(pasted, null) } }
                                )
                            } else {
                                val tapRootX = fieldBoundsInRoot.left + downPos.x
                                val localX = tapRootX - canvasBoundsInRoot.left - sidePadPx
                                val localY = (layout.size.height / 2f).coerceAtLeast(1f)
                                val hitOffset = when {
                                    localX <= 0f -> 0
                                    localX >= layout.size.width -> (text.length - 1).coerceAtLeast(0)
                                    else -> layout.getOffsetForPosition(Offset(localX, localY))
                                        .coerceIn(0, (text.length - 1).coerceAtLeast(0))
                                }
                                // Activate field focus too if it wasn't focused yet
                                if (!latestShowCursor) {
                                    latestOnCursorTapped(text.length)
                                }
                                val smartSel = findSmartSelectionRange(text, hitOffset)
                                selectionRange = smartSel
                                showSelectionPopup(smartSel)
                            }
                        }
                    } else null

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (change.isConsumed) {
                            movedOrCancelled = true
                            break
                        }
                        if (!change.pressed) break
                        if (hypot(change.position.x - downPos.x, change.position.y - downPos.y) > slopPx) {
                            movedOrCancelled = true
                            break
                        }
                    }

                    lpJob?.cancel()

                    if (!longPressed && !movedOrCancelled) {
                        // Dismiss any existing selection and place virtual cursor at tapped position
                        if (selectionRange != null) {
                            selectionRange = null
                            clipboardController?.dismiss()
                        }
                        val currentText = latestDisplayText
                        val layout = latestFullLayout
                        val nearLeftEdgePx = 26.dp.toPx()
                        val targetOffset = if (currentText.isEmpty()) {
                            0
                        } else {
                            val tapRootX = fieldBoundsInRoot.left + downPos.x
                            val localX = tapRootX - canvasBoundsInRoot.left - sidePadPx
                            val localY = (layout.size.height / 2f).coerceAtLeast(1f)
                            when {
                                localX < -nearLeftEdgePx && !latestShowCursor -> currentText.length
                                localX <= 0f -> 0
                                localX >= layout.size.width -> currentText.length
                                else -> layout.getOffsetForPosition(Offset(localX, localY))
                                    .coerceIn(0, currentText.length)
                            }
                        }
                        if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        latestOnCursorTapped(targetOffset)
                    }
                }
            },
        contentAlignment = Alignment.CenterEnd
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(
                modifier = Modifier
                    .size(width = canvasWidthDp, height = canvasHeightDp)
                    .onGloballyPositioned { canvasBoundsInRoot = it.boundsInRoot() }
            ) {
                val topOffsetPx = topPadDp.toPx()
                val textH = fullLayout.size.height.toFloat()
                val accentColor = cursorColorProvider()
                val sel = selectionRange

                // 1) Draw selection highlight background behind selected text
                if (sel != null && !sel.collapsed && displayText.isNotEmpty()) {
                    val safeStart = sel.min.coerceIn(0, displayText.length)
                    val safeEnd = sel.max.coerceIn(safeStart, displayText.length)
                    val startX = sidePadPx + fullLayout.getCursorRect(safeStart).left
                    val endX = sidePadPx + fullLayout.getCursorRect(safeEnd).left
                    val hiTop = topOffsetPx + textH * 0.06f
                    val hiHeight = (textH * 0.88f).coerceAtLeast(10.dp.toPx())
                    val hiWidth = (endX - startX).coerceAtLeast(4.dp.toPx())

                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.22f),
                        topLeft = Offset(startX, hiTop),
                        size = Size(hiWidth, hiHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }

                // 2) Draw static text or placeholder
                if (displayText.isEmpty() || staticLayout == null) {
                    drawText(
                        textLayoutResult = fullLayout,
                        topLeft = Offset(sidePadPx, topOffsetPx)
                    )
                } else {
                    drawText(
                        textLayoutResult = staticLayout,
                        topLeft = Offset(sidePadPx, topOffsetPx)
                    )

                    val maxRisePx = (resolvedFontSizeSp * 0.34f).dp.toPx()
                    for (anim in animSnapshot) {
                        val pair = activeCharLayouts[anim.id] ?: continue
                        val (dispIdx, charLayout) = pair
                        if (dispIdx !in displayText.indices) continue

                        val p = anim.progress.value
                        val alpha = (p * 1.45f).coerceIn(0f, 1f)
                        val scale = 0.64f + 0.36f * p
                        val riseY = (1f - p) * maxRisePx

                        val box = fullLayout.getBoundingBox(dispIdx)
                        val baselineAlignY = topOffsetPx + (fullLayout.firstBaseline - charLayout.firstBaseline)
                        val pivot = Offset(
                            x = sidePadPx + box.left + box.width / 2f,
                            y = topOffsetPx + textH * 0.55f
                        )

                        withTransform({
                            translate(left = 0f, top = riseY)
                            scale(scaleX = scale, scaleY = scale, pivot = pivot)
                        }) {
                            drawText(
                                textLayoutResult = charLayout,
                                topLeft = Offset(sidePadPx + box.left, baselineAlignY),
                                alpha = alpha
                            )
                        }
                    }
                }

                // 3) Draw either selection handles (when range is selected) OR blinking virtual cursor
                val vPad = textH * 0.08f
                val topY = topOffsetPx + vPad
                val botY = (topOffsetPx + textH - vPad).coerceAtLeast(topY + 8.dp.toPx())

                if (sel != null && !sel.collapsed && displayText.isNotEmpty()) {
                    val safeStart = sel.min.coerceIn(0, displayText.length)
                    val safeEnd = sel.max.coerceIn(safeStart, displayText.length)
                    val startX = sidePadPx + fullLayout.getCursorRect(safeStart).left
                    val endX = sidePadPx + fullLayout.getCursorRect(safeEnd).left
                    val lineW = 2.dp.toPx()
                    val r = handleRadiusPx

                    // Start vertical line + Left teardrop handle (pointed at top-right -> (startX, botY))
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(startX - lineW / 2f, topY),
                        size = Size(lineW, botY - topY),
                        cornerRadius = CornerRadius(lineW, lineW)
                    )
                    drawRect(
                        color = accentColor,
                        topLeft = Offset(startX - r, botY),
                        size = Size(r, r)
                    )
                    drawCircle(
                        color = accentColor,
                        radius = r,
                        center = Offset(startX - r, botY + r)
                    )

                    // End vertical line + Right teardrop handle (pointed at top-left -> (endX, botY))
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(endX - lineW / 2f, topY),
                        size = Size(lineW, botY - topY),
                        cornerRadius = CornerRadius(lineW, lineW)
                    )
                    drawRect(
                        color = accentColor,
                        topLeft = Offset(endX, botY),
                        size = Size(r, r)
                    )
                    drawCircle(
                        color = accentColor,
                        radius = r,
                        center = Offset(endX + r, botY + r)
                    )
                } else if (showCursor) {
                    val strokeW = 2.3.dp.toPx()
                    val cursorX = if (displayText.isEmpty()) {
                        sidePadPx + fullLayout.size.width.toFloat() + 2.dp.toPx()
                    } else {
                        val safeIdx = cursorDisplayIndex.coerceIn(0, displayText.length)
                        val rawX = sidePadPx + fullLayout.getCursorRect(safeIdx).left
                        if (safeIdx == displayText.length) rawX + 2.dp.toPx() else rawX
                    }

                    drawRoundRect(
                        color = accentColor.copy(alpha = cursorAlpha),
                        topLeft = Offset(cursorX - strokeW / 2f, topY),
                        size = Size(strokeW, botY - topY),
                        cornerRadius = CornerRadius(strokeW, strokeW)
                    )

                    if (displayText.isNotEmpty() && cursorDisplayIndex < displayText.length) {
                        drawCircle(
                            color = accentColor,
                            radius = 3.2.dp.toPx(),
                            center = Offset(cursorX, botY + 2.5.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}
