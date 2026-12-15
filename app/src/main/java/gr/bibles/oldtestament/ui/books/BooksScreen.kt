package gr.bibles.oldtestament.ui.books

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.bibles.oldtestament.data.Book
import gr.bibles.oldtestament.data.BookCategory
import gr.bibles.oldtestament.data.GreekNormalizer
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.ui.components.EditorialSearchField
import gr.bibles.oldtestament.ui.components.EditorialUnderlineTabs
import gr.bibles.oldtestament.ui.components.rememberBoundarySwipeConnection
import gr.bibles.oldtestament.ui.components.rememberHaptics
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LiterataFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private enum class BookCategoryTab(val category: BookCategory?, val label: String) {
    ALL(null, "Όλα"),
    HISTORICAL(BookCategory.HISTORICAL, BookCategory.HISTORICAL.shortLabel),
    POETIC(BookCategory.POETIC, BookCategory.POETIC.shortLabel),
    PROPHETIC(BookCategory.PROPHETIC, BookCategory.PROPHETIC.shortLabel)
}

@Composable
fun BooksScreen(
    books: List<Book>,
    currentBook: Book?,
    currentChapter: Int,
    showContinueReading: Boolean,
    onContinueReading: () -> Unit,
    onSelectBookChapter: (bookId: Int, chapter: Int) -> Unit,
    onSwipePrevTab: (() -> Unit)? = null,
    onSwipeNextTab: (() -> Unit)? = null
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val tabs = BookCategoryTab.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    var lastProgrammaticPage by remember { mutableIntStateOf(-1) }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    var activePickerBookId by rememberSaveable { mutableStateOf<Int?>(null) }
    var introBookId by rememberSaveable { mutableStateOf<Int?>(null) }

    val activePickerBook = remember(books, activePickerBookId) {
        activePickerBookId?.let { id -> books.firstOrNull { it.id == id } }
    }
    val introBook = remember(books, introBookId) {
        introBookId?.let { id -> books.firstOrNull { it.id == id } }
    }

    BackHandler(enabled = filterQuery.isNotBlank()) {
        filterQuery = ""
    }

    LaunchedEffect(pagerState) {
        var previousPage = pagerState.settledPage
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page != previousPage) {
                    previousPage = page
                    val wasProgrammatic = (page == lastProgrammaticPage)
                    if (wasProgrammatic) {
                        lastProgrammaticPage = -1
                    } else {
                        haptics.tick()
                    }
                }
            }
    }

    val normalizedQuery = remember(filterQuery) { GreekNormalizer.normalize(filterQuery) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Παλαιά Διαθήκη",
                fontFamily = LiterataFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                color = palette.ink
            )

            EditorialSearchField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = "Εύρεση βιβλίου (π.χ. Ψαλμοί, Ησαΐας)..."
            )
        }

        EditorialUnderlineTabs(
            items = tabs,
            selected = tabs[pagerState.currentPage],
            labelOf = { it.label },
            onSelect = { tab ->
                lastProgrammaticPage = tab.ordinal
                scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
            },
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        val boundarySwipe = rememberBoundarySwipeConnection(
            pagerState = pagerState,
            onSwipePrevTab = onSwipePrevTab,
            onSwipeNextTab = onSwipeNextTab
        )

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .nestedScroll(boundarySwipe)
        ) { page ->
            val tab = tabs[page]
            val tabBooks = remember(books, tab, normalizedQuery) {
                books.filter { book ->
                    val matchesCat = tab.category == null || book.category == tab.category
                    val matchesSearch = normalizedQuery.isBlank() ||
                        GreekNormalizer.normalize(book.title).contains(normalizedQuery) ||
                        GreekNormalizer.normalize(book.shortTitle).contains(normalizedQuery)
                    matchesCat && matchesSearch
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 116.dp)
            ) {
                if (showContinueReading && currentBook != null && tab == BookCategoryTab.ALL && filterQuery.isBlank()) {
                    item(key = "continue_row") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptics.tick()
                                    onContinueReading()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "ΣΥΝΕΧΕΙΑ ΑΝΑΓΝΩΣΗΣ",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.5.sp,
                                        letterSpacing = 1.1.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent
                                    )
                                    Text(
                                        text = "${currentBook.title} · Κεφάλαιο $currentChapter",
                                        fontFamily = LiterataFontFamily,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                thickness = 0.5.dp,
                                color = palette.divider
                            )
                        }
                    }
                }

                items(tabBooks, key = { it.id }) { book ->
                    val isCurrent = showContinueReading && currentBook?.id == book.id
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable {
                                    haptics.tick()
                                    if (book.chapterCount == 1) {
                                        onSelectBookChapter(book.id, 1)
                                    } else {
                                        activePickerBookId = book.id
                                    }
                                }
                                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.width(28.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                    )
                                } else {
                                    Text(
                                        text = book.sortOrder.toString().padStart(2, '0'),
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.secondaryInk
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = book.title,
                                    fontFamily = LiterataFontFamily,
                                    fontSize = 17.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isCurrent) palette.accent else palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${book.category.label} · ${book.author}",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = palette.secondaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = "${book.chapterCount} κεφ.",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = palette.secondaryInk,
                                modifier = Modifier.padding(end = 4.dp)
                            )

                            if (book.introText.isNotBlank()) {
                                IconButton(
                                    onClick = { introBookId = book.id },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "Εισαγωγή βιβλίου",
                                        tint = palette.secondaryInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = palette.secondaryInk.copy(alpha = 0.7f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 48.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = palette.divider.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }

    activePickerBook?.let { book ->
        ChapterPickerSheet(
            book = book,
            currentChapter = if (currentBook?.id == book.id) currentChapter else null,
            onDismiss = { activePickerBookId = null },
            onSelectChapter = { ch ->
                activePickerBookId = null
                onSelectBookChapter(book.id, ch)
            },
            onOpenIntro = {
                activePickerBookId = null
                introBookId = book.id
            }
        )
    }

    introBook?.let { book ->
        BookIntroDialog(
            book = book,
            onDismiss = { introBookId = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterPickerSheet(
    book: Book,
    currentChapter: Int?,
    onDismiss: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onOpenIntro: (() -> Unit)? = null
) {
    val palette = LocalReadingPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.ink,
        modifier = Modifier
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(top = 8.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.divider)
                )
            }
        }
    ) {
        ChapterPickerContent(
            book = book,
            currentChapter = currentChapter,
            onSelectChapter = onSelectChapter,
            onOpenIntro = onOpenIntro,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        )
    }
}

@Composable
fun ChapterPickerContent(
    book: Book,
    currentChapter: Int?,
    onSelectChapter: (Int) -> Unit,
    onOpenIntro: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val chapters = remember(book.id, book.chapterCount) { (1..book.chapterCount).toList() }

    val (columns, tileHeight, tileSpacing, tileFontSize) = remember(
        book.chapterCount,
        isLandscape,
        config.screenWidthDp
    ) {
        when {
            isLandscape && book.chapterCount > 70 -> GridSpec(12, 34.dp, 4.dp, 13f)
            isLandscape && book.chapterCount > 36 -> GridSpec(10, 36.dp, 5.dp, 13.5f)
            isLandscape -> GridSpec(8, 40.dp, 6.dp, 14f)
            book.chapterCount > 70 -> GridSpec(if (config.screenWidthDp >= 390) 9 else 8, 34.dp, 4.dp, 13f)
            book.chapterCount > 36 -> GridSpec(7, 38.dp, 5.dp, 14f)
            else -> GridSpec(6, 42.dp, 6.dp, 14.5f)
        }
    }

    val maxGridHeight = (config.screenHeightDp * 0.74f).coerceAtLeast(220f).dp

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = book.title,
                    fontFamily = LiterataFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "${book.chapterCount} κεφ.",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = palette.secondaryInk,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (book.introText.isNotBlank() && onOpenIntro != null) {
                TextButton(
                    onClick = onOpenIntro,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Εισαγωγή",
                        fontFamily = InterFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxGridHeight),
            horizontalArrangement = Arrangement.spacedBy(tileSpacing),
            verticalArrangement = Arrangement.spacedBy(tileSpacing)
        ) {
            items(chapters) { ch ->
                val isCurrent = currentChapter == ch
                Surface(
                    modifier = Modifier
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
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = ch.toString(),
                            fontFamily = InterFontFamily,
                            fontSize = tileFontSize.sp,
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

private data class GridSpec(
    val columns: Int,
    val tileHeight: androidx.compose.ui.unit.Dp,
    val spacing: androidx.compose.ui.unit.Dp,
    val fontSizeSp: Float
)

@Composable
fun BookIntroDialog(
    book: Book,
    onDismiss: () -> Unit
) {
    val palette = LocalReadingPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        titleContentColor = palette.ink,
        textContentColor = palette.ink,
        title = {
            Text(
                text = "Εισαγωγή · ${book.title}",
                fontFamily = LiterataFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = book.introText,
                    fontFamily = LiterataFontFamily,
                    fontSize = 15.sp,
                    lineHeight = 24.sp,
                    color = palette.ink
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Κλείσιμο", color = palette.accent, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun BooksScreenPreview() {
    OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
        val sample = listOf(
            Book(1, "genesis", "Γένεσις", "Γένεσις", BookCategory.HISTORICAL, 1, 50, "Εισαγωγή..."),
            Book(25, "psalmoi", "Ψαλμοί", "Ψαλμοί", BookCategory.POETIC, 25, 151, "Εισαγωγή..."),
            Book(44, "isaias", "Ἠσαΐας", "Ησαΐας", BookCategory.PROPHETIC, 44, 66, "")
        )
        BooksScreen(
            books = sample,
            currentBook = sample.first(),
            currentChapter = 3,
            showContinueReading = true,
            onContinueReading = {},
            onSelectBookChapter = { _, _ -> }
        )
    }
}
