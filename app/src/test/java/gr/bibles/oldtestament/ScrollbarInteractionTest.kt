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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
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

    private fun setUpList(
        itemCount: Int = 60,
        heightForIndex: (Int) -> Dp = { idx -> if (idx % 2 == 0) 36.dp else 210.dp }
    ): Triple<LazyListState, CoroutineScope, Float> {
        lateinit var listState: LazyListState
        lateinit var scope: CoroutineScope
        var densityPxPerDp = 1f

        composeRule.setContent {
            densityPxPerDp = LocalDensity.current.density
            OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
                listState = rememberLazyListState()
                scope = rememberCoroutineScope()
                VariableHeightListWithScrollbar(
                    state = listState,
                    itemCount = itemCount,
                    heightForIndex = heightForIndex
                )
            }
        }
        composeRule.waitForIdle()
        return Triple(listState, scope, densityPxPerDp)
    }

    @Composable
    private fun VariableHeightListWithScrollbar(
        state: LazyListState,
        itemCount: Int,
        heightForIndex: (Int) -> Dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize()
            ) {
                items(itemCount, key = { it }) { idx ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heightForIndex(idx))
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text("Στίχος ${idx + 1}")
                    }
                }
            }
            EditorialLazyScrollbar(
                state = state,
                contentKey = itemCount,
                modifier = Modifier.align(Alignment.CenterEnd),
                topPadding = 8.dp,
                bottomPadding = 8.dp
            )
        }
    }

    @Test
    fun thumbHeightStaysConstantAcrossVariableHeightItems() {
        val (listState, scope, _) = setUpList()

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
    fun thumbMovesProportionallyToPixelLengthNotVerseCount() {
        // First 10 items: 300dp each (3000dp total). Remaining 50 items: 30dp each (1500dp total).
        // Total height = 4500dp on 915dp screen -> max scroll = ~3585dp.
        // At item 10, scrolled = 3000dp (~84% of true maxScroll, or ~67% of total), even though index 10/60 is only 16.7%!
        val (listState, scope, _) = setUpList(itemCount = 60) { idx ->
            if (idx < 10) 300.dp else 30.dp
        }

        val trackBounds = composeRule.onNodeWithTag("editorial_scrollbar_track").getUnclippedBoundsInRoot()
        val thumbStart = composeRule.onNodeWithTag("editorial_scrollbar_thumb").getUnclippedBoundsInRoot()
        val thumbHeightDp = (thumbStart.bottom - thumbStart.top).value
        val maxOffsetDp = (trackBounds.bottom - trackBounds.top).value - thumbHeightDp

        composeRule.runOnUiThread {
            scope.launch { listState.scrollToItem(10) }
        }
        composeRule.waitForIdle()

        val thumbAt10 = composeRule.onNodeWithTag("editorial_scrollbar_thumb").getUnclippedBoundsInRoot()
        val progressAt10 = (thumbAt10.top.value - trackBounds.top.value) / maxOffsetDp
        assertTrue(
            "Expected pixel-length progress at item 10/60 to be > 0.50 (was $progressAt10)",
            progressAt10 > 0.50f
        )
    }

    @Test
    fun touchingEmptyTrackDoesNotScrollOrGrabThumb() {
        val (listState, _, _) = setUpList()

        // Swipe on the bottom empty part of the track (y = 82%..95%), far below the thumb at top
        composeRule.onNodeWithTag("editorial_scrollbar_track").performTouchInput {
            swipe(
                start = Offset(centerX, height * 0.82f),
                end = Offset(centerX, height * 0.95f),
                durationMillis = 200
            )
        }
        composeRule.waitForIdle()

        assertEquals(
            "Empty track swipe should not scroll list",
            0,
            listState.firstVisibleItemIndex
        )
    }

    @Test
    fun draggingScrollbarThumbScrollsListDownAndBackUp() {
        val (listState, _, density) = setUpList()

        val trackBounds = composeRule.onNodeWithTag("editorial_scrollbar_track").getUnclippedBoundsInRoot()
        val thumbBounds = composeRule.onNodeWithTag("editorial_scrollbar_thumb").getUnclippedBoundsInRoot()
        val hitBounds = composeRule.onNodeWithTag("editorial_scrollbar_thumb_hitbox").getUnclippedBoundsInRoot()

        val travelDp = (trackBounds.bottom.value - thumbBounds.bottom.value).coerceAtLeast(100f)
        val travelPx = travelDp * density

        // Drag directly on the thumb hitbox down to the bottom of the track
        composeRule.onNodeWithTag("editorial_scrollbar_thumb_hitbox").performTouchInput {
            swipe(
                start = Offset(centerX, centerY),
                end = Offset(centerX, centerY + travelPx),
                durationMillis = 360
            )
        }
        composeRule.waitForIdle()

        assertTrue(
            "Expected dragging thumb down to scroll to bottom, firstVisible=${listState.firstVisibleItemIndex}, canScrollForward=${listState.canScrollForward}",
            listState.firstVisibleItemIndex >= 25 || !listState.canScrollForward
        )

        // Drag directly on the thumb hitbox at the bottom back up to the top
        val hitBottom = composeRule.onNodeWithTag("editorial_scrollbar_thumb_hitbox").getUnclippedBoundsInRoot()
        val returnTravelPx = (hitBottom.top.value - hitBounds.top.value).coerceAtLeast(travelDp) * density
        composeRule.onNodeWithTag("editorial_scrollbar_thumb_hitbox").performTouchInput {
            swipe(
                start = Offset(centerX, centerY),
                end = Offset(centerX, centerY - returnTravelPx),
                durationMillis = 360
            )
        }
        composeRule.waitForIdle()

        assertTrue(
            "Expected dragging thumb back up to return near top, firstVisible=${listState.firstVisibleItemIndex}",
            listState.firstVisibleItemIndex <= 2
        )
    }
}
