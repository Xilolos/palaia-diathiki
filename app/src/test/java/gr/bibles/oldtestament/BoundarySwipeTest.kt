package gr.bibles.oldtestament

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import gr.bibles.oldtestament.ui.components.LocalOuterTabPagerState
import gr.bibles.oldtestament.ui.components.NestedInnerPager
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class BoundarySwipeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalFoundationApi::class)
    private fun setUpNestedPagers(initialInnerPage: Int): Pair<PagerState, PagerState> {
        lateinit var outerState: PagerState
        lateinit var innerState: PagerState

        composeRule.setContent {
            outerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
            innerState = rememberPagerState(initialPage = initialInnerPage, pageCount = { 3 })

            CompositionLocalProvider(LocalOuterTabPagerState provides outerState) {
                HorizontalPager(
                    state = outerState,
                    beyondViewportPageCount = 1,
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = outerState,
                        snapPositionalThreshold = 0.25f
                    ),
                    modifier = Modifier.fillMaxSize()
                ) { outerPage ->
                    if (outerPage == 1) {
                        NestedInnerPager(
                            state = innerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("innerPager")
                        ) { innerPage ->
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Outer $outerPage / Inner $innerPage")
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Outer $outerPage")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        return outerState to innerState
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun atInnerStart_swipeRight_movesOuterToPreviousTab() {
        val (outerState, innerState) = setUpNestedPagers(initialInnerPage = 0)

        composeRule.onNodeWithTag("innerPager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        assertEquals(0, outerState.currentPage)
        assertEquals(0, innerState.currentPage)
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun atInnerEnd_swipeLeft_movesOuterToNextTab() {
        val (outerState, innerState) = setUpNestedPagers(initialInnerPage = 2)

        composeRule.onNodeWithTag("innerPager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertEquals(2, outerState.currentPage)
        assertEquals(2, innerState.currentPage)
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun atInnerStart_lightThumbFlickRight_movesOuterToPreviousTab() {
        val (outerState, innerState) = setUpNestedPagers(initialInnerPage = 0)

        composeRule.onNodeWithTag("innerPager").performTouchInput {
            swipe(
                start = Offset(width * 0.40f, centerY),
                end = Offset(width * 0.52f, centerY),
                durationMillis = 80
            )
        }
        composeRule.waitForIdle()

        assertEquals(0, outerState.currentPage)
        assertEquals(0, innerState.currentPage)
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun atInnerEnd_lightThumbFlickLeft_movesOuterToNextTab() {
        val (outerState, innerState) = setUpNestedPagers(initialInnerPage = 2)

        composeRule.onNodeWithTag("innerPager").performTouchInput {
            swipe(
                start = Offset(width * 0.60f, centerY),
                end = Offset(width * 0.48f, centerY),
                durationMillis = 80
            )
        }
        composeRule.waitForIdle()

        assertEquals(2, outerState.currentPage)
        assertEquals(2, innerState.currentPage)
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun inMiddleOfInner_swipeRight_movesInnerWithoutOvershootingOuter() {
        val (outerState, innerState) = setUpNestedPagers(initialInnerPage = 1)

        composeRule.onNodeWithTag("innerPager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        assertEquals(1, outerState.currentPage)
        assertEquals(0, innerState.currentPage)
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun verticalSwipe_doesNotTriggerOuterTabChange() {
        val (outerState, innerState) = setUpNestedPagers(initialInnerPage = 0)

        composeRule.onNodeWithTag("innerPager").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("innerPager").performTouchInput { swipeDown() }
        composeRule.waitForIdle()

        assertEquals(1, outerState.currentPage)
        assertEquals(0, innerState.currentPage)
    }
}
