package gr.bibles.oldtestament

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import gr.bibles.oldtestament.ui.components.boundaryTabSwipe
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

    @Test
    fun swipeRightAtFirstPage_triggersPrevTab() {
        var prevCount = 0
        var nextCount = 0

        composeRule.setContent {
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("pager")
                    .boundaryTabSwipe(
                        pagerState = pagerState,
                        onSwipePrevTab = { prevCount++ },
                        onSwipeNextTab = { nextCount++ }
                    )
            ) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Page $page")
                }
            }
        }

        composeRule.onNodeWithTag("pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        assertEquals(1, prevCount)
        assertEquals(0, nextCount)
    }

    @Test
    fun swipeLeftAtLastPage_triggersNextTab() {
        var prevCount = 0
        var nextCount = 0

        composeRule.setContent {
            val pagerState = rememberPagerState(initialPage = 2, pageCount = { 3 })
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("pager")
                    .boundaryTabSwipe(
                        pagerState = pagerState,
                        onSwipePrevTab = { prevCount++ },
                        onSwipeNextTab = { nextCount++ }
                    )
            ) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Page $page")
                }
            }
        }

        composeRule.onNodeWithTag("pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertEquals(0, prevCount)
        assertEquals(1, nextCount)
    }

    @Test
    fun swipeRightFromSecondPageToFirst_doesNotOvershootToPrevTab() {
        var prevCount = 0
        var nextCount = 0

        composeRule.setContent {
            val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("pager")
                    .boundaryTabSwipe(
                        pagerState = pagerState,
                        onSwipePrevTab = { prevCount++ },
                        onSwipeNextTab = { nextCount++ }
                    )
            ) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Page $page")
                }
            }
        }

        composeRule.onNodeWithTag("pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        assertEquals(0, prevCount)
        assertEquals(0, nextCount)
    }

    @Test
    fun verticalSwipeAtFirstPage_doesNotTriggerPrevTab() {
        var prevCount = 0
        var nextCount = 0

        composeRule.setContent {
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("pager")
                    .boundaryTabSwipe(
                        pagerState = pagerState,
                        onSwipePrevTab = { prevCount++ },
                        onSwipeNextTab = { nextCount++ }
                    )
            ) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Page $page")
                }
            }
        }

        composeRule.onNodeWithTag("pager").performTouchInput { swipeUp() }
        composeRule.onNodeWithTag("pager").performTouchInput { swipeDown() }
        composeRule.waitForIdle()

        assertEquals(0, prevCount)
        assertEquals(0, nextCount)
    }
}
