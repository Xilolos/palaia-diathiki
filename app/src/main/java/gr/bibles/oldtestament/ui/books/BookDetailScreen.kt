package gr.bibles.oldtestament.ui.books

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.bibles.oldtestament.data.Book
import gr.bibles.oldtestament.data.BookCategory
import gr.bibles.oldtestament.data.GreekNormalizer
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.ui.components.ChapterNumberingToggle
import gr.bibles.oldtestament.ui.components.EditorialLazyScrollbar
import gr.bibles.oldtestament.ui.components.OrthodoxBannerImage
import gr.bibles.oldtestament.ui.components.parseInlineBold
import gr.bibles.oldtestament.ui.components.rememberHaptics
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LiterataFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme

@Composable
fun BookDetailScreen(
    book: Book,
    currentChapter: Int?,
    onBack: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    modifier: Modifier = Modifier,
    initialIntroExpanded: Boolean = false,
    useGreekChapterNumerals: Boolean = false,
    onUseGreekChapterNumeralsChange: (Boolean) -> Unit = {}
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    var introExpanded by rememberSaveable(book.id) { mutableStateOf(initialIntroExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (introExpanded) 90f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "introChevronRotation"
    )

    val chapters = remember(book.id, book.chapterCount) { (1..book.chapterCount).toList() }
    val (columns, tileHeight, tileSpacing, tileFontSize) = remember(
        book.chapterCount,
        isLandscape,
        config.screenWidthDp,
        useGreekChapterNumerals
    ) {
        when {
            useGreekChapterNumerals && isLandscape && book.chapterCount > 70 -> DetailGridSpec(10, 36.dp, 5.dp, 12.5f)
            useGreekChapterNumerals && book.chapterCount > 70 -> DetailGridSpec(7, 38.dp, 5.dp, 13f)
            isLandscape && book.chapterCount > 70 -> DetailGridSpec(12, 34.dp, 5.dp, 13f)
            isLandscape && book.chapterCount > 36 -> DetailGridSpec(10, 38.dp, 6.dp, 13.5f)
            isLandscape -> DetailGridSpec(8, 42.dp, 6.dp, 14f)
            book.chapterCount > 70 -> DetailGridSpec(if (config.screenWidthDp >= 390) 9 else 8, 36.dp, 5.dp, 13f)
            book.chapterCount > 36 -> DetailGridSpec(7, 40.dp, 6.dp, 14f)
            else -> DetailGridSpec(6, 44.dp, 6.dp, 14.5f)
        }
    }
    val chapterRows = remember(chapters, columns) { chapters.chunked(columns) }
    val listState = rememberLazyListState()
    val horizontalSafeInsets = WindowInsets.safeDrawing
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            // Notion-style Orthodox Icon Banner Header
            item(key = "notion_banner") {
                val bannerHeight = if (isLandscape) 156.dp else 226.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bannerHeight)
                ) {
                    OrthodoxBannerImage(
                        assetName = book.bannerAsset,
                        contentDescription = book.title,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top dark scrim for status bar icons & Back button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Bottom gradient blending cleanly into screen background
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        palette.background.copy(alpha = 0.78f),
                                        palette.background
                                    )
                                )
                            )
                    )
                }
            }

            // Book Title, Category & Author Metadata
            item(key = "book_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontalSafeInsets)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = GreekNormalizer.toGreekUppercase(book.category.label),
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                        color = palette.accent
                    )
                    Text(
                        text = book.title,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 27.sp,
                        lineHeight = 33.sp,
                        color = palette.ink
                    )
                    val chapterLabel = if (book.chapterCount == 1) "1 κεφάλαιο" else "${book.chapterCount} κεφάλαια"
                    Text(
                        text = "${book.author} · $chapterLabel",
                        fontFamily = InterFontFamily,
                        fontSize = 13.5.sp,
                        color = palette.secondaryInk
                    )

                    if (currentChapter != null && book.chapterCount > 1) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.highlightSurface)
                                .clickable {
                                    haptics.tick()
                                    onSelectChapter(currentChapter)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Συνέχεια από Κεφάλαιο ${GreekNormalizer.formatChapterNumber(currentChapter, useGreekChapterNumerals)}",
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                }
            }

            // Notion-style collapsible Introduction Toggle
            if (book.introText.isNotBlank()) {
                item(key = "intro_toggle") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontalSafeInsets)
                            .padding(horizontal = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptics.tick()
                                    introExpanded = !introExpanded
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = if (introExpanded) "Σύμπτυξη εισαγωγής" else "Ανάπτυξη εισαγωγής",
                                tint = palette.accent,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Εισαγωγή",
                                fontFamily = InterFontFamily,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.ink,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (introExpanded) "Απόκρυψη" else "Ανάγνωση",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = palette.secondaryInk
                            )
                        }

                        AnimatedVisibility(
                            visible = introExpanded,
                            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                        ) {
                            Text(
                                text = remember(book.introText) { parseInlineBold(book.introText) },
                                fontFamily = LiterataFontFamily,
                                fontSize = 15.5.sp,
                                lineHeight = 25.sp,
                                color = palette.ink,
                                modifier = Modifier.padding(start = 6.dp, end = 4.dp, bottom = 14.dp)
                            )
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                    }
                }
            }

            // Inline Chapters Header & Grid
            item(key = "chapters_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontalSafeInsets)
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Κεφάλαια",
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.secondaryInk
                    )
                    ChapterNumberingToggle(
                        useGreekNumerals = useGreekChapterNumerals,
                        onToggle = onUseGreekChapterNumeralsChange
                    )
                }
            }

            items(chapterRows, key = { row -> "ch_row_${row.first()}" }) { rowChapters ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontalSafeInsets)
                        .padding(horizontal = 20.dp)
                        .padding(bottom = tileSpacing),
                    horizontalArrangement = Arrangement.spacedBy(tileSpacing)
                ) {
                    for (slot in 0 until columns) {
                        val ch = rowChapters.getOrNull(slot)
                        if (ch == null) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val isCurrent = currentChapter == ch
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(tileHeight)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptics.tick()
                                        onSelectChapter(ch)
                                    },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isCurrent) palette.accent else palette.surface,
                                border = BorderStroke(
                                    width = 0.5.dp,
                                    color = if (isCurrent) palette.accent else palette.divider.copy(alpha = 0.55f)
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val chapterLabel = GreekNormalizer.formatChapterNumber(ch, useGreekChapterNumerals)
                                    val effectiveFontSize = when {
                                        chapterLabel.length >= 4 -> (tileFontSize - 2f).coerceAtLeast(10.5f)
                                        chapterLabel.length == 3 -> (tileFontSize - 1f).coerceAtLeast(11.5f)
                                        else -> tileFontSize
                                    }
                                    val needsSerifGlyph = chapterLabel.any { it == 'Ϟ' || it == 'Ϡ' }
                                    Text(
                                        text = chapterLabel,
                                        fontFamily = if (needsSerifGlyph) LiterataFontFamily else InterFontFamily,
                                        fontSize = effectiveFontSize.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isCurrent) palette.onAccent else palette.ink,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        EditorialLazyScrollbar(
            state = listState,
            contentKey = book.id,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .statusBarsPadding()
                .navigationBarsPadding(),
            topPadding = 8.dp,
            bottomPadding = 16.dp
        )

        // Floating circular Back button over banner
        Box(
            modifier = Modifier
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(start = 16.dp, top = 10.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable {
                    haptics.tick()
                    onBack()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Πίσω",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private data class DetailGridSpec(
    val columns: Int,
    val tileHeight: androidx.compose.ui.unit.Dp,
    val spacing: androidx.compose.ui.unit.Dp,
    val fontSizeSp: Float
)

@Preview(showBackground = true)
@Composable
private fun BookDetailPreview() {
    OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
        BookDetailScreen(
            book = Book(
                id = 1,
                slug = "genesis",
                title = "Γένεσις",
                shortTitle = "Γένεσις",
                category = BookCategory.HISTORICAL,
                sortOrder = 1,
                chapterCount = 50,
                introText = "Η Γένεσις και τα τέσσερα άλλα εν συνεχεία βιβλία της Παλαιάς Διαθήκης αποτελούν την Πεντάτευχο..."
            ),
            currentChapter = 3,
            onBack = {},
            onSelectChapter = {}
        )
    }
}
