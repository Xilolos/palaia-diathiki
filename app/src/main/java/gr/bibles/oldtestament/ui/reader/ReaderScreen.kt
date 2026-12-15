package gr.bibles.oldtestament.ui.reader

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.bibles.oldtestament.data.Book
import gr.bibles.oldtestament.data.BookCategory
import gr.bibles.oldtestament.data.ReaderSettings
import gr.bibles.oldtestament.data.ReadingMode
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.data.Verse
import gr.bibles.oldtestament.ui.ReaderUiState
import gr.bibles.oldtestament.ui.books.BookIntroDialog
import gr.bibles.oldtestament.ui.books.ChapterPickerSheet
import gr.bibles.oldtestament.ui.components.EditorialUnderlineTabs
import gr.bibles.oldtestament.ui.components.rememberHaptics
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LiterataFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme
import gr.bibles.oldtestament.ui.theme.toFontFamily
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    books: List<Book>,
    settings: ReaderSettings,
    bookmarkedVerses: Set<Int>,
    chromeVisible: Boolean,
    onChromeVisibilityChange: (Boolean) -> Unit,
    onReadingModeChange: (ReadingMode) -> Unit,
    onOpenBookChapter: (Int, Int) -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    onToggleBookmark: (Verse) -> Unit,
    onVisibleVerseChanged: (Int) -> Unit,
    onClearTargetScroll: () -> Unit,
    onOpenTextOptions: () -> Unit
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var showChapterPicker by remember { mutableStateOf(false) }
    var showBookSelector by remember { mutableStateOf(false) }
    var showBookIntro by remember { mutableStateOf(false) }
    var selectedVerse by remember { mutableStateOf<Verse?>(null) }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var topChromeHeightPx by remember { mutableIntStateOf(0) }
    val topChromeHeightDp = if (topChromeHeightPx > 0) {
        with(density) { topChromeHeightPx.toDp() }
    } else {
        statusBarTop + 96.dp
    }

    // Keep screen on when toggled
    DisposableEffect(settings.keepScreenOn) {
        val window = (context as? Activity)?.window
        if (settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (settings.keepScreenOn) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Scroll to target verse after loading a chapter (preserving chapter header on verse 1)
    LaunchedEffect(uiState.verses, uiState.targetScrollVerse) {
        val target = uiState.targetScrollVerse
        if (target != null && uiState.verses.isNotEmpty()) {
            if (target <= 1) {
                listState.scrollToItem(0)
            } else {
                val idx = uiState.verses.indexOfFirst { it.verseNumber >= target }
                if (idx >= 0) {
                    listState.scrollToItem(idx + 1)
                } else {
                    listState.scrollToItem(0)
                }
            }
            onClearTargetScroll()
        }
    }

    // Persist visible verse periodically while reading
    LaunchedEffect(listState, uiState.verses) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .debounce(600)
            .distinctUntilChanged()
            .collect { itemIdx ->
                val verseIdx = (itemIdx - 1).coerceAtLeast(0)
                uiState.verses.getOrNull(verseIdx)?.let { onVisibleVerseChanged(it.verseNumber) }
            }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -16f) {
                    onChromeVisibilityChange(false)
                } else if (available.y > 16f) {
                    onChromeVisibilityChange(true)
                }
                return Offset.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(nestedScrollConnection)
    ) {
        if (uiState.isLoading && uiState.verses.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent, strokeWidth = 2.5.dp)
            }
        } else {
            val chapterKey = (uiState.currentBook?.id ?: 0) * 1000 + uiState.currentChapter
            AnimatedContent(
                targetState = chapterKey,
                transitionSpec = {
                    val forward = targetState >= initialState
                    (slideInHorizontally(tween(240)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally(tween(200)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(150)))
                },
                label = "chapterSlide",
                modifier = Modifier.fillMaxSize()
            ) { _ ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onChromeVisibilityChange(!chromeVisible) }
                            ),
                        contentPadding = PaddingValues(
                            top = topChromeHeightDp + 18.dp,
                            bottom = 116.dp,
                            start = 22.dp,
                            end = 22.dp
                        )
                    ) {
                        item(key = "chapter_header") {
                            val book = uiState.currentBook
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = book?.category?.label?.uppercase() ?: "",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.2.sp,
                                    color = palette.accent
                                )
                                Text(
                                    text = if (book != null) {
                                        if (book.chapterCount == 1) book.title else "${book.title} · Κεφάλαιο ${uiState.currentChapter}"
                                    } else "",
                                    fontFamily = LiterataFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 26.sp,
                                    lineHeight = 32.sp,
                                    color = palette.ink
                                )
                                Text(
                                    text = settings.readingMode.label,
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    color = palette.secondaryInk
                                )
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                            }
                        }

                        items(uiState.verses, key = { it.id }) { verse ->
                            val isBookmarked = bookmarkedVerses.contains(verse.verseNumber)
                            val isSelected = selectedVerse?.id == verse.id
                            VerseRow(
                                verse = verse,
                                settings = settings,
                                isBookmarked = isBookmarked,
                                isHighlighted = isSelected,
                                onClick = { selectedVerse = verse }
                            )
                        }

                        item(key = "chapter_footer") {
                            ChapterFooterNav(
                                hasPrevious = hasPreviousChapter,
                                hasNext = hasNextChapter,
                                onPrevious = {
                                    haptics.tick()
                                    onPreviousChapter()
                                },
                                onNext = {
                                    haptics.tick()
                                    onNextChapter()
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { size ->
                    if (size.height > 0) {
                        topChromeHeightPx = size.height
                    }
                }
        ) {
            ReaderTopChrome(
                book = uiState.currentBook,
                chapter = uiState.currentChapter,
                readingMode = settings.readingMode,
                onBookChapterClick = {
                    haptics.tick()
                    val book = uiState.currentBook
                    if (book != null && book.chapterCount > 1) {
                        showChapterPicker = true
                    } else {
                        showBookSelector = true
                    }
                },
                onOpenIntro = {
                    haptics.tick()
                    showBookIntro = true
                },
                onOpenTextOptions = {
                    haptics.tick()
                    onOpenTextOptions()
                },
                onSelectMode = { mode ->
                    val firstIdx = listState.firstVisibleItemIndex
                    val firstOffset = listState.firstVisibleItemScrollOffset
                    onReadingModeChange(mode)
                    scope.launch {
                        listState.scrollToItem(firstIdx, firstOffset)
                    }
                }
            )
        }
    }

    if (showChapterPicker && uiState.currentBook != null) {
        ChapterPickerSheet(
            book = uiState.currentBook,
            currentChapter = uiState.currentChapter,
            onDismiss = { showChapterPicker = false },
            onSelectChapter = { ch ->
                showChapterPicker = false
                onOpenBookChapter(uiState.currentBook.id, ch)
            },
            onOpenIntro = if (uiState.currentBook.introText.isNotBlank()) {
                {
                    showChapterPicker = false
                    showBookIntro = true
                }
            } else null
        )
    }

    if (showBookSelector) {
        QuickBookSelectorSheet(
            books = books,
            currentBookId = uiState.currentBook?.id,
            onDismiss = { showBookSelector = false },
            onSelectBook = { book ->
                showBookSelector = false
                onOpenBookChapter(book.id, 1)
            }
        )
    }

    if (showBookIntro && uiState.currentBook != null && uiState.currentBook.introText.isNotBlank()) {
        BookIntroDialog(
            book = uiState.currentBook,
            onDismiss = { showBookIntro = false }
        )
    }

    selectedVerse?.let { verse ->
        val bookTitle = uiState.currentBook?.title ?: ""
        val isBookmarked = bookmarkedVerses.contains(verse.verseNumber)
        VerseActionSheet(
            bookTitle = bookTitle,
            verse = verse,
            activeMode = settings.readingMode,
            isBookmarked = isBookmarked,
            onDismiss = { selectedVerse = null },
            onToggleBookmark = {
                haptics.confirm()
                onToggleBookmark(verse)
            },
            onCopy = {
                val citation = "$bookTitle ${verse.chapter}:${verse.verseNumber}"
                val content = verse.textFor(settings.readingMode).ifBlank { verse.lxxText }
                copyToClipboard(context, "$citation\n$content")
                Toast.makeText(context, "Αντιγράφηκε: $citation", Toast.LENGTH_SHORT).show()
                selectedVerse = null
            },
            onShare = {
                val citation = "$bookTitle ${verse.chapter}:${verse.verseNumber}"
                val content = verse.textFor(settings.readingMode).ifBlank { verse.lxxText }
                shareText(context, "$citation\n\n$content")
                selectedVerse = null
            }
        )
    }
}

@Composable
private fun ReaderTopChrome(
    book: Book?,
    chapter: Int,
    readingMode: ReadingMode,
    onBookChapterClick: () -> Unit,
    onOpenIntro: () -> Unit,
    onOpenTextOptions: () -> Unit,
    onSelectMode: (ReadingMode) -> Unit
) {
    val palette = LocalReadingPalette.current

    Surface(
        color = palette.background.copy(alpha = 0.96f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(start = 14.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Borderless editorial chapter trigger
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBookChapterClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (book != null) {
                            if (book.chapterCount == 1) book.shortTitle else "${book.shortTitle} $chapter"
                        } else "Παλαιά Διαθήκη",
                        fontFamily = LiterataFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Αλλαγή κεφαλαίου",
                        tint = palette.secondaryInk,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (book != null && book.introText.isNotBlank()) {
                        IconButton(onClick = onOpenIntro) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Εισαγωγή βιβλίου",
                                tint = palette.secondaryInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenTextOptions),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Αα",
                            fontFamily = LiterataFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.5.sp,
                            color = palette.ink
                        )
                    }
                }
            }

            EditorialUnderlineTabs(
                items = ReadingMode.entries,
                selected = readingMode,
                labelOf = { it.shortLabel },
                onSelect = onSelectMode,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun VerseRow(
    verse: Verse,
    settings: ReaderSettings,
    isBookmarked: Boolean,
    isHighlighted: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalReadingPalette.current
    val bodyFont = settings.fontFamily.toFontFamily()
    val fontSize = settings.fontSizeSp.sp
    val lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp
    val align = if (settings.textAlignJustify) TextAlign.Justify else TextAlign.Start

    val bgColor = if (isHighlighted) palette.highlightSurface else Color.Transparent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 7.dp)
    ) {
        AnimatedContent(
            targetState = settings.readingMode,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally(tween(180)) { if (forward) it / 8 else -it / 8 } + fadeIn(tween(160)))
                    .togetherWith(slideOutHorizontally(tween(140)) { if (forward) -it / 8 else it / 8 } + fadeOut(tween(120)))
            },
            label = "verseModeSlide"
        ) { mode ->
            if (mode == ReadingMode.PARALLEL) {
                Column {
                    if (verse.verseNumber > 0 && settings.showVerseNumbers) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 5.dp)
                        ) {
                            Text(
                                text = "Στίχος ${verse.verseNumber}",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent
                            )
                            if (isBookmarked) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = "Αποθηκευμένος στίχος",
                                    tint = palette.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (settings.parallelShowOriginal && verse.lxxText.isNotBlank()) {
                            Text(
                                text = verse.lxxText,
                                fontFamily = bodyFont,
                                fontStyle = FontStyle.Italic,
                                fontSize = (settings.fontSizeSp * 0.92f).sp,
                                lineHeight = (settings.fontSizeSp * 0.92f * settings.lineHeightMultiplier).sp,
                                textAlign = align,
                                color = palette.secondaryInk
                            )
                        }
                        if (settings.parallelShowKolitsaras && verse.kolitsarasText.isNotBlank()) {
                            ParallelCommentaryBlock(
                                label = "ΚΟΛΙΤΣΑΡΑΣ",
                                text = verse.kolitsarasText,
                                settings = settings,
                                accentLabel = true
                            )
                        }
                        if (settings.parallelShowTrempelas && verse.trempelasText.isNotBlank()) {
                            ParallelCommentaryBlock(
                                label = "ΤΡΕΜΠΕΛΑΣ",
                                text = verse.trempelasText,
                                settings = settings,
                                accentLabel = false
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider.copy(alpha = 0.6f))
                }
            } else {
                val content = verse.textFor(mode)
                    .ifBlank { verse.lxxText }
                val annotated = buildAnnotatedString {
                    if (verse.verseNumber > 0 && settings.showVerseNumbers) {
                        withStyle(
                            SpanStyle(
                                fontFamily = InterFontFamily,
                                fontSize = (settings.fontSizeSp * 0.68f).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent,
                                baselineShift = BaselineShift.Superscript
                            )
                        ) {
                            append("${verse.verseNumber}\u2009 ")
                        }
                    }
                    append(content)
                }

                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = annotated,
                        fontFamily = bodyFont,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        textAlign = align,
                        color = palette.ink,
                        modifier = Modifier.weight(1f)
                    )
                    if (isBookmarked) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = "Σελιδοδείκτης",
                            tint = palette.accent,
                            modifier = Modifier
                                .padding(start = 6.dp, top = 5.dp)
                                .size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParallelCommentaryBlock(
    label: String,
    text: String,
    settings: ReaderSettings,
    accentLabel: Boolean
) {
    val palette = LocalReadingPalette.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 10.5.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (accentLabel) palette.accent else palette.secondaryInk
        )
        Text(
            text = text,
            fontFamily = settings.fontFamily.toFontFamily(),
            fontSize = settings.fontSizeSp.sp,
            lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
            textAlign = if (settings.textAlignJustify) TextAlign.Justify else TextAlign.Start,
            color = palette.ink
        )
    }
}

@Composable
private fun ChapterFooterNav(
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    val palette = LocalReadingPalette.current
    Spacer(Modifier.height(24.dp))
    HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasPrevious) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPrevious)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = palette.secondaryInk,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "Προηγούμενο",
                    fontFamily = InterFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.ink
                )
            }
        } else {
            Spacer(Modifier.width(1.dp))
        }

        if (hasNext) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onNext)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Επόμενο",
                    fontFamily = InterFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VerseActionSheet(
    bookTitle: String,
    verse: Verse,
    activeMode: ReadingMode,
    isBookmarked: Boolean,
    onDismiss: () -> Unit,
    onToggleBookmark: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val palette = LocalReadingPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$bookTitle ${verse.chapter}:${verse.verseNumber}",
                    fontFamily = LiterataFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                    color = palette.ink
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Σελιδοδείκτης",
                            tint = if (isBookmarked) palette.accent else palette.ink
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Αντιγραφή", tint = palette.ink)
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Outlined.Share, contentDescription = "Κοινοποίηση", tint = palette.ink)
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)

            Text(
                text = "Σύγκριση ερμηνειών",
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.secondaryInk
            )

            if (verse.kolitsarasText.isNotBlank()) {
                ComparisonCard(
                    title = "Ερμηνεία Ιω. Κολιτσάρα",
                    body = verse.kolitsarasText,
                    highlighted = activeMode == ReadingMode.KOLITSARAS
                )
            }
            if (verse.trempelasText.isNotBlank()) {
                ComparisonCard(
                    title = "Ερμηνεία Π. Τρεμπέλα",
                    body = verse.trempelasText,
                    highlighted = activeMode == ReadingMode.TREMPELAS
                )
            }
            if (verse.lxxText.isNotBlank()) {
                ComparisonCard(
                    title = "Πρωτότυπο (Ο΄)",
                    body = verse.lxxText,
                    highlighted = activeMode == ReadingMode.ORIGINAL,
                    italic = true
                )
            }
        }
    }
}

@Composable
private fun ComparisonCard(
    title: String,
    body: String,
    highlighted: Boolean,
    italic: Boolean = false
) {
    val palette = LocalReadingPalette.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) palette.highlightSurface.copy(alpha = 0.65f) else palette.surface,
        border = BorderStroke(0.5.dp, if (highlighted) palette.accent.copy(alpha = 0.4f) else palette.divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) palette.accent else palette.secondaryInk
            )
            Text(
                text = body,
                fontFamily = LiterataFontFamily,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                fontSize = 15.5.sp,
                lineHeight = 24.sp,
                color = palette.ink
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickBookSelectorSheet(
    books: List<Book>,
    currentBookId: Int?,
    onDismiss: () -> Unit,
    onSelectBook: (Book) -> Unit
) {
    val palette = LocalReadingPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        contentColor = palette.ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Επιλογή βιβλίου",
                fontFamily = LiterataFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
                color = palette.ink
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(books, key = { it.id }) { b ->
                    val selected = b.id == currentBookId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) palette.highlightSurface else Color.Transparent)
                            .clickable { onSelectBook(b) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${b.sortOrder}. ${b.title}",
                            fontFamily = LiterataFontFamily,
                            fontSize = 16.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.accent else palette.ink
                        )
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Αγία Γραφή", text))
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Κοινοποίηση στίχου"))
}

@Preview(showBackground = true)
@Composable
private fun ReaderScreenPreview() {
    OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
        val sampleBook = Book(1, "genesis", "Γένεσις", "Γένεσις", BookCategory.HISTORICAL, 1, 50, "Εισαγωγή")
        val verses = listOf(
            Verse(
                id = 1,
                bookId = 1,
                chapter = 1,
                verseNumber = 1,
                lxxText = "Ἐν ἀρχῇ ἐποίησεν ὁ Θεὸς τὸν οὐρανὸν καὶ τὴν γῆν.",
                kolitsarasText = "Κατ' ἀρχὰς ὁ ἀπειροτέλειος Θεὸς ἐδημιούργησεν ἐκ τοῦ μηδενὸς τὸ σύμπαν, τὸν οὐρανὸν καὶ τὴν γῆν.",
                trempelasText = "Ὅταν ἦλθεν ἡ κατάλληλος ὥρα νὰ δημιουργηθῇ ἀπὸ τὸ μηδὲν ὁ ὑλικὸς κόσμος..."
            ),
            Verse(
                id = 2,
                bookId = 1,
                chapter = 1,
                verseNumber = 2,
                lxxText = "Ἡ δὲ γῆ ἦν ἀόρατος καὶ ἀκατασκεύαστος, καὶ σκότος ἐπάνω τῆς ἀβύσσου.",
                kolitsarasText = "Ἡ γῆ ἦτο ἀόρατος, ἀδιαμόρφωτος καὶ ἀπρόσφορος διὰ τὸν ζωϊκὸν καὶ φυτικὸν κόσμον.",
                trempelasText = "Ἡ δὲ γῆ, ὄχι ὅπως τὴν βλέπομεν σήμερον, ἀλλ' ἐκεῖνο τὸ πρωτόγονον χάος..."
            )
        )
        ReaderScreen(
            uiState = ReaderUiState(isLoading = false, currentBook = sampleBook, currentChapter = 1, verses = verses),
            books = listOf(sampleBook),
            settings = ReaderSettings(),
            bookmarkedVerses = setOf(1),
            chromeVisible = true,
            onChromeVisibilityChange = {},
            onReadingModeChange = {},
            onOpenBookChapter = { _, _ -> },
            onPreviousChapter = {},
            onNextChapter = {},
            hasPreviousChapter = false,
            hasNextChapter = true,
            onToggleBookmark = {},
            onVisibleVerseChanged = {},
            onClearTargetScroll = {},
            onOpenTextOptions = {}
        )
    }
}
