package gr.bibles.oldtestament.ui.search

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.bibles.oldtestament.data.Book
import gr.bibles.oldtestament.data.GreekNormalizer
import gr.bibles.oldtestament.data.SearchResult
import gr.bibles.oldtestament.data.SearchScope
import gr.bibles.oldtestament.ui.SearchUiState
import gr.bibles.oldtestament.ui.components.EditorialLazyScrollbar
import gr.bibles.oldtestament.ui.components.EditorialSearchField
import gr.bibles.oldtestament.ui.components.EditorialUnderlineTabs
import gr.bibles.oldtestament.ui.components.NestedInnerPager
import gr.bibles.oldtestament.ui.components.clearFocusOnTap
import gr.bibles.oldtestament.ui.components.rememberClearFocusOnDrag
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    uiState: SearchUiState,
    books: List<Book>,
    onQueryChange: (String) -> Unit,
    onScopeChange: (SearchScope) -> Unit,
    onBookFilterChange: (Int?) -> Unit,
    onResultClick: (SearchResult) -> Unit
) {
    val palette = LocalReadingPalette.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clearFocusOnDrag = rememberClearFocusOnDrag()
    val scope = rememberCoroutineScope()
    val scopes = SearchScope.entries
    val pagerState = rememberPagerState(
        initialPage = uiState.scope.ordinal,
        pageCount = { scopes.size }
    )
    var lastProgrammaticPage by remember { mutableIntStateOf(-1) }
    var showBookFilterSheet by rememberSaveable { mutableStateOf(false) }
    val selectedBook = remember(books, uiState.filterBookId) {
        books.firstOrNull { it.id == uiState.filterBookId }
    }

    LaunchedEffect(uiState.scope) {
        val target = uiState.scope.ordinal
        if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(target)
        }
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
                    if (page == lastProgrammaticPage) lastProgrammaticPage = -1
                    val newScope = scopes[page]
                    if (newScope != uiState.scope) {
                        onScopeChange(newScope)
                    }
                }
            }
    }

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
                text = "Αναζήτηση",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                color = palette.ink
            )

            EditorialSearchField(
                value = uiState.query,
                onValueChange = onQueryChange,
                placeholder = "Λέξη ή φράση (και χωρίς τόνους)..."
            )
        }

        EditorialUnderlineTabs(
            items = scopes,
            selected = scopes[pagerState.currentPage],
            labelOf = { scopeItem ->
                when (scopeItem) {
                    SearchScope.ALL -> "Όλα"
                    SearchScope.KOLITSARAS -> "Κολιτσάρας"
                    SearchScope.TREMPELAS -> "Τρεμπέλας"
                    SearchScope.ORIGINAL -> "Ο΄"
                }
            },
            onSelect = { scopeItem ->
                lastProgrammaticPage = scopeItem.ordinal
                scope.launch { pagerState.animateScrollToPage(scopeItem.ordinal) }
            },
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        // Quiet inline book filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showBookFilterSheet = true }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Βιβλίο: ${selectedBook?.shortTitle ?: "Όλα"}",
                    fontFamily = InterFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = if (selectedBook != null) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selectedBook != null) palette.accent else palette.secondaryInk
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Φίλτρο βιβλίου",
                    tint = if (selectedBook != null) palette.accent else palette.secondaryInk,
                    modifier = Modifier.size(16.dp)
                )
            }

            if (uiState.query.trim().length >= 2 && !uiState.isSearching) {
                Text(
                    text = "${uiState.results.size}${if (uiState.results.size >= 120) "+" else ""} αποτελέσματα",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = palette.secondaryInk
                )
            }
        }

        NestedInnerPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            when {
                uiState.query.trim().length < 2 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp, vertical = 40.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Offline αναζήτηση σε όλη την Παλαιά Διαθήκη",
                                fontFamily = InterFontFamily,
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.ink
                            )
                            Text(
                                text = "Πληκτρολογήστε τουλάχιστον 2 χαρακτήρες (π.χ. «εν αρχη», «ποιμαινει με», «σοφια»). Λειτουργεί χωρίς τόνους σε Ο΄, Κολιτσάρα και Τρεμπέλα.",
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                color = palette.secondaryInk
                            )
                        }
                    }
                }
                uiState.isSearching || page != uiState.scope.ordinal -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.5.dp)
                    }
                }
                uiState.results.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Text(
                            text = "Δεν βρέθηκαν στίχοι για «${uiState.query.trim()}».",
                            fontFamily = InterFontFamily,
                            fontSize = 14.5.sp,
                            color = palette.secondaryInk
                        )
                    }
                }
                else -> {
                    val searchListState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = searchListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(clearFocusOnDrag),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 116.dp)
                        ) {
                            items(uiState.results, key = { "${it.verseId}_${it.matchedMode.name}" }) { item ->
                                SearchResultRow(
                                    result = item,
                                    query = uiState.query,
                                    onClick = {
                                        focusManager.clearFocus(force = true)
                                        keyboardController?.hide()
                                        onResultClick(item)
                                    }
                                )
                            }
                        }
                        EditorialLazyScrollbar(
                            state = searchListState,
                            modifier = Modifier.align(Alignment.CenterEnd),
                            topPadding = 6.dp,
                            bottomPadding = 96.dp
                        )
                    }
                }
            }
        }
    }

    if (showBookFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBookFilterSheet = false },
            containerColor = palette.surfaceElevated,
            contentColor = palette.ink,
            modifier = Modifier
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
            ) {
                Text(
                    text = "Φίλτρο βιβλίου",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = palette.ink
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        val allSelected = uiState.filterBookId == null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (allSelected) palette.highlightSurface else Color.Transparent)
                                .clickable {
                                    onBookFilterChange(null)
                                    showBookFilterSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Όλα τα βιβλία",
                                fontFamily = InterFontFamily,
                                fontSize = 14.5.sp,
                                fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (allSelected) palette.accent else palette.ink
                            )
                        }
                    }
                    items(books, key = { it.id }) { book ->
                        val selected = uiState.filterBookId == book.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) palette.highlightSurface else Color.Transparent)
                                .clickable {
                                    onBookFilterChange(book.id)
                                    showBookFilterSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = if (book.isAppendix) "Παράρτημα · ${book.title}" else "${book.sortOrder}. ${book.title}",
                                fontFamily = InterFontFamily,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) palette.accent else palette.ink
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    result: SearchResult,
    query: String,
    onClick: () -> Unit
) {
    val palette = LocalReadingPalette.current
    val ranges = remember(result.matchedText, query) {
        GreekNormalizer.findHighlightRanges(result.matchedText, query)
    }
    val annotated = remember(result.matchedText, ranges, palette) {
        buildAnnotatedString {
            var cursor = 0
            for (r in ranges) {
                if (r.first < cursor || r.first >= result.matchedText.length) continue
                if (r.first > cursor) {
                    append(result.matchedText.substring(cursor, r.first))
                }
                val endExclusive = (r.last + 1).coerceAtMost(result.matchedText.length)
                withStyle(
                    SpanStyle(
                        background = palette.highlightSurface,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    append(result.matchedText.substring(r.first, endExclusive))
                }
                cursor = endExclusive
            }
            if (cursor < result.matchedText.length) {
                append(result.matchedText.substring(cursor))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${result.bookTitle} ${result.chapter}:${result.verseNumber}",
                    fontFamily = InterFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
                Text(
                    text = result.matchedMode.shortLabel,
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.secondaryInk
                )
            }
            Text(
                text = annotated,
                fontFamily = InterFontFamily,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = palette.ink,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            thickness = 0.5.dp,
            color = palette.divider.copy(alpha = 0.7f)
        )
    }
}
