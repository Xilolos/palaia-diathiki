package gr.bibles.oldtestament

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.ui.components.EditorialLazyScrollbar
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ScrollbarInteractionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setUpVariableHeightList(): Pair<LazyListState, CoroutineScope> {
        lateinit var listState: LazyListState
        lateinit var scope: CoroutineScope

        composeRule.setContent {
            OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
                listState = rememberLazyListState()
                scope = rememberCoroutineScope()
                VariableHeightListWithScrollbar(state = listState)
            }
        }
        composeRule.waitForIdle()
        return listState to scope
    }

    @Composable
    private fun VariableHeightListWithScrollbar(state: LazyListState) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize()
            ) {
                items(60, key = { it }) { idx ->
                    val itemHeight = if (idx % 2 == 0) 36.dp else 210.dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text("Στίχος ${idx + 1}")
                    }
                }
            }
            EditorialLazyScrollbar(
                state = state,
                modifier = Modifier.align(Alignment.CenterEnd),
                topPadding = 8.dp,
                bottomPadding = 8.dp
            )
        }
    }

    @Test
    fun thumbHeightStaysConstantAcrossVariableHeightItems() {
        val (listState, scope) = setUpVariableHeightList()

        val heights = mutableListOf<Float>()
        for (targetIndex in listOf(0, 15, 35, 59)) {
            composeRule.runOnUiThread {
                scope.launch {
                    if (targetIndex == 59) {
                        listState.scrollToItem(59, 100_000)
                    } else {
                        listState.scrollToItem(targetIndex)
                    }
                }
            }
            composeRule.waitForIdle()
            val bounds = composeRule.onNodeWithTag("editorial_scrollbar_thumb").getUnclippedBoundsInRoot()
            heights.add((bounds.bottom - bounds.top).value)
        }

        val baseline = heights.first()
        assertTrue("Expected positive thumb height, got $baseline", baseline > 20f)
        heights.forEachIndexed { idx, h ->
            assertEquals("Thumb height changed at checkpoint $idx: $heights", baseline, h, 0.01f)
        }
    }

    @Test
    fun thumbMovesMonotonicallyDownWhileScrolling() {
        val (listState, scope) = setUpVariableHeightList()

        val tops = mutableListOf<Float>()
        for (targetIndex in listOf(0, 6, 14, 24, 36, 48, 59)) {
            composeRule.runOnUiThread {
                scope.launch {
                    if (targetIndex == 59) {
                        listState.scrollToItem(59, 100_000)
                    } else {
                        listState.scrollToItem(targetIndex)
                    }
                }
            }
            composeRule.waitForIdle()
            val bounds = composeRule.onNodeWithTag("editorial_scrollbar_thumb").getUnclippedBoundsInRoot()
            tops.add(bounds.top.value)
        }

        for (i in 1 until tops.size) {
            assertTrue(
                "Thumb jumped backwards between step ${i - 1} and $i: $tops",
                tops[i] >= tops[i - 1]
            )
        }
        assertTrue("Expected thumb to move downward across list: $tops", tops.last() > tops.first() + 100f)
    }

    @Test
    fun draggingScrollbarThumbScrollsListDownAndBackUp() {
        val (listState, _) = setUpVariableHeightList()

        val thumbStart = composeRule.onNodeWithTag("editorial_scrollbar_thumb").getBoundsInRoot()
        val trackBounds = composeRule.onNodeWithTag("editorial_scrollbar_track").getBoundsInRoot()
        val thumbCenterY = (thumbStart.top.value + thumbStart.bottom.value) / 2f
        val trackHeightPx = (trackBounds.bottom.value - trackBounds.top.value)

        // Drag from thumb near top down to near bottom
        composeRule.onNodeWithTag("editorial_scrollbar_track").performTouchInput {
            val startY = (thumbCenterY - trackBounds.top.value) / trackHeightPx * height
            swipe(
                start = Offset(centerX, startY.coerceIn(10f, height - 10f)),
                end = Offset(centerX, height * 0.94f),
                durationMillis = 320
            )
        }
        composeRule.waitForIdle()

        assertTrue(
            "Expected dragging down to reach lower items, firstVisible=${listState.firstVisibleItemIndex}, canScrollForward=${listState.canScrollForward}",
            listState.firstVisibleItemIndex >= 25 || !listState.canScrollForward
        )

        // Now drag back from bottom thumb position to top
        val thumbAfterDown = composeRule.onNodeWithTag("editorial_scrollbar_thumb").getBoundsInRoot()
        val thumbAfterCenterY = (thumbAfterDown.top.value + thumbAfterDown.bottom.value) / 2f
        composeRule.onNodeWithTag("editorial_scrollbar_track").performTouchInput {
            val startY = (thumbAfterCenterY - trackBounds.top.value) / trackHeightPx * height
            swipe(
                start = Offset(centerX, startY.coerceIn(10f, height - 10f)),
                end = Offset(centerX, height * 0.03f),
                durationMillis = 320
            )
        }
        composeRule.waitForIdle()

        assertTrue(
            "Expected dragging back up to return near top, firstVisible=${listState.firstVisibleItemIndex}",
            listState.firstVisibleItemIndex <= 2
        )
    }
}
