package gr.bibles.oldtestament.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.pager.HorizontalPager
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

/**
 * Wraps an inner [HorizontalPager] with overscroll disabled at boundaries so starting a drag
 * at page 0 (rightward) or the last page (leftward) smoothly drags the outer main-tab pager
 * 1:1 with the finger, while preventing accidental overshoot when swiping from an inner page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NestedInnerPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    beyondViewportPageCount: Int = 0,
    pageContent: @Composable PagerScope.(page: Int) -> Unit
) {
    val guard = rememberInnerPagerOvershootGuard(state)
    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        HorizontalPager(
            state = state,
            beyondViewportPageCount = beyondViewportPageCount,
            modifier = modifier.nestedScroll(guard),
            pageContent = pageContent
        )
    }
}

@Composable
fun rememberInnerPagerOvershootGuard(pagerState: PagerState): NestedScrollConnection {
    return remember(pagerState) {
        object : NestedScrollConnection {
            private var gestureActive = false
            private var allowPrev = false
            private var allowNext = false
            private var totalConsumedX = 0f

            private fun reset() {
                gestureActive = false
                allowPrev = false
                allowNext = false
                totalConsumedX = 0f
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !gestureActive) {
                    gestureActive = true
                    totalConsumedX = 0f
                    val lastPage = (pagerState.pageCount - 1).coerceAtLeast(0)
                    val isSettled = abs(pagerState.currentPageOffsetFraction) < 0.03f
                    allowPrev = isSettled && pagerState.settledPage == 0
                    allowNext = isSettled && pagerState.settledPage == lastPage
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero

                totalConsumedX += consumed.x
                if (abs(totalConsumedX) > 24f) {
                    allowPrev = false
                    allowNext = false
                }

                if ((available.x > 0f && !allowPrev) || (available.x < 0f && !allowNext)) {
                    return Offset(available.x, 0f)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val absorb = if ((available.x > 0f && !allowPrev) || (available.x < 0f && !allowNext)) {
                    Velocity(available.x, 0f)
                } else {
                    Velocity.Zero
                }
                reset()
                return absorb
            }
        }
    }
}
