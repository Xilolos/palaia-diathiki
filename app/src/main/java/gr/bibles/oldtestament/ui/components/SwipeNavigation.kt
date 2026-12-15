package gr.bibles.oldtestament.ui.components

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Triggers [onSwipePrevTab] / [onSwipeNextTab] when the user drags or flicks past
 * the start/end boundary of a [PagerState] without leaving or overshooting from an inner swipe.
 */
@Composable
fun rememberBoundarySwipeConnection(
    pagerState: PagerState,
    onSwipePrevTab: (() -> Unit)?,
    onSwipeNextTab: (() -> Unit)?
): NestedScrollConnection {
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val prevCallback by rememberUpdatedState(onSwipePrevTab)
    val nextCallback by rememberUpdatedState(onSwipeNextTab)

    val thresholdPx = with(density) { 72.dp.toPx() }
    val flickThresholdPx = thresholdPx * 0.45f

    return remember(pagerState, thresholdPx, haptics) {
        object : NestedScrollConnection {
            private var gestureActive = false
            private var armedAtStart = false
            private var armedAtEnd = false
            private var accumulatedX = 0f
            private var triggered = false

            private fun reset() {
                gestureActive = false
                armedAtStart = false
                armedAtEnd = false
                accumulatedX = 0f
                triggered = false
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !gestureActive) {
                    gestureActive = true
                    triggered = false
                    accumulatedX = 0f
                    val lastPage = (pagerState.pageCount - 1).coerceAtLeast(0)
                    val isSettled = abs(pagerState.currentPageOffsetFraction) < 0.02f
                    armedAtStart = prevCallback != null && isSettled && pagerState.settledPage == 0
                    armedAtEnd = nextCallback != null && isSettled && pagerState.settledPage == lastPage
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero

                if (abs(consumed.x) > 1f) {
                    armedAtStart = false
                    armedAtEnd = false
                    accumulatedX = 0f
                    return Offset.Zero
                }

                if (!triggered) {
                    if (armedAtStart && available.x > 0f) {
                        accumulatedX += available.x
                        if (accumulatedX >= thresholdPx) {
                            triggered = true
                            haptics.tick()
                            prevCallback?.invoke()
                        }
                    } else if (armedAtEnd && available.x < 0f) {
                        accumulatedX += available.x
                        if (accumulatedX <= -thresholdPx) {
                            triggered = true
                            haptics.tick()
                            nextCallback?.invoke()
                        }
                    } else {
                        accumulatedX = 0f
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!triggered) {
                    if (armedAtStart && accumulatedX >= flickThresholdPx && available.x > 300f) {
                        triggered = true
                        haptics.tick()
                        prevCallback?.invoke()
                    } else if (armedAtEnd && accumulatedX <= -flickThresholdPx && available.x < -300f) {
                        triggered = true
                        haptics.tick()
                        nextCallback?.invoke()
                    }
                }
                reset()
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                reset()
                return Velocity.Zero
            }
        }
    }
}
