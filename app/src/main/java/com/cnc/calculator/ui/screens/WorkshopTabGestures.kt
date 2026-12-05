package com.cnc.calculator.ui.screens

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

internal val workshopSwipeSlop = 16.dp

internal fun isWorkshopHorizontalSwipe(deltaX: Float, deltaY: Float): Boolean =
    abs(deltaX) > 1.6f * abs(deltaY)

internal fun Modifier.workshopTabSwipe(
    enabled: Boolean,
    pagerState: PagerState,
    pageDirection: Float,
    flingBehavior: FlingBehavior,
    isInReferenceTabStrip: (Offset) -> Boolean,
    scope: CoroutineScope
): Modifier = pointerInput(enabled, pagerState, pageDirection, flingBehavior, isInReferenceTabStrip, scope) {
    if (!enabled) return@pointerInput
    val touchSlop = maxOf(viewConfiguration.touchSlop, workshopSwipeSlop.toPx())
    val maxVelocity = viewConfiguration.maximumFlingVelocity
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.isConsumed || isInReferenceTabStrip(down.position)) return@awaitEachGesture
        val tracker = VelocityTracker()
        tracker.addPointerInputChange(down)

        // Decide before a list that's still flinging can claim a new horizontal gesture.
        val startDelta: Float
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if (!change.pressed || change.isConsumed || event.changes.count { it.pressed } > 1) {
                return@awaitEachGesture
            }
            val delta = change.position - down.position
            tracker.addPointerInputChange(change)
            if (maxOf(abs(delta.x), abs(delta.y)) <= touchSlop) continue
            if (!isWorkshopHorizontalSwipe(delta.x, delta.y)) return@awaitEachGesture
            change.consume()
            startDelta = delta.x
            break
        }

        // Use the pager's scroll and snap behavior after locking the gesture horizontally.
        val deltas = Channel<Float>(Channel.UNLIMITED)
        var releaseVelocity = 0f
        scope.launch {
            pagerState.scroll(MutatePriority.UserInput) {
                for (delta in deltas) scrollBy(delta)
                with(flingBehavior) { performFling(releaseVelocity) }
            }
        }
        try {
            deltas.trySend(-(startDelta - touchSlop * startDelta.sign) * pageDirection)
            var lastX = down.position.x + startDelta
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed || event.changes.count { it.pressed } > 1) break
                tracker.addPointerInputChange(change)
                change.consume()
                deltas.trySend((lastX - change.position.x) * pageDirection)
                lastX = change.position.x
                if (!change.pressed) {
                    releaseVelocity = -tracker.calculateVelocity(Velocity(maxVelocity, maxVelocity)).x * pageDirection
                    break
                }
            }
        } finally {
            deltas.close()
        }
    }
}
