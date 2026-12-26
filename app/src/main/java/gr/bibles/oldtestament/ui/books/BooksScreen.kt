package gr.bibles.oldtestament.ui.books

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.displayCutoutPadding
import gr.bibles.oldtestament.data.Book
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.displayCutoutPadding
import gr.bibles.oldtestament.data.BookCategory
import gr.bibles.oldtestament.data.GreekNormalizer
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.ui.components.ChapterNumberingToggle
import gr.bibles.oldtestament.ui.components.EditorialLazyScrollbar
import gr.bibles.oldtestament.ui.components.EditorialSearchField
import gr.bibles.oldtestament.ui.components.EditorialUnderlineTabs
import gr.bibles.oldtestament.ui.components.NestedInnerPager
import gr.bibles.oldtestament.ui.components.clearFocusOnTap
import gr.bibles.oldtestament.ui.components.parseInlineBold
import gr.bibles.oldtestament.ui.components.rememberClearFocusOnDrag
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
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    useGreekChapterNumerals: Boolean = false,
    onContinueReading: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenBookDetail: (bookId: Int) -> Unit
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clearFocusOnDrag = rememberClearFocusOnDrag()
    val scope = rememberCoroutineScope()
    val tabs = BookCategoryTab.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    var lastProgrammaticPage by remember { mutableIntStateOf(-1) }
    var filterQuery by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = filterQuery.isNotBlank()) {
        filterQuery = ""
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling) {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                }
            }
    }

    LaunchedEffect(pagerState) {
        var previousPage = pagerState.settledPage
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page != previousPage) {
                    previousPage = page
                    if (page == lastProgrammaticPage) {
                        lastProgrammaticPage = -1
                    }
                }
            }
    }

    val normalizedQuery = remember(filterQuery) { GreekNormalizer.normalize(filterQuery) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .clearFocusOnTap()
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
                fontFamily = InterFontFamily,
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

        NestedInnerPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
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
            val filteredBooks = remember(books, tab, normalizedQuery) {
                books.filter { book ->
                    val catOk = tab.category == null || book.category == tab.category
                    val queryOk = normalizedQuery.isBlank() ||
                        GreekNormalizer.normalize(book.title).contains(normalizedQuery) ||
                        GreekNormalizer.normalize(book.shortTitle).contains(normalizedQuery) ||
                        GreekNormalizer.normalize(book.author).contains(normalizedQuery)
                    catOk && queryOk
                }
            }
            val canonicalBooks = remember(filteredBooks, tab) {
                if (tab == BookCategoryTab.ALL) filteredBooks.filterNot { it.isAppendix } else filteredBooks
            }
            val appendixBooks = remember(filteredBooks, tab) {
                if (tab == BookCategoryTab.ALL) filteredBooks.filter { it.isAppendix } else emptyList()
            }
            val booksListState = rememberLazyListState()
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = booksListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(clearFocusOnDrag),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 116.dp)
                ) {
                if (showContinueReading && currentBook != null && tab == BookCategoryTab.ALL && filterQuery.isBlank()) {
                    item(key = "continue_row") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surface,
                            border = BorderStroke(0.8.dp, palette.divider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(50.dp)
                                        .fillMaxHeight()
                                        .defaultMinSize(minHeight = 58.dp)
                                        .clickable(enabled = hasPreviousChapter) {
                                            haptics.tick()
                                            focusManager.clearFocus(force = true)
                                            keyboardController?.hide()
                                            onPreviousChapter()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = "Προηγούμενο κεφάλαιο",
                                        tint = if (hasPreviousChapter) palette.ink else palette.secondaryInk.copy(alpha = 0.3f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .width(0.5.dp)
                                        .fillMaxHeight()
                                        .background(palette.divider)
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 58.dp)
                                        .clickable {
                                            haptics.tick()
                                            focusManager.clearFocus(force = true)
                                            keyboardController?.hide()
                                            onContinueReading()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                                ) {
                                    Text(
                                        text = "ΣΥΝΕΧΕΙΑ ΑΝΑΓΝΩΣΗΣ",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.5.sp,
                                        letterSpacing = 1.1.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent,
                                        maxLines = 1
                                    )
                                    val chLabel = GreekNormalizer.formatChapterNumber(
                                        currentChapter,
                                        useGreekChapterNumerals
                                    )
                                    Text(
                                        text = "${currentBook.title} · Κεφ. $chLabel",
                                        fontFamily = InterFontFamily,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .width(0.5.dp)
                                        .fillMaxHeight()
                                        .background(palette.divider)
                                )

                                Box(
                                    modifier = Modifier
                                        .width(50.dp)
                                        .fillMaxHeight()
                                        .defaultMinSize(minHeight = 58.dp)
                                        .clickable(enabled = hasNextChapter) {
                                            haptics.tick()
                                            focusManager.clearFocus(force = true)
                                            keyboardController?.hide()
                                            onNextChapter()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Επόμενο κεφάλαιο",
                                        tint = if (hasNextChapter) palette.ink else palette.secondaryInk.copy(alpha = 0.3f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                items(canonicalBooks, key = { it.id }) { book ->
                    val isCurrent = showContinueReading && currentBook?.id == book.id
                    BookListRow(
                        book = book,
                        isCurrent = isCurrent,
                        onClick = {
                            haptics.tick()
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onOpenBookDetail(book.id)
                        }
                    )
                }

                if (appendixBooks.isNotEmpty()) {
                    item(key = "appendix_section_header") {
                        Text(
                            text = "ΠΑΡΑΡΤΗΜΑ",
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                            color = palette.accent,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp)
                        )
                    }
                    items(appendixBooks, key = { "appendix_${it.id}" }) { book ->
                        val isCurrent = showContinueReading && currentBook?.id == book.id
                        BookListRow(
                            book = book,
                            isCurrent = isCurrent,
                            onClick = {
                                haptics.tick()
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                onOpenBookDetail(book.id)
                            }
                        )
                    }
                }
            }
            EditorialLazyScrollbar(
                state = booksListState,
                modifier = Modifier.align(Alignment.CenterEnd),
                topPadding = 6.dp,
                bottomPadding = 96.dp
            )
            }
        }
    }
}

@Composable
private fun BookListRow(
    book: Book,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalReadingPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .clickable(onClick = onClick)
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
                        text = if (book.isAppendix) "Π" else book.sortOrder.toString().padStart(2, '0'),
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
                    fontFamily = InterFontFamily,
                    fontSize = 16.5.sp,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterPickerSheet(
    book: Book,
    currentChapter: Int?,
    onDismiss: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onOpenIntro: (() -> Unit)? = null,
    useGreekChapterNumerals: Boolean = false,
    onUseGreekChapterNumeralsChange: (Boolean) -> Unit = {}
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
            useGreekChapterNumerals = useGreekChapterNumerals,
            onUseGreekChapterNumeralsChange = onUseGreekChapterNumeralsChange,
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
    modifier: Modifier = Modifier,
    useGreekChapterNumerals: Boolean = false,
    onUseGreekChapterNumeralsChange: (Boolean) -> Unit = {}
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val chapters = remember(book.id, book.chapterCount) { (1..book.chapterCount).toList() }

    val (columns, tileHeight, tileSpacing, tileFontSize) = remember(
        book.chapterCount,
        isLandscape,
        config.screenWidthDp,
        useGreekChapterNumerals
    ) {
        when {
            useGreekChapterNumerals && isLandscape && book.chapterCount > 70 -> GridSpec(10, 36.dp, 5.dp, 12.5f)
            useGreekChapterNumerals && book.chapterCount > 70 -> GridSpec(7, 36.dp, 4.dp, 13f)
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
            Text(
                text = book.title,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            ChapterNumberingToggle(
                useGreekNumerals = useGreekChapterNumerals,
                onToggle = onUseGreekChapterNumeralsChange
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${book.chapterCount} κεφάλαια",
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = palette.secondaryInk,
                maxLines = 1,
                softWrap = false
            )
            if (book.introText.isNotBlank() && onOpenIntro != null) {
                Text(
                    text = "Εισαγωγή",
                    fontFamily = InterFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptics.tick()
                            onOpenIntro()
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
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
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = remember(book.introText) { parseInlineBold(book.introText) },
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
            hasPreviousChapter = true,
            hasNextChapter = true,
            onContinueReading = {},
            onPreviousChapter = {},
            onNextChapter = {},
            onOpenBookDetail = {}
        )
    }
}
