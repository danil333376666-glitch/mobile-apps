package com.cnc.calculator.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.ui.theme.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
data class ClipboardMenuRequest(
    val copyText: String,
    val anchorBoundsInRoot: Rect,
    val onSelectAll: (() -> Unit)? = null,
    val onPaste: ((String) -> Unit)? = null
)

@Stable
class ClipboardPopupController(private val scope: CoroutineScope) {
    var activeRequest by mutableStateOf<ClipboardMenuRequest?>(null)
        private set

    var toastMessage by mutableStateOf<String?>(null)
        private set

    var popupBoundsInRoot: Rect = Rect.Zero

    // Active virtual-cursor selection state (used by MainActivity to prevent swipe gestures from
    // hijacking handle drags and to clear selection cleanly on outside taps)
    private var selectionOwnerId: Any? = null
    private var selectionFieldBounds: Rect = Rect.Zero
    private var selectionHandleRects: List<Rect> = emptyList()
    private var selectionClearer: (() -> Unit)? = null

    private var toastJob: Job? = null

    val hasActiveSelection: Boolean
        get() = selectionClearer != null

    fun show(
        copyText: String,
        anchorBoundsInRoot: Rect,
        onSelectAll: (() -> Unit)? = null,
        onPaste: ((String) -> Unit)? = null
    ) {
        if (copyText.isEmpty() && onPaste == null && onSelectAll == null) return
        activeRequest = ClipboardMenuRequest(
            copyText = copyText,
            anchorBoundsInRoot = anchorBoundsInRoot,
            onSelectAll = onSelectAll,
            onPaste = onPaste
        )
    }

    fun registerSelection(
        ownerId: Any,
        fieldBounds: Rect,
        handleRects: List<Rect>,
        onClear: () -> Unit
    ) {
        if (selectionOwnerId != null && selectionOwnerId !== ownerId) {
            selectionClearer?.invoke()
        }
        selectionOwnerId = ownerId
        selectionFieldBounds = fieldBounds
        selectionHandleRects = handleRects
        selectionClearer = onClear
    }

    fun unregisterSelection(ownerId: Any) {
        if (selectionOwnerId === ownerId) {
            selectionOwnerId = null
            selectionFieldBounds = Rect.Zero
            selectionHandleRects = emptyList()
            selectionClearer = null
        }
    }

    fun isPointInsidePopup(pointInRoot: Offset): Boolean {
        if (activeRequest == null || popupBoundsInRoot == Rect.Zero) return false
        return popupBoundsInRoot.inflate(10f).contains(pointInRoot)
    }

    fun isPointOnSelectionHandles(pointInRoot: Offset): Boolean {
        if (selectionHandleRects.isEmpty()) return false
        return selectionHandleRects.any { it.contains(pointInRoot) }
    }

    fun isPointInsideSelectionField(pointInRoot: Offset): Boolean {
        if (selectionClearer == null || selectionFieldBounds == Rect.Zero) return false
        return selectionFieldBounds.inflate(8f).contains(pointInRoot)
    }

    fun dismissPopupOnly() {
        activeRequest = null
        popupBoundsInRoot = Rect.Zero
    }

    fun clearSelectionOnly() {
        val clearer = selectionClearer
        selectionOwnerId = null
        selectionFieldBounds = Rect.Zero
        selectionHandleRects = emptyList()
        selectionClearer = null
        clearer?.invoke()
    }

    fun dismiss() {
        dismissPopupOnly()
        clearSelectionOnly()
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        toastMessage = message
        toastJob = scope.launch {
            delay(1300L)
            toastMessage = null
        }
    }
}

val LocalClipboardPopupController = compositionLocalOf<ClipboardPopupController?> { null }

@Composable
fun ClipboardPopupOverlay(
    controller: ClipboardPopupController,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val density = LocalDensity.current

    val request = controller.activeRequest
    var displayed by remember { mutableStateOf<ClipboardMenuRequest?>(null) }
    val anim = remember { Animatable(0f) }

    LaunchedEffect(request) {
        if (request != null) {
            displayed = request
            anim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 680f)
            )
        } else if (displayed != null) {
            anim.animateTo(0f, tween(durationMillis = 120))
            displayed = null
        }
    }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
    ) {
        val current = displayed
        if (current != null) {
            val clipboardContent = remember(current) {
                clipboardManager.getText()?.text?.trim().orEmpty()
            }
            val canCopy = current.copyText.isNotEmpty()
            val canSelectAll = current.onSelectAll != null
            val canPaste = current.onPaste != null && clipboardContent.isNotEmpty()

            if (!canCopy && !canSelectAll && !canPaste) {
                LaunchedEffect(current) { controller.dismissPopupOnly() }
            } else {
                val anchor = current.anchorBoundsInRoot
                val marginPx = with(density) { 12.dp.toPx() }
                val gapPx = with(density) { 8.dp.toPx() }
                val topSafePx = with(density) { 78.dp.toPx() }

                val showBelow = anchor.top - bubbleSize.height - gapPx < topSafePx
                val rawX = if (anchor.width > with(density) { 210.dp.toPx() }) {
                    anchor.right - bubbleSize.width
                } else {
                    anchor.center.x - bubbleSize.width / 2f
                }
                val maxX = (containerSize.width - bubbleSize.width - marginPx).coerceAtLeast(marginPx)
                val bubbleX = rawX.coerceIn(marginPx, maxX)

                val rawY = if (showBelow) {
                    anchor.bottom + gapPx
                } else {
                    anchor.top - bubbleSize.height - gapPx
                }
                val maxY = (containerSize.height - bubbleSize.height - marginPx).coerceAtLeast(marginPx)
                val bubbleY = rawY.coerceIn(marginPx, maxY)

                val pillShape = RoundedCornerShape(22.dp)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(bubbleX.roundToInt(), bubbleY.roundToInt()) }
                        .onSizeChanged { bubbleSize = it }
                        .onGloballyPositioned { coords ->
                            controller.popupBoundsInRoot = coords.boundsInRoot()
                        }
                        .graphicsLayer {
                            val p = anim.value
                            alpha = if (bubbleSize.width > 0 && bubbleSize.height > 0) p.coerceIn(0f, 1f) else 0f
                            val s = 0.88f + 0.12f * p
                            scaleX = s
                            scaleY = s
                            translationY = (1f - p) * (if (showBelow) -8f else 8f)
                            transformOrigin = TransformOrigin(0.5f, if (showBelow) 0f else 1f)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(
                                elevation = 10.dp,
                                shape = pillShape,
                                ambientColor = Color.Black.copy(alpha = 0.14f),
                                spotColor = Color.Black.copy(alpha = 0.18f)
                            )
                            .clip(pillShape)
                            .background(SurfaceWhite)
                            .border(width = 1.dp, color = TooltipBorder, shape = pillShape)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        var hasPrev = false

                        if (canCopy) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        clipboardManager.setText(AnnotatedString(current.copyText))
                                        controller.dismiss()
                                        controller.showToast("Скопировано")
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = "Копировать",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                )
                            }
                            hasPrev = true
                        }

                        if (canSelectAll) {
                            if (hasPrev) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(18.dp)
                                        .background(DividerLight)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        current.onSelectAll?.invoke()
                                    }
                                    .padding(horizontal = 13.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = "Выбрать всё",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                )
                            }
                            hasPrev = true
                        }

                        if (canPaste) {
                            if (hasPrev) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(18.dp)
                                        .background(DividerLight)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        current.onPaste?.invoke(clipboardContent)
                                        controller.dismiss()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = "Вставить",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AccentGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        // Clean white "Скопировано" confirmation pill
        AnimatedVisibility(
            visible = controller.toastMessage != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 56.dp)
        ) {
            val toastShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 8.dp,
                        shape = toastShape,
                        ambientColor = Color.Black.copy(alpha = 0.14f),
                        spotColor = Color.Black.copy(alpha = 0.18f)
                    )
                    .background(TooltipBg, toastShape)
                    .border(width = 1.dp, color = TooltipBorder, shape = toastShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = controller.toastMessage ?: "",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TooltipText
                )
            }
        }
    }
}
