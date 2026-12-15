package gr.bibles.oldtestament.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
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
import androidx.compose.ui.graphics.vector.ImageVector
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

enum class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    READER("reader", "Ανάγνωση", Icons.Rounded.AutoStories, Icons.Outlined.AutoStories),
    BOOKS("books", "Βιβλία", Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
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

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = spring(stiffness = Spring.StiffnessMedium)
        ) + fadeOut(),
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
                        val bgColor by animateColorAsState(
                            targetValue = if (isSelected) palette.highlightSurface else Color.Transparent,
                            label = "navPillBg"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) palette.accent else palette.secondaryInk,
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
                                    onClick = { onSelect(dest) }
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
                            AnimatedVisibility(visible = isSelected) {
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
                current = NavDestination.READER,
                visible = true,
                onSelect = {}
            )
        }
    }
}
