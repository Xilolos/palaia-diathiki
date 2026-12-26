package gr.bibles.oldtestament

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import gr.bibles.oldtestament.data.Book
import gr.bibles.oldtestament.data.BookCategory
import gr.bibles.oldtestament.data.BookmarkEntity
import gr.bibles.oldtestament.data.ReaderSettings
import gr.bibles.oldtestament.data.ReadingHistoryEntity
import gr.bibles.oldtestament.data.ReadingMode
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.data.SearchResult
import gr.bibles.oldtestament.data.SearchScope
import gr.bibles.oldtestament.data.Verse
import gr.bibles.oldtestament.data.VerseDividerStyle
import gr.bibles.oldtestament.ui.ReaderUiState
import gr.bibles.oldtestament.ui.SearchUiState
import gr.bibles.oldtestament.ui.books.BookDetailScreen
import gr.bibles.oldtestament.ui.books.BooksScreen
import gr.bibles.oldtestament.ui.books.ChapterPickerContent
import gr.bibles.oldtestament.ui.components.FloatingNavBar
import gr.bibles.oldtestament.ui.components.NavDestination
import gr.bibles.oldtestament.ui.library.LibraryScreen
import gr.bibles.oldtestament.ui.library.LibraryTab
import gr.bibles.oldtestament.ui.reader.ReaderScreen
import gr.bibles.oldtestament.ui.reader.TextOptionsContent
import gr.bibles.oldtestament.ui.search.SearchScreen
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme
import gr.bibles.oldtestament.updater.UpdateState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ScreenVisualAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleBooks = listOf(
        Book(1, "genesis", "Γένεσις", "Γένεσις", BookCategory.HISTORICAL, 1, 50, "Εισαγωγή..."),
        Book(2, "exodos", "Ἔξοδος", "Έξοδος", BookCategory.HISTORICAL, 2, 40, "Εισαγωγή..."),
        Book(3, "leyitikon", "Λευϊτικόν", "Λευϊτικόν", BookCategory.HISTORICAL, 3, 27, ""),
        Book(25, "psalmoi", "Ψαλμοί", "Ψαλμοί", BookCategory.POETIC, 25, 151, "Εισαγωγή..."),
        Book(27, "paroimiai", "Παροιμίαι Σολομῶντος", "Παροιμίαι", BookCategory.POETIC, 27, 31, "Εισαγωγή..."),
        Book(44, "isaias", "Ἠσαΐας", "Ησαΐας", BookCategory.PROPHETIC, 44, 66, "Εισαγωγή..."),
        Book(24, "makkabaion-4", "Μακκαβαίων Δ΄", "Μακκαβαίων Δ΄", BookCategory.APPENDIX, 50, 18, "Εισαγωγή...")
    )

    private val sampleVerses = listOf(
        Verse(
            id = 1,
            bookId = 1,
            chapter = 1,
            verseNumber = 1,
            lxxText = "Ἐν ἀρχῇ ἐποίησεν ὁ Θεὸς τὸν οὐρανὸν καὶ τὴν γῆν.",
            kolitsarasText = "Κατ' ἀρχὰς ὁ ἀπειροτέλειος Θεὸς ἐδημιούργησεν ἐκ τοῦ μηδενὸς τὸ σύμπαν, τὸν οὐρανὸν καὶ τὴν γῆν.",
            trempelasText = "Ὅταν ἦλθεν ἡ κατάλληλος ὥρα νὰ δημιουργηθῇ ἀπὸ τὸ μηδὲν ὁ ὑλικὸς κόσμος· εἰς τὴν ἀρχὴν ἐκείνην τοῦ χρόνου, ὁ ὁποῖος ἔχει τὴν ἰδίαν ἀρχὴν μὲ τὴν ὑλικὴν δημιουργίαν."
        ),
        Verse(
            id = 2,
            bookId = 1,
            chapter = 1,
            verseNumber = 2,
            lxxText = "Ἡ δὲ γῆ ἦν ἀόρατος καὶ ἀκατασκεύαστος, καὶ σκότος ἐπάνω τῆς ἀβύσσου, καὶ πνεῦμα Θεοῦ ἐπεφέρετο ἐπάνω τοῦ ὕδατος.",
            kolitsarasText = "Ἡ γῆ ἦτο ἀόρατος, ἀδιαμόρφωτος καὶ ἀπρόσφορος διὰ τὸν ζωϊκὸν καὶ φυτικὸν κόσμον· σκοτάδι δὲ ἠπλώνετο ἐπάνω ἀπὸ τὰ ὕδατα ποὺ τὴν ἐσκέπαζον.",
            trempelasText = "Ἡ δὲ γῆ, ὄχι ὅπως τὴν βλέπομεν σήμερον, ἀλλ’ ἐκεῖνο τὸ πρωτόγονον χάος, ἦταν ἀθέατος, ἀδιαμόρφωτος καὶ ἀσχημάτιστος μᾶζα."
        ),
        Verse(
            id = 3,
            bookId = 1,
            chapter = 1,
            verseNumber = 3,
            lxxText = "Καὶ εἶπεν ὁ Θεός· γενηθήτω φῶς. Καὶ ἐγένετο φῶς.",
            kolitsarasText = "Καὶ εἶπεν ὁ Θεός· ἂς γίνῃ φῶς. Καὶ ἀμέσως ἐγέννησε τὸ φῶς.",
            trempelasText = "Καὶ εἶπε τότε μὲ παντοδύναμον πρόσταγμα ὁ Θεός· ἂς γίνῃ φῶς. Καὶ ἀμέσως ἔγινε φῶς."
        ),
        Verse(
            id = 4,
            bookId = 1,
            chapter = 1,
            verseNumber = 4,
            lxxText = "Καὶ εἶδεν ὁ Θεὸς τὸ φῶς, ὅτι καλόν. Καὶ διεχώρισεν ὁ Θεὸς ἀνὰ μέσον τοῦ φωτὸς καὶ ἀνὰ μέσον τοῦ σκότους.",
            kolitsarasText = "Καὶ εἶδεν ὁ Θεὸς τὸ φῶς, ὅτι ἦτο ὡραῖον καὶ τέλειον, καὶ διεχώρισε τὸ φῶς ἀπὸ τὸ σκότος.",
            trempelasText = "Καὶ εἶδεν ὁ Θεὸς τὸ φῶς ὅτι εἶναι ὡραῖον καὶ καλόν, κατάλληλον διὰ τὸν σκοπόν του."
        )
    )

    @Composable
    private fun PhoneShell(
        theme: ReadingTheme,
        navDest: NavDestination? = null,
        content: @Composable () -> Unit
    ) {
        OldTestamentTheme(readingTheme = theme) {
            val palette = LocalReadingPalette.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
                    .padding(top = 24.dp, bottom = 12.dp)
            ) {
                content()
                if (navDest != null) {
                    FloatingNavBar(
                        current = navDest,
                        visible = true,
                        onSelect = {},
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }

    @Test
    fun captureReaderKolitsarasPaper() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.PAPER, navDest = NavDestination.READER) {
                ReaderScreen(
                    uiState = ReaderUiState(
                        isLoading = false,
                        currentBook = sampleBooks.first(),
                        currentChapter = 1,
                        verses = sampleVerses
                    ),
                    books = sampleBooks,
                    settings = ReaderSettings(readingMode = ReadingMode.KOLITSARAS, theme = ReadingTheme.PAPER),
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
        composeRule.onRoot().captureRoboImage("src/test/screenshots/reader_kolitsaras_paper.png")
    }

    @Test
    fun captureReaderParallelSepia() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.SEPIA, navDest = NavDestination.READER) {
                ReaderScreen(
                    uiState = ReaderUiState(
                        isLoading = false,
                        currentBook = sampleBooks.first(),
                        currentChapter = 1,
                        verses = sampleVerses
                    ),
                    books = sampleBooks,
                    settings = ReaderSettings(readingMode = ReadingMode.PARALLEL, theme = ReadingTheme.SEPIA),
                    bookmarkedVerses = setOf(2),
                    chromeVisible = true,
                    onChromeVisibilityChange = {},
                    onReadingModeChange = {},
                    onOpenBookChapter = { _, _ -> },
                    onPreviousChapter = {},
                    onNextChapter = {},
                    hasPreviousChapter = true,
                    hasNextChapter = true,
                    onToggleBookmark = {},
                    onVisibleVerseChanged = {},
                    onClearTargetScroll = {},
                    onOpenTextOptions = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/reader_parallel_sepia.png")
    }

    @Test
    fun captureReaderNight() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.NIGHT, navDest = NavDestination.READER) {
                ReaderScreen(
                    uiState = ReaderUiState(
                        isLoading = false,
                        currentBook = sampleBooks[3],
                        currentChapter = 22,
                        verses = sampleVerses
                    ),
                    books = sampleBooks,
                    settings = ReaderSettings(readingMode = ReadingMode.TREMPELAS, theme = ReadingTheme.NIGHT),
                    bookmarkedVerses = emptySet(),
                    chromeVisible = true,
                    onChromeVisibilityChange = {},
                    onReadingModeChange = {},
                    onOpenBookChapter = { _, _ -> },
                    onPreviousChapter = {},
                    onNextChapter = {},
                    hasPreviousChapter = true,
                    hasNextChapter = true,
                    onToggleBookmark = {},
                    onVisibleVerseChanged = {},
                    onClearTargetScroll = {},
                    onOpenTextOptions = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/reader_night.png")
    }

    @Test
    fun captureTextOptionsSheet() {
        composeRule.setContent {
            OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
                val palette = LocalReadingPalette.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        color = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextOptionsContent(
                            settings = ReaderSettings(readingMode = ReadingMode.PARALLEL),
                            onThemeChange = {},
                            onFontChange = {},
                            onFontSizeChange = {},
                            onLineHeightChange = {},
                            onJustifyChange = {},
                            onShowVerseNumbersChange = {},
                            onKeepScreenOnChange = {},
                            onParallelVisibilityChange = { _, _, _ -> }
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/text_options_sheet.png")
    }

    @Test
    fun captureBooksScreen() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.PAPER, navDest = NavDestination.BOOKS) {
                BooksScreen(
                    books = sampleBooks,
                    currentBook = sampleBooks.first(),
                    currentChapter = 4,
                    showContinueReading = false,
                    hasPreviousChapter = true,
                    hasNextChapter = true,
                    onContinueReading = {},
                    onPreviousChapter = {},
                    onNextChapter = {},
                    onOpenBookDetail = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/books_screen.png")
    }

    @Test
    fun captureSearchScreen() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.PAPER, navDest = NavDestination.SEARCH) {
                SearchScreen(
                    uiState = SearchUiState(
                        query = "εν αρχη",
                        scope = SearchScope.ALL,
                        results = listOf(
                            SearchResult(
                                verseId = 1,
                                bookId = 1,
                                bookTitle = "Γένεσις",
                                bookShortTitle = "Γένεσις",
                                chapter = 1,
                                verseNumber = 1,
                                matchedText = "Ἐν ἀρχῇ ἐποίησεν ὁ Θεὸς τὸν οὐρανὸν καὶ τὴν γῆν.",
                                matchedMode = ReadingMode.ORIGINAL
                            ),
                            SearchResult(
                                verseId = 2,
                                bookId = 27,
                                bookTitle = "Παροιμίαι Σολομῶντος",
                                bookShortTitle = "Παροιμίαι",
                                chapter = 8,
                                verseNumber = 22,
                                matchedText = "Κύριος ἔκτισέ με ἀρχὴν ὁδῶν αὐτοῦ εἰς ἔργα αὐτοῦ.",
                                matchedMode = ReadingMode.KOLITSARAS
                            )
                        )
                    ),
                    books = sampleBooks,
                    onQueryChange = {},
                    onScopeChange = {},
                    onBookFilterChange = {},
                    onResultClick = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/search_screen.png")
    }

    @Test
    fun captureLibraryBookmarks() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.PAPER, navDest = NavDestination.LIBRARY) {
                LibraryScreen(
                    bookmarks = listOf(
                        BookmarkEntity(
                            id = 1,
                            bookId = 25,
                            bookTitle = "Ψαλμοί",
                            chapter = 22,
                            verse = 1,
                            readingMode = ReadingMode.KOLITSARAS.name,
                            snippet = "Ὁ Κύριος εἶναι ὁ ποιμήν μου καὶ τίποτε δὲν θὰ μοῦ λείψῃ."
                        )
                    ),
                    history = listOf(
                        ReadingHistoryEntity(id = 1, bookId = 1, bookTitle = "Γένεσις", chapter = 1, verse = 1)
                    ),
                    settings = ReaderSettings(),
                    effectiveGithubRepo = "Xilolos/palaia-diathiki",
                    updateState = UpdateState.UpToDate,
                    onOpenBookmark = {},
                    onDeleteBookmark = {},
                    onOpenHistory = {},
                    onClearHistory = {},
                    onThemeChange = {},
                    onFontChange = {},
                    onFontSizeChange = {},
                    onLineHeightChange = {},
                    onJustifyChange = {},
                    onShowVerseNumbersChange = {},
                    onKeepScreenOnChange = {},
                    onParallelVisibilityChange = { _, _, _ -> },
                    onSaveGithubRepo = {},
                    onAutoCheckUpdatesChange = {},
                    onCheckUpdates = {},
                    onDownloadUpdate = {},
                    onInstallApk = {},
                    initialTab = LibraryTab.SAVED
                )
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/library_bookmarks.png")
    }

    @Test
    fun captureLibrarySettings() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.PAPER, navDest = NavDestination.LIBRARY) {
                LibraryScreen(
                    bookmarks = emptyList(),
                    history = emptyList(),
                    settings = ReaderSettings(),
                    effectiveGithubRepo = "Xilolos/palaia-diathiki",
                    updateState = UpdateState.UpToDate,
                    onOpenBookmark = {},
                    onDeleteBookmark = {},
                    onOpenHistory = {},
                    onClearHistory = {},
                    onThemeChange = {},
                    onFontChange = {},
                    onFontSizeChange = {},
                    onLineHeightChange = {},
                    onJustifyChange = {},
                    onShowVerseNumbersChange = {},
                    onKeepScreenOnChange = {},
                    onParallelVisibilityChange = { _, _, _ -> },
                    onSaveGithubRepo = {},
                    onAutoCheckUpdatesChange = {},
                    onCheckUpdates = {},
                    onDownloadUpdate = {},
                    onInstallApk = {},
                    initialTab = LibraryTab.UPDATES
                )
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/library_settings.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h412dp-land-xxhdpi")
    fun captureReaderLandscapeKolitsarasWithLxx() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.PAPER, navDest = NavDestination.READER) {
                ReaderScreen(
                    uiState = ReaderUiState(
                        isLoading = false,
                        currentBook = sampleBooks.first(),
                        currentChapter = 1,
                        verses = sampleVerses
                    ),
                    books = sampleBooks,
                    settings = ReaderSettings(readingMode = ReadingMode.KOLITSARAS, theme = ReadingTheme.PAPER),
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
        composeRule.onRoot().captureRoboImage("src/test/screenshots/reader_landscape_split.png")
    }

    @Test
    fun captureChapterPickerGrid() {
        composeRule.setContent {
            OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
                val palette = LocalReadingPalette.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        color = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ChapterPickerContent(
                            book = sampleBooks[3],
                            currentChapter = 22,
                            onSelectChapter = {},
                            onOpenIntro = null
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/chapter_picker_grid.png")
    }

    private fun genesisWithLongIntro(): Book = sampleBooks.first().copy(
        introText = "Τὸ βιβλίον τῆς Γενέσεως ἐπιγράφεται οὕτως ἐκ τῆς ἀρχικῆς του ἀφηγήσεως περὶ τῆς δημιουργίας τοῦ κόσμου καὶ τοῦ ἀνθρώπου.\n\n" +
            "Συγγραφεὺς ὑπῆρξεν ὁ Μωυσῆς, ὁ ὁποῖος ὑπὸ τοῦ Θεοῦ ἐφωτίσθη νὰ καταγράψῃ τὴν ἱστορίαν τῆς πτώσεως, τῆς ἐπαγγελίας τῆς σωτηρίας καὶ τῆς ἐκλογῆς τῶν πατριαρχῶν Ἀβραάμ, Ἰσαὰκ καὶ Ἰακώβ."
    )

    @Test
    fun captureBookDetailCollapsed() {
        composeRule.setContent {
            OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
                BookDetailScreen(
                    book = genesisWithLongIntro(),
                    currentChapter = 3,
                    onBack = {},
                    onSelectChapter = {},
                    initialIntroExpanded = false
                )
            }
        }
        Thread.sleep(150)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/book_detail_collapsed.png")
    }

    @Test
    fun captureBookDetailExpanded() {
        composeRule.setContent {
            OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
                BookDetailScreen(
                    book = genesisWithLongIntro(),
                    currentChapter = 3,
                    onBack = {},
                    onSelectChapter = {},
                    initialIntroExpanded = true
                )
            }
        }
        Thread.sleep(150)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/book_detail_expanded.png")
    }

    @Test
    fun captureBookDetailGreekNumerals() {
        composeRule.setContent {
            OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
                BookDetailScreen(
                    book = genesisWithLongIntro(),
                    currentChapter = 16,
                    onBack = {},
                    onSelectChapter = {},
                    initialIntroExpanded = false,
                    useGreekChapterNumerals = true
                )
            }
        }
        Thread.sleep(150)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/book_detail_greek.png")
    }

    @Test
    fun captureChapterPickerGreekPsalms() {
        composeRule.setContent {
            OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
                val palette = LocalReadingPalette.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        color = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ChapterPickerContent(
                            book = sampleBooks[3],
                            currentChapter = 96,
                            onSelectChapter = {},
                            onOpenIntro = null,
                            useGreekChapterNumerals = true
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/chapter_picker_greek_psalms.png")
    }

    @Test
    fun captureReaderAlternatingDividers() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.PAPER, navDest = NavDestination.READER) {
                ReaderScreen(
                    uiState = ReaderUiState(
                        isLoading = false,
                        currentBook = sampleBooks.first(),
                        currentChapter = 1,
                        verses = sampleVerses
                    ),
                    books = sampleBooks,
                    settings = ReaderSettings(
                        readingMode = ReadingMode.KOLITSARAS,
                        theme = ReadingTheme.PAPER,
                        verseDividerStyle = VerseDividerStyle.ALTERNATING
                    ),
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
        composeRule.onRoot().captureRoboImage("src/test/screenshots/reader_dividers_alternating.png")
    }

    @Test
    fun captureReaderLineDividers() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.PAPER, navDest = NavDestination.READER) {
                ReaderScreen(
                    uiState = ReaderUiState(
                        isLoading = false,
                        currentBook = sampleBooks.first(),
                        currentChapter = 1,
                        verses = sampleVerses
                    ),
                    books = sampleBooks,
                    settings = ReaderSettings(
                        readingMode = ReadingMode.KOLITSARAS,
                        theme = ReadingTheme.PAPER,
                        verseDividerStyle = VerseDividerStyle.LINES
                    ),
                    bookmarkedVerses = emptySet(),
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
        composeRule.onRoot().captureRoboImage("src/test/screenshots/reader_dividers_lines.png")
    }

    @Test
    fun captureReaderLineDividersAmoled() {
        composeRule.setContent {
            PhoneShell(theme = ReadingTheme.AMOLED, navDest = NavDestination.READER) {
                ReaderScreen(
                    uiState = ReaderUiState(
                        isLoading = false,
                        currentBook = sampleBooks.first(),
                        currentChapter = 1,
                        verses = sampleVerses
                    ),
                    books = sampleBooks,
                    settings = ReaderSettings(
                        readingMode = ReadingMode.KOLITSARAS,
                        theme = ReadingTheme.AMOLED,
                        verseDividerStyle = VerseDividerStyle.LINES
                    ),
                    bookmarkedVerses = emptySet(),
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
        composeRule.onRoot().captureRoboImage("src/test/screenshots/reader_dividers_lines_amoled.png")
    }

    @Test
    fun captureTextOptionsAutoMode() {
        composeRule.setContent {
            OldTestamentTheme(readingTheme = ReadingTheme.SEPIA) {
                val palette = LocalReadingPalette.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        color = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextOptionsContent(
                            settings = ReaderSettings(
                                followSystemTheme = true,
                                autoLightTheme = ReadingTheme.SEPIA,
                                autoDarkTheme = ReadingTheme.AMOLED,
                                verseDividerStyle = VerseDividerStyle.ALTERNATING,
                                readingMode = ReadingMode.PARALLEL
                            ),
                            onThemeChange = {},
                            onFontChange = {},
                            onFontSizeChange = {},
                            onLineHeightChange = {},
                            onJustifyChange = {},
                            onShowVerseNumbersChange = {},
                            onKeepScreenOnChange = {},
                            onParallelVisibilityChange = { _, _, _ -> }
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/text_options_auto_mode.png")
    }
}
