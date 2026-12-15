package gr.bibles.oldtestament.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Triggers [onSwipePrevTab] / [onSwipeNextTab] when the user swipes horizontally past
 * the start/end boundary of a [PagerState]. Reads raw pointer deltas directly so Android 12+
 * stretch overscroll inside [androidx.compose.foundation.pager.HorizontalPager] cannot swallow
 * the gesture.
 */
fun Modifier.boundaryTabSwipe(
    pagerState: PagerState,
    onSwipePrevTab: (() -> Unit)?,
    onSwipeNextTab: (() -> Unit)?
): Modifier = composed {
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val haptics = rememberHaptics()
    val prevCallback by rememberUpdatedState(onSwipePrevTab)
    val nextCallback by rememberUpdatedState(onSwipeNextTab)
    val thresholdPx = with(density) { 56.dp.toPx() }

    pointerInput(pagerState, thresholdPx, touchSlop) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            val lastPage = (pagerState.pageCount - 1).coerceAtLeast(0)
            val isSettled = abs(pagerState.currentPageOffsetFraction) < 0.03f
            val startedAtFirst = prevCallback != null && isSettled && pagerState.settledPage == 0
            val startedAtLast = nextCallback != null && isSettled && pagerState.settledPage == lastPage
            if (!startedAtFirst && !startedAtLast) return@awaitEachGesture

            val startPage = pagerState.settledPage
            var activePointerId = down.id
            var totalDx = 0f
            var totalDy = 0f

            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Final)
                if (event.changes.count { it.pressed } > 1) break
                val change = event.changes.firstOrNull { it.id == activePointerId }
                    ?: event.changes.firstOrNull()
                if (change == null || !change.pressed) break
                activePointerId = change.id

                val delta = change.position - change.previousPosition
                totalDx += delta.x
                totalDy += delta.y

                if (pagerState.settledPage != startPage || abs(pagerState.currentPageOffsetFraction) > 0.04f) {
                    break
                }
                if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.15f) {
                    break
                }

                val horizontalDominates = abs(totalDx) > abs(totalDy) * 1.4f
                if (horizontalDominates && startedAtFirst && totalDx >= thresholdPx) {
                    haptics.tick()
                    prevCallback?.invoke()
                    break
                }
                if (horizontalDominates && startedAtLast && totalDx <= -thresholdPx) {
                    haptics.tick()
                    nextCallback?.invoke()
                    break
                }
            }
        }
    }
}
