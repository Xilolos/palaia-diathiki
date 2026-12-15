package gr.bibles.oldtestament.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme

private val StackedBooksOutlined: ImageVector by lazy {
    ImageVector.Builder(
        name = "StackedBooksOutlined",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        val books = listOf(
            Triple(5.5f, 19.5f, 3.4f to 7.4f),
            Triple(3.5f, 17.5f, 10.0f to 14.0f),
            Triple(5.5f, 19.5f, 16.6f to 20.6f)
        )
        for ((x0, x1, ys) in books) {
            val (y0, y1) = ys
            val midY = (y0 + y1) / 2f
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(x1, y0)
                lineTo(x0 + 1.6f, y0)
                quadTo(x0, y0, x0, midY)
                quadTo(x0, y1, x0 + 1.6f, y1)
                lineTo(x1, y1)
                moveTo(x1 - 1.5f, y0 + 0.3f)
                lineTo(x1 - 1.5f, y1 - 0.3f)
            }
        }
    }.build()
}

private val StackedBooksFilled: ImageVector by lazy {
    ImageVector.Builder(
        name = "StackedBooksFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        val books = listOf(
            Triple(5.0f, 19.5f, 3.0f to 7.8f),
            Triple(3.2f, 17.7f, 9.6f to 14.4f),
            Triple(5.0f, 19.5f, 16.2f to 21.0f)
        )
        for ((x0, x1, ys) in books) {
            val (y0, y1) = ys
            val midY = (y0 + y1) / 2f
            path(fill = SolidColor(Color.Black)) {
                moveTo(x1, y0)
                lineTo(x0 + 1.8f, y0)
                quadTo(x0, y0, x0, midY)
                quadTo(x0, y1, x0 + 1.8f, y1)
                lineTo(x1, y1)
                lineTo(x1, y1 - 1.25f)
                lineTo(x1 - 2.6f, y1 - 1.25f)
                lineTo(x1 - 2.6f, y0 + 1.25f)
                lineTo(x1, y0 + 1.25f)
                close()
            }
        }
    }.build()
}

enum class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    BOOKS("books", "Βιβλία", StackedBooksFilled, StackedBooksOutlined),
    READER("reader", "Ανάγνωση", Icons.Rounded.AutoStories, Icons.Outlined.AutoStories),
    SEARCH("search", "Αναζήτηση", Icons.Rounded.Search, Icons.Outlined.Search),
    LIBRARY("library", "Βιβλιοθήκη", Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder)
}

@Composable
fun FloatingNavBar(
    current: NavDestination,
    visible: Boolean,
    onSelect: (NavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = tween(durationMillis = 220)
        ) + fadeIn(tween(180)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 180)
        ) + fadeOut(tween(140)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = palette.surfaceElevated.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, palette.divider),
                shadowElevation = if (palette.isDark) 10.dp else 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavDestination.entries.forEach { dest ->
                        val isSelected = dest == current
                        // Interpolate alpha from highlightSurface.copy(alpha = 0f) to prevent dark-RGB flash
                        val bgColor by animateColorAsState(
                            targetValue = if (isSelected) palette.highlightSurface else palette.highlightSurface.copy(alpha = 0f),
                            animationSpec = tween(durationMillis = 180),
                            label = "navPillBg"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) palette.accent else palette.secondaryInk,
                            animationSpec = tween(durationMillis = 180),
                            label = "navPillContent"
                        )

                        Row(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(bgColor)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (!isSelected) {
                                            haptics.tick()
                                        }
                                        onSelect(dest)
                                    }
                                )
                                .padding(
                                    horizontal = if (isSelected) 16.dp else 14.dp,
                                    vertical = 10.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = contentColor,
                                modifier = Modifier.size(21.dp)
                            )
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = expandHorizontally(
                                    animationSpec = tween(durationMillis = 220),
                                    expandFrom = Alignment.Start
                                ) + fadeIn(tween(durationMillis = 180)),
                                exit = shrinkHorizontally(
                                    animationSpec = tween(durationMillis = 180),
                                    shrinkTowards = Alignment.Start
                                ) + fadeOut(tween(durationMillis = 120))
                            ) {
                                Row {
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        text = dest.label,
                                        color = contentColor,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FloatingNavBarPreview() {
    OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
        Box(
            modifier = Modifier
                .background(LocalReadingPalette.current.background)
                .padding(16.dp)
        ) {
            FloatingNavBar(
                current = NavDestination.BOOKS,
                visible = true,
                onSelect = {}
            )
        }
    }
}
