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
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Minimal editorial right-edge scrollbar for LazyColumn with constant thumb height,
 * strictly monotonic progress tracking, Android system-gesture exclusion over the thumb,
 * and lag-free vertical drag scrubbing.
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

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var dragTouchOffsetPx by remember { mutableFloatStateOf(0f) }
    var dragScrollableSpan by remember { mutableFloatStateOf(1f) }
    var recentlyActive by remember { mutableStateOf(false) }
    val dragTargets = remember { Channel<Float>(Channel.CONFLATED) }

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
        recentlyActive -> 0.72f
        else -> 0.42f
    }
    val thumbAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (isDragging || recentlyActive) 120 else 360),
        label = "scrollbarAlpha"
    )
    val thumbWidth by animateDpAsState(
        targetValue = when {
            isDragging -> 8.dp
            recentlyActive -> 5.dp
            else -> 4.dp
        },
        animationSpec = tween(durationMillis = 140),
        label = "scrollbarWidth"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (isDragging) palette.accent else palette.secondaryInk,
        animationSpec = tween(durationMillis = 140),
        label = "scrollbarColor"
    )

    val scrollProgress by remember(state) {
        derivedStateOf {
            val layoutInfo = state.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val visibleItems = layoutInfo.visibleItemsInfo
            when {
                totalItems <= 0 || visibleItems.isEmpty() -> 0f
                !state.canScrollBackward -> 0f
                !state.canScrollForward -> 1f
                else -> {
                    val first = visibleItems.first()
                    val last = visibleItems.last()
                    val firstItemFraction =
                        (state.firstVisibleItemScrollOffset.toFloat() / first.size.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                    val itemsAbove = (first.index + firstItemFraction).coerceAtLeast(0f)
                    val viewportBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
                    val lastVisibleFraction =
                        ((viewportBottom - last.offset).toFloat() / last.size.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                    val itemsBelow =
                        (totalItems.toFloat() - (last.index + lastVisibleFraction)).coerceAtLeast(0f)
                    val denom = itemsAbove + itemsBelow
                    if (denom <= 0.001f) 0f else (itemsAbove / denom).coerceIn(0f, 1f)
                }
            }
        }
    }

    LaunchedEffect(state) {
        for (f in dragTargets) {
            val layoutInfo = state.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems <= 0) continue
            when {
                f <= 0.002f -> state.scrollToItem(0, 0)
                f >= 0.995f -> state.scrollToItem((totalItems - 1).coerceAtLeast(0), 100_000)
                else -> {
                    val exactItem = (f * dragScrollableSpan).coerceIn(0f, (totalItems - 1).toFloat())
                    val targetIdx = exactItem.toInt().coerceIn(0, totalItems - 1)
                    val visibleItems = layoutInfo.visibleItemsInfo
                    val itemHeightEstimate = visibleItems.firstOrNull { it.index == targetIdx }?.size
                        ?: visibleItems.takeIf { it.isNotEmpty() }?.let { list ->
                            list.sumOf { it.size } / list.size
                        }
                        ?: 48
                    val offset = ((exactItem - targetIdx) * itemHeightEstimate.coerceAtLeast(1))
                        .roundToInt()
                        .coerceAtLeast(0)
                    state.scrollToItem(index = targetIdx, scrollOffset = offset)
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = topPadding, bottom = bottomPadding)
            .width(36.dp)
    ) {
        val totalItems = state.layoutInfo.totalItemsCount.coerceAtLeast(1)
        val thumbHeightDp = remember(totalItems, maxHeight) {
            val ratio = (8f / (totalItems + 6f)).coerceIn(0.08f, 0.28f)
            (maxHeight * ratio).coerceIn(48.dp, 88.dp)
        }
        val trackHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }.coerceAtMost(trackHeightPx)
        val maxThumbOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)

        val effectiveProgress = if (isDragging) dragFraction else scrollProgress
        val thumbOffsetPx = (effectiveProgress * maxThumbOffsetPx).coerceIn(0f, maxThumbOffsetPx)

        val latestThumbHeightPx by rememberUpdatedState(thumbHeightPx)
        val latestMaxThumbOffsetPx by rememberUpdatedState(maxThumbOffsetPx)
        val latestScrollProgress by rememberUpdatedState(scrollProgress)
        val latestHaptics by rememberUpdatedState(haptics)

        val grabSlopPx = with(density) { 20.dp.toPx() }
        val exclusionPadPx = with(density) { 12.dp.toPx() }
        val exclusionTopPx = (thumbOffsetPx - exclusionPadPx).coerceIn(
            0f,
            (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
        )

        Box(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight()
                .testTag("editorial_scrollbar_track")
                .pointerInput(state) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            val curThumbH = latestThumbHeightPx
                            val curMaxOffset = latestMaxThumbOffsetPx
                            val curProgress = latestScrollProgress

                            val layoutInfo = state.layoutInfo
                            val items = layoutInfo.totalItemsCount.coerceAtLeast(1)
                            val visible = layoutInfo.visibleItemsInfo
                            val visibleSpan = if (visible.isNotEmpty()) {
                                val first = visible.first()
                                val last = visible.last()
                                val firstFrac =
                                    (state.firstVisibleItemScrollOffset.toFloat() / first.size.coerceAtLeast(1))
                                        .coerceIn(0f, 1f)
                                val viewportBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
                                val lastFrac =
                                    ((viewportBottom - last.offset).toFloat() / last.size.coerceAtLeast(1))
                                        .coerceIn(0f, 1f)
                                (last.index + lastFrac - (first.index + firstFrac)).coerceAtLeast(1f)
                            } else {
                                1f
                            }
                            dragScrollableSpan = (items.toFloat() - visibleSpan).coerceAtLeast(1f)

                            val currentTop = curProgress * curMaxOffset
                            val inThumb = startOffset.y in
                                (currentTop - grabSlopPx)..(currentTop + curThumbH + grabSlopPx)
                            dragTouchOffsetPx = if (inThumb) {
                                (startOffset.y - currentTop).coerceIn(0f, curThumbH)
                            } else {
                                curThumbH / 2f
                            }
                            val targetTop = (startOffset.y - dragTouchOffsetPx).coerceIn(0f, curMaxOffset)
                            val f = (targetTop / curMaxOffset).coerceIn(0f, 1f)
                            dragFraction = f
                            isDragging = true
                            latestHaptics.tick()
                            if (!inThumb) {
                                dragTargets.trySend(f)
                            }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val curMaxOffset = latestMaxThumbOffsetPx
                            val targetTop = (change.position.y - dragTouchOffsetPx).coerceIn(0f, curMaxOffset)
                            val f = (targetTop / curMaxOffset).coerceIn(0f, 1f)
                            dragFraction = f
                            dragTargets.trySend(f)
                        }
                    )
                }
        ) {
            // Localized system-gesture exclusion around the thumb so Android's right-edge back gesture
            // does not steal vertical drags starting on the scrollbar handle.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(x = 0, y = exclusionTopPx.roundToInt()) }
                    .width(36.dp)
                    .height(thumbHeightDp + 24.dp)
                    .systemGestureExclusion()
            )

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
                    .testTag("editorial_scrollbar_thumb")
            )
        }
    }
}
