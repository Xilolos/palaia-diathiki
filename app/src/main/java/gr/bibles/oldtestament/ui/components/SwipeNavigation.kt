package gr.bibles.oldtestament.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

val LocalOuterTabPagerState = compositionLocalOf<PagerState?> { null }

private class InnerBoundarySwipeState(private val pagerState: PagerState) {
    var gestureActive = false
    var allowPrev = false
    var allowNext = false
    var totalConsumedX = 0f
    var handedOffToOuter = false
    var outerStartPage = -1

    fun reset() {
        gestureActive = false
        allowPrev = false
        allowNext = false
        totalConsumedX = 0f
        handedOffToOuter = false
        outerStartPage = -1
    }

    fun onPreScrollUserInput(outerPagerState: PagerState?) {
        if (!gestureActive) {
            gestureActive = true
            totalConsumedX = 0f
            handedOffToOuter = false
            outerStartPage = outerPagerState?.currentPage ?: -1
            val lastPage = (pagerState.pageCount - 1).coerceAtLeast(0)
            val nearRest = abs(pagerState.currentPageOffsetFraction) < 0.08f
            allowPrev = nearRest &&
                pagerState.currentPage == 0 &&
                (outerPagerState == null || outerStartPage > 0)
            allowNext = nearRest &&
                pagerState.currentPage == lastPage &&
                (outerPagerState == null || outerStartPage < outerPagerState.pageCount - 1)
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
        // In ScrollScope.performFling, velocity is negated vs pointer direction (negative = drag right).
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
 * Wraps an inner [HorizontalPager] with overscroll disabled and eager boundary fling handling
 * so short flicks or drags at page 0 (rightward) or the last page (leftward) switch outer tabs
 * just as effortlessly as swiping between inner sub-tabs, while preventing overshoot from inner pages.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NestedInnerPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    beyondViewportPageCount: Int = 0,
    pageContent: @Composable PagerScope.(page: Int) -> Unit
) {
    val outerPagerState = LocalOuterTabPagerState.current
    val minFlingPxPerSec = with(LocalDensity.current) { 280.dp.toPx() }
    val swipeState = remember(state) { InnerBoundarySwipeState(state) }
    val defaultFling = PagerDefaults.flingBehavior(state = state)
    val flingBehavior = remember(state, defaultFling) {
        BoundaryPassthroughFlingBehavior(state, swipeState, defaultFling)
    }
    val guard = remember(swipeState, outerPagerState, minFlingPxPerSec) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    swipeState.onPreScrollUserInput(outerPagerState)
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

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (outerPagerState != null && swipeState.outerStartPage >= 0) {
                    val startPage = swipeState.outerStartPage
                    val outerDeltaPages = (outerPagerState.currentPage - startPage) +
                        outerPagerState.currentPageOffsetFraction
                    val handlingPrev = swipeState.allowPrev &&
                        (swipeState.handedOffToOuter || available.x > minFlingPxPerSec)
                    val handlingNext = swipeState.allowNext &&
                        (swipeState.handedOffToOuter || available.x < -minFlingPxPerSec)

                    if (handlingPrev) {
                        val commit = available.x > minFlingPxPerSec ||
                            (available.x >= -minFlingPxPerSec && outerDeltaPages < -0.18f)
                        val target = if (commit) (startPage - 1).coerceAtLeast(0) else startPage
                        swipeState.reset()
                        outerPagerState.animateScrollToPage(
                            page = target,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        return Velocity(available.x, 0f)
                    }
                    if (handlingNext) {
                        val commit = available.x < -minFlingPxPerSec ||
                            (available.x <= minFlingPxPerSec && outerDeltaPages > 0.18f)
                        val target = if (commit) {
                            (startPage + 1).coerceAtMost(outerPagerState.pageCount - 1)
                        } else {
                            startPage
                        }
                        swipeState.reset()
                        outerPagerState.animateScrollToPage(
                            page = target,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        return Velocity(available.x, 0f)
                    }
                }
                return Velocity.Zero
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
