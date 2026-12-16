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
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class PixelScrollMetrics(
    val progress: Float,
    val totalContentPx: Float,
    val viewportPx: Float,
    val maxScrollPx: Float,
    val fallbackItemPx: Float,
    val spacingPx: Float
)

private fun computePixelScrollMetrics(
    state: LazyListState,
    layoutInfo: LazyListLayoutInfo,
    measuredHeights: HashMap<Int, Int>,
    lastTotalCount: Int
): Pair<PixelScrollMetrics, Int> {
    val totalItems = layoutInfo.totalItemsCount
    val visibleItems = layoutInfo.visibleItemsInfo
    val viewportPx = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
        .toFloat()
        .coerceAtLeast(1f)

    if (totalItems <= 0 || visibleItems.isEmpty()) {
        return PixelScrollMetrics(
            progress = 0f,
            totalContentPx = viewportPx,
            viewportPx = viewportPx,
            maxScrollPx = 1f,
            fallbackItemPx = 48f,
            spacingPx = 0f
        ) to lastTotalCount
    }

    var newLastTotal = lastTotalCount
    if (newLastTotal != totalItems) {
        measuredHeights.clear()
        newLastTotal = totalItems
    }
    for (item in visibleItems) {
        measuredHeights[item.index] = item.size
    }

    val fallbackPx = when {
        measuredHeights.isNotEmpty() -> measuredHeights.values.sum().toFloat() / measuredHeights.size
        else -> visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
    }.coerceAtLeast(1f)

    val spacing = layoutInfo.mainAxisItemSpacing.toFloat().coerceAtLeast(0f)
    val beforePad = layoutInfo.beforeContentPadding.toFloat().coerceAtLeast(0f)
    val afterPad = layoutInfo.afterContentPadding.toFloat().coerceAtLeast(0f)

    var itemsSpanPx = 0f
    for (i in 0 until totalItems) {
        val h = measuredHeights[i]?.toFloat() ?: fallbackPx
        itemsSpanPx += h
        if (i < totalItems - 1) itemsSpanPx += spacing
    }
    val totalContentPx = (beforePad + itemsSpanPx + afterPad).coerceAtLeast(viewportPx)
    val maxScrollPx = (totalContentPx - viewportPx).coerceAtLeast(1f)

    val progress = when {
        !state.canScrollBackward -> 0f
        !state.canScrollForward -> 1f
        else -> {
            val firstIdx = state.firstVisibleItemIndex.coerceIn(0, totalItems - 1)
            var scrolledPx = state.firstVisibleItemScrollOffset.toFloat().coerceAtLeast(0f)
            for (i in 0 until firstIdx) {
                scrolledPx += (measuredHeights[i]?.toFloat() ?: fallbackPx) + spacing
            }
            (scrolledPx / maxScrollPx).coerceIn(0f, 1f)
        }
    }

    return PixelScrollMetrics(
        progress = progress,
        totalContentPx = totalContentPx,
        viewportPx = viewportPx,
        maxScrollPx = maxScrollPx,
        fallbackItemPx = fallbackPx,
        spacingPx = spacing
    ) to newLastTotal
}

/**
 * Minimal editorial right-edge scrollbar for LazyColumn:
 * - Tracks true pixel length of the page (not raw item count).
 * - Locks thumb height per page layout so it never resizes while scrolling.
 * - Responds ONLY when touching directly on the thumb itself (empty track passes touches through).
 */
@Composable
fun EditorialLazyScrollbar(
    state: LazyListState,
    modifier: Modifier = Modifier,
    contentKey: Any? = null,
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
    var grabOffsetInThumbPx by remember { mutableFloatStateOf(0f) }
    var recentlyActive by remember { mutableStateOf(false) }
    val dragTargets = remember { Channel<Float>(Channel.CONFLATED) }

    val measuredHeights = remember(state, contentKey) { HashMap<Int, Int>() }
    var lastTotalCount by remember(state, contentKey) { mutableIntStateOf(-1) }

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

    val pixelMetrics by remember(state, contentKey) {
        derivedStateOf {
            val (metrics, nextTotal) = computePixelScrollMetrics(
                state = state,
                layoutInfo = state.layoutInfo,
                measuredHeights = measuredHeights,
                lastTotalCount = lastTotalCount
            )
            lastTotalCount = nextTotal
            metrics
        }
    }
    val latestMetrics by rememberUpdatedState(pixelMetrics)

    LaunchedEffect(state) {
        for (f in dragTargets) {
            val layoutInfo = state.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems <= 0) continue
            val m = latestMetrics
            when {
                f <= 0.002f -> state.scrollToItem(0, 0)
                f >= 0.995f -> state.scrollToItem((totalItems - 1).coerceAtLeast(0), 100_000)
                else -> {
                    val targetPx = (f * m.maxScrollPx).coerceIn(0f, m.maxScrollPx)
                    var accum = 0f
                    var targetIdx = 0
                    var remainderPx = 0
                    for (i in 0 until totalItems) {
                        val h = measuredHeights[i]?.toFloat() ?: m.fallbackItemPx
                        val step = h + if (i < totalItems - 1) m.spacingPx else 0f
                        if (accum + step > targetPx || i == totalItems - 1) {
                            targetIdx = i
                            remainderPx = (targetPx - accum).roundToInt().coerceIn(0, h.roundToInt().coerceAtLeast(0))
                            break
                        }
                        accum += step
                    }
                    state.scrollToItem(index = targetIdx, scrollOffset = remainderPx)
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
        var lockedThumbHeightDp by remember(state, contentKey, totalItems, maxHeight) {
            mutableStateOf<Dp?>(null)
        }
        val thumbHeightDp = lockedThumbHeightDp ?: run {
            val ratio = (pixelMetrics.viewportPx / pixelMetrics.totalContentPx).coerceIn(0.08f, 0.35f)
            (maxHeight * ratio).coerceIn(48.dp, 92.dp).also {
                lockedThumbHeightDp = it
            }
        }

        val trackHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }.coerceAtMost(trackHeightPx)
        val maxThumbOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)

        val effectiveProgress = if (isDragging) dragFraction else pixelMetrics.progress
        val thumbOffsetPx = (effectiveProgress * maxThumbOffsetPx).coerceIn(0f, maxThumbOffsetPx)

        val hitPadDp = 8.dp
        val hitPadPx = with(density) { hitPadDp.toPx() }
        val hitBoxHeightDp = thumbHeightDp + hitPadDp * 2
        val hitBoxHeightPx = (thumbHeightPx + hitPadPx * 2).coerceAtMost(trackHeightPx)
        val hitBoxTopPx = (thumbOffsetPx - hitPadPx).coerceIn(
            0f,
            (trackHeightPx - hitBoxHeightPx).coerceAtLeast(0f)
        )
        val thumbOffsetInsideHitBoxPx = (thumbOffsetPx - hitBoxTopPx).coerceAtLeast(0f)

        var trackLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var thumbBoxLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

        val latestThumbHeightPx by rememberUpdatedState(thumbHeightPx)
        val latestMaxThumbOffsetPx by rememberUpdatedState(maxThumbOffsetPx)
        val latestThumbOffsetPx by rememberUpdatedState(thumbOffsetPx)
        val latestHitBoxTopPx by rememberUpdatedState(hitBoxTopPx)
        val latestScrollProgress by rememberUpdatedState(pixelMetrics.progress)
        val latestHaptics by rememberUpdatedState(haptics)

        // Track container has NO pointerInput so touches on the empty track pass straight through.
        Box(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight()
                .testTag("editorial_scrollbar_track")
                .onGloballyPositioned { trackLayoutCoords = it }
        ) {
            // Only the thumb itself (with minimal 8dp vertical comfort padding) handles drag gestures.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(x = 0, y = hitBoxTopPx.roundToInt()) }
                    .width(36.dp)
                    .height(hitBoxHeightDp)
                    .systemGestureExclusion()
                    .testTag("editorial_scrollbar_thumb_hitbox")
                    .onGloballyPositioned { thumbBoxLayoutCoords = it }
                    .pointerInput(state) {
                        fun toTrackY(localY: Float): Float {
                            val tCoords = trackLayoutCoords
                            val bCoords = thumbBoxLayoutCoords
                            return if (tCoords != null && bCoords != null && tCoords.isAttached && bCoords.isAttached) {
                                tCoords.localPositionOf(bCoords, Offset(0f, localY)).y
                            } else {
                                latestHitBoxTopPx + localY
                            }
                        }

                        detectVerticalDragGestures(
                            onDragStart = { startOffset ->
                                val fingerTrackY = toTrackY(startOffset.y)
                                val curThumbH = latestThumbHeightPx
                                val curThumbTop = latestThumbOffsetPx
                                grabOffsetInThumbPx = (fingerTrackY - curThumbTop).coerceIn(0f, curThumbH)
                                dragFraction = latestScrollProgress
                                isDragging = true
                                latestHaptics.tick()
                            },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false },
                            onVerticalDrag = { change, _ ->
                                change.consume()
                                val fingerTrackY = toTrackY(change.position.y)
                                val curMaxOffset = latestMaxThumbOffsetPx
                                val targetTop = (fingerTrackY - grabOffsetInThumbPx).coerceIn(0f, curMaxOffset)
                                val f = (targetTop / curMaxOffset).coerceIn(0f, 1f)
                                dragFraction = f
                                dragTargets.trySend(f)
                            }
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 3.dp)
                        .offset { IntOffset(x = 0, y = thumbOffsetInsideHitBoxPx.roundToInt()) }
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
}
