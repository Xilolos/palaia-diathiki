package gr.bibles.oldtestament.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Minimal editorial right-edge scrollbar for LazyColumn with direct vertical thumb dragging.
 * Always remains subtly visible when content overflows so the user can spot and grab it cleanly,
 * while never intercepting horizontal pager or back-edge swipes.
 */
@Composable
fun EditorialLazyScrollbar(
    state: LazyListState,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp
) {
    val canScroll by remember(state) {
        derivedStateOf {
            state.layoutInfo.totalItemsCount > 0 &&
                (state.canScrollForward || state.canScrollBackward)
        }
    }
    if (!canScroll) return

    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var dragTouchOffsetPx by remember { mutableFloatStateOf(0f) }
    var recentlyActive by remember { mutableStateOf(false) }

    LaunchedEffect(state.isScrollInProgress, isDragging) {
        if (state.isScrollInProgress || isDragging) {
            recentlyActive = true
        } else {
            delay(1200)
            recentlyActive = false
        }
    }

    val targetAlpha = when {
        isDragging -> 1f
        recentlyActive -> 0.68f
        else -> 0.32f
    }
    val thumbAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (isDragging || recentlyActive) 120 else 360),
        label = "scrollbarAlpha"
    )
    val thumbWidth by animateDpAsState(
        targetValue = when {
            isDragging -> 6.dp
            recentlyActive -> 4.5.dp
            else -> 3.5.dp
        },
        animationSpec = tween(durationMillis = 140),
        label = "scrollbarWidth"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (isDragging) palette.accent else palette.secondaryInk,
        animationSpec = tween(durationMillis = 140),
        label = "scrollbarColor"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = topPadding, bottom = bottomPadding)
            .width(28.dp)
    ) {
        val trackHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val layoutInfo = state.layoutInfo
        val totalItems = layoutInfo.totalItemsCount.coerceAtLeast(1)
        val visibleItems = layoutInfo.visibleItemsInfo
        val visibleCount = visibleItems.size.coerceAtLeast(1)

        val avgItemHeightPx = if (visibleItems.isNotEmpty()) {
            visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
        } else {
            48f
        }.coerceAtLeast(1f)

        val minThumbPx = with(density) { 44.dp.toPx() }
        val maxThumbPx = (trackHeightPx * 0.45f).coerceAtLeast(minThumbPx)
        val proportionalThumbPx = trackHeightPx * (visibleCount.toFloat() / totalItems.toFloat())
        val thumbHeightPx = proportionalThumbPx.coerceIn(minThumbPx, maxThumbPx)
        val thumbHeightDp = with(density) { thumbHeightPx.toDp() }
        val maxThumbOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)

        val scrollProgress = remember(
            state.firstVisibleItemIndex,
            state.firstVisibleItemScrollOffset,
            state.canScrollBackward,
            state.canScrollForward,
            totalItems,
            avgItemHeightPx,
            layoutInfo.viewportStartOffset,
            layoutInfo.viewportEndOffset
        ) {
            when {
                !state.canScrollBackward -> 0f
                !state.canScrollForward -> 1f
                else -> {
                    val viewportHeightPx = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                        .toFloat()
                        .coerceAtLeast(1f)
                    val estimatedContentPx = (totalItems * avgItemHeightPx).coerceAtLeast(viewportHeightPx + 1f)
                    val maxScrollPx = (estimatedContentPx - viewportHeightPx).coerceAtLeast(1f)
                    val currentScrollPx = state.firstVisibleItemIndex * avgItemHeightPx +
                        state.firstVisibleItemScrollOffset
                    (currentScrollPx / maxScrollPx).coerceIn(0f, 1f)
                }
            }
        }

        val effectiveProgress = if (isDragging) dragFraction else scrollProgress
        val thumbOffsetPx = (effectiveProgress * maxThumbOffsetPx).coerceIn(0f, maxThumbOffsetPx)

        val grabSlopPx = with(density) { 16.dp.toPx() }

        Box(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .pointerInput(state, totalItems, maxThumbOffsetPx, thumbHeightPx) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            haptics.tick()
                            val currentTop = scrollProgress * maxThumbOffsetPx
                            val inThumb = startOffset.y in (currentTop - grabSlopPx)..(currentTop + thumbHeightPx + grabSlopPx)
                            dragTouchOffsetPx = if (inThumb) {
                                (startOffset.y - currentTop).coerceIn(0f, thumbHeightPx)
                            } else {
                                thumbHeightPx / 2f
                            }
                            val targetTop = (startOffset.y - dragTouchOffsetPx).coerceIn(0f, maxThumbOffsetPx)
                            val f = (targetTop / maxThumbOffsetPx).coerceIn(0f, 1f)
                            dragFraction = f
                            if (!inThumb) {
                                scope.launch {
                                    scrollLazyListToFraction(state, f)
                                }
                            }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val targetTop = (change.position.y - dragTouchOffsetPx).coerceIn(0f, maxThumbOffsetPx)
                            val f = (targetTop / maxThumbOffsetPx).coerceIn(0f, 1f)
                            dragFraction = f
                            scope.launch {
                                scrollLazyListToFraction(state, f)
                            }
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 3.dp)
                    .offset { IntOffset(x = 0, y = thumbOffsetPx.roundToInt()) }
                    .width(thumbWidth)
                    .height(thumbHeightDp)
                    .alpha(thumbAlpha)
                    .clip(RoundedCornerShape(50))
                    .background(thumbColor)
            )
        }
    }
}

private suspend fun scrollLazyListToFraction(
    state: LazyListState,
    fraction: Float
) {
    val layoutInfo = state.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    if (totalItems <= 0) return

    val visibleItems = layoutInfo.visibleItemsInfo
    val avgItemHeight = if (visibleItems.isNotEmpty()) {
        visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
    } else {
        48f
    }.coerceAtLeast(1f)

    val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
        .toFloat()
        .coerceAtLeast(1f)
    val maxScrollPx = (totalItems * avgItemHeight - viewportHeight).coerceAtLeast(0f)
    val targetScrollPx = fraction.coerceIn(0f, 1f) * maxScrollPx

    val targetIndex = (targetScrollPx / avgItemHeight).toInt().coerceIn(0, totalItems - 1)
    val remainderOffset = (targetScrollPx - targetIndex * avgItemHeight).roundToInt().coerceAtLeast(0)
    state.scrollToItem(index = targetIndex, scrollOffset = remainderOffset)
}
