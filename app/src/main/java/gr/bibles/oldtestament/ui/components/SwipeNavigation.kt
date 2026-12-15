package gr.bibles.oldtestament.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

private class InnerBoundarySwipeState(private val pagerState: PagerState) {
    var gestureActive = false
    var allowPrev = false
    var allowNext = false
    var totalConsumedX = 0f
    var handedOffToOuter = false

    fun reset() {
        gestureActive = false
        allowPrev = false
        allowNext = false
        totalConsumedX = 0f
        handedOffToOuter = false
    }

    fun onPreScrollUserInput() {
        if (!gestureActive) {
            gestureActive = true
            totalConsumedX = 0f
            handedOffToOuter = false
            val lastPage = (pagerState.pageCount - 1).coerceAtLeast(0)
            val nearRest = abs(pagerState.currentPageOffsetFraction) < 0.08f
            allowPrev = nearRest && pagerState.currentPage == 0
            allowNext = nearRest && pagerState.currentPage == lastPage
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private class BoundaryPassthroughFlingBehavior(
    private val pagerState: PagerState,
    private val swipeState: InnerBoundarySwipeState,
    private val delegate: TargetedFlingBehavior
) : TargetedFlingBehavior {
    override suspend fun ScrollScope.performFling(
        initialVelocity: Float,
        onRemainingScrollOffsetUpdate: (Float) -> Unit
    ): Float {
        // Note: fling velocity sign follows drag/content direction (negative = drag right -> prev page)
        val atLeftEdgeFlingRight = initialVelocity < 0f && !pagerState.canScrollBackward && swipeState.allowPrev
        val atRightEdgeFlingLeft = initialVelocity > 0f && !pagerState.canScrollForward && swipeState.allowNext
        if (swipeState.handedOffToOuter || atLeftEdgeFlingRight || atRightEdgeFlingLeft) {
            return initialVelocity
        }
        return with(delegate) {
            performFling(initialVelocity, onRemainingScrollOffsetUpdate)
        }
    }
}

/**
 * Wraps an inner [HorizontalPager] with overscroll disabled and boundary fling velocity passthrough
 * so short flicks or drags at page 0 (rightward) or the last page (leftward) switch outer tabs
 * smoothly with natural momentum, while still preventing accidental overshoot from inner pages.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NestedInnerPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    beyondViewportPageCount: Int = 0,
    pageContent: @Composable PagerScope.(page: Int) -> Unit
) {
    val swipeState = remember(state) { InnerBoundarySwipeState(state) }
    val defaultFling = PagerDefaults.flingBehavior(state = state)
    val flingBehavior = remember(state, defaultFling) {
        BoundaryPassthroughFlingBehavior(state, swipeState, defaultFling)
    }
    val guard = remember(swipeState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    swipeState.onPreScrollUserInput()
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero

                swipeState.totalConsumedX += consumed.x
                if (!swipeState.handedOffToOuter && abs(swipeState.totalConsumedX) > 48f) {
                    swipeState.allowPrev = false
                    swipeState.allowNext = false
                }

                val passingPrev = available.x > 0f && swipeState.allowPrev
                val passingNext = available.x < 0f && swipeState.allowNext
                if (passingPrev || passingNext) {
                    swipeState.handedOffToOuter = true
                    return Offset.Zero
                }

                if ((available.x > 0f && !swipeState.allowPrev) || (available.x < 0f && !swipeState.allowNext)) {
                    return Offset(available.x, 0f)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val absorb = if (swipeState.handedOffToOuter) {
                    Velocity.Zero
                } else if ((available.x > 0f && !swipeState.allowPrev) || (available.x < 0f && !swipeState.allowNext)) {
                    Velocity(available.x, 0f)
                } else {
                    Velocity.Zero
                }
                swipeState.reset()
                return absorb
            }
        }
    }

    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        HorizontalPager(
            state = state,
            beyondViewportPageCount = beyondViewportPageCount,
            flingBehavior = flingBehavior,
            modifier = modifier.nestedScroll(guard),
            pageContent = pageContent
        )
    }
}
