package gr.bibles.oldtestament.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import gr.bibles.oldtestament.BuildConfig
import gr.bibles.oldtestament.data.AccentOption
import gr.bibles.oldtestament.data.BibleDatabase
import gr.bibles.oldtestament.data.Book
import gr.bibles.oldtestament.data.BookmarkEntity
import gr.bibles.oldtestament.data.ReaderSettings
import gr.bibles.oldtestament.data.ReadingFont
import gr.bibles.oldtestament.data.ReadingHistoryEntity
import gr.bibles.oldtestament.data.ReadingMode
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.data.SearchResult
import gr.bibles.oldtestament.data.SearchScope
import gr.bibles.oldtestament.data.UserDatabase
import gr.bibles.oldtestament.data.UserPreferences
import gr.bibles.oldtestament.data.Verse
import gr.bibles.oldtestament.data.VerseDividerStyle
import gr.bibles.oldtestament.ui.components.stripInlineBold
import gr.bibles.oldtestament.updater.AppUpdater
import gr.bibles.oldtestament.updater.ReleaseInfo
import gr.bibles.oldtestament.updater.UpdateState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReaderUiState(
    val isLoading: Boolean = true,
    val currentBook: Book? = null,
    val currentChapter: Int = 1,
    val targetScrollVerse: Int? = null,
    val navigationSeq: Long = 0L,
    val verses: List<Verse> = emptyList()
)

data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val filterBookId: Int? = null,
    val isSearching: Boolean = false,
    val results: List<SearchResult> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val bibleDb = BibleDatabase(application)
    private val prefs = UserPreferences(application)
    private val userDb = UserDatabase.getInstance(application)
    private val bookmarkDao = userDb.bookmarkDao()
    private val historyDao = userDb.historyDao()
    val updater = AppUpdater(application)

    val settings: StateFlow<ReaderSettings> = prefs.settings.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        ReaderSettings()
    )

    private val _books = MutableStateFlow<List<Book>>(emptyList())
    val books: StateFlow<List<Book>> = _books.asStateFlow()

    private val _readerState = MutableStateFlow(ReaderUiState())
    val readerState: StateFlow<ReaderUiState> = _readerState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _autoUpdatePrompt = MutableStateFlow<ReleaseInfo?>(null)
    val autoUpdatePrompt: StateFlow<ReleaseInfo?> = _autoUpdatePrompt.asStateFlow()

    val bookmarks: StateFlow<List<BookmarkEntity>> = bookmarkDao.observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val readingHistory: StateFlow<List<ReadingHistoryEntity>> = historyDao.observeRecent().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    @Suppress("OPT_IN_USAGE")
    val chapterBookmarkedVerses: StateFlow<Set<Int>> = _readerState
        .flatMapLatest { state ->
            val bookId = state.currentBook?.id ?: 1
            bookmarkDao.observeChapterBookmarkedVerses(bookId, state.currentChapter)
        }
        .let { flow ->
            val out = MutableStateFlow<Set<Int>>(emptySet())
            viewModelScope.launch {
                flow.collect { out.value = it.toSet() }
            }
            out.asStateFlow()
        }

    private var searchJob: Job? = null
    private var updateJob: Job? = null
    private var backgroundUpdateJob: Job? = null
    private var lastBackgroundCheckMs: Long = 0L
    private var chapterNavigationCounter: Long = 0L

    init {
        viewModelScope.launch {
            val loadedBooks = bibleDb.getAllBooks()
            _books.value = loadedBooks
            val initial = prefs.settings.first()
            openChapter(
                bookId = initial.lastBookId,
                chapter = initial.lastChapter,
                scrollToVerse = initial.lastVerse,
                recordHistory = false
            )
        }
    }

    fun checkUpdatesInBackground() {
        if (backgroundUpdateJob?.isActive == true) return
        if (_autoUpdatePrompt.value != null) return
        val currentUiUpdateState = _updateState.value
        if (currentUiUpdateState is UpdateState.Checking ||
            currentUiUpdateState is UpdateState.Downloading ||
            currentUiUpdateState is UpdateState.ReadyToInstall
        ) {
            return
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        if (lastBackgroundCheckMs > 0L && nowElapsed - lastBackgroundCheckMs < SESSION_CHECK_COOLDOWN_MS) {
            return
        }
        lastBackgroundCheckMs = nowElapsed

        backgroundUpdateJob = viewModelScope.launch {
            runCatching {
                val current = prefs.settings.first()
                if (!current.autoCheckUpdates) return@runCatching
                val repo = current.githubRepoOverride.trim().ifBlank { BuildConfig.GITHUB_REPO }.trim()
                if (repo.isBlank() || !repo.contains('/')) return@runCatching

                updater.checkForUpdate(repo).collect { state ->
                    when (state) {
                        is UpdateState.Available -> {
                            _updateState.value = state
                            prefs.setLastUpdateCheckMs(System.currentTimeMillis())
                            if (state.release.tagName != current.dismissedUpdateTag) {
                                _autoUpdatePrompt.value = state.release
                            }
                        }
                        UpdateState.UpToDate -> {
                            prefs.setLastUpdateCheckMs(System.currentTimeMillis())
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    fun openChapter(
        bookId: Int,
        chapter: Int,
        scrollToVerse: Int? = null,
        switchMode: ReadingMode? = null,
        recordHistory: Boolean = true
    ) {
        viewModelScope.launch {
            val bookList = _books.value.ifEmpty {
                bibleDb.getAllBooks().also { _books.value = it }
            }
            val book = bookList.firstOrNull { it.id == bookId } ?: bookList.firstOrNull() ?: return@launch
            val safeChapter = chapter.coerceIn(1, book.chapterCount.coerceAtLeast(1))

            if (switchMode != null) {
                prefs.setReadingMode(switchMode)
            }

            _readerState.value = _readerState.value.copy(isLoading = true)
            val verses = bibleDb.getChapterVerses(book.id, safeChapter)
            chapterNavigationCounter++
            _readerState.value = ReaderUiState(
                isLoading = false,
                currentBook = book,
                currentChapter = safeChapter,
                targetScrollVerse = scrollToVerse,
                navigationSeq = chapterNavigationCounter,
                verses = verses
            )

            if (recordHistory) {
                val savedVerse = scrollToVerse ?: 1
                prefs.setLastPosition(book.id, safeChapter, savedVerse)
                prefs.setHasStartedReading(true)
                historyDao.upsert(
                    ReadingHistoryEntity(
                        bookId = book.id,
                        bookTitle = book.title,
                        chapter = safeChapter,
                        verse = savedVerse
                    )
                )
            }
        }
    }

    fun clearTargetScrollVerse() {
        _readerState.value = _readerState.value.copy(targetScrollVerse = null)
    }

    fun updateVisibleVerse(verseNumber: Int) {
        val state = _readerState.value
        val book = state.currentBook ?: return
        viewModelScope.launch {
            prefs.setLastPosition(book.id, state.currentChapter, verseNumber)
        }
    }

    fun goNextChapter() {
        val state = _readerState.value
        val book = state.currentBook ?: return
        if (state.currentChapter < book.chapterCount) {
            openChapter(book.id, state.currentChapter + 1, scrollToVerse = 1)
        } else {
            val idx = _books.value.indexOfFirst { it.id == book.id }
            if (idx in 0 until _books.value.lastIndex) {
                openChapter(_books.value[idx + 1].id, 1, scrollToVerse = 1)
            }
        }
    }

    fun goPreviousChapter() {
        val state = _readerState.value
        val book = state.currentBook ?: return
        if (state.currentChapter > 1) {
            openChapter(book.id, state.currentChapter - 1, scrollToVerse = 1)
        } else {
            val idx = _books.value.indexOfFirst { it.id == book.id }
            if (idx > 0) {
                val prevBook = _books.value[idx - 1]
                openChapter(prevBook.id, prevBook.chapterCount, scrollToVerse = 1)
            }
        }
    }

    fun hasPreviousChapter(): Boolean {
        val state = _readerState.value
        val book = state.currentBook ?: return false
        return state.currentChapter > 1 || _books.value.indexOfFirst { it.id == book.id } > 0
    }

    fun hasNextChapter(): Boolean {
        val state = _readerState.value
        val book = state.currentBook ?: return false
        val idx = _books.value.indexOfFirst { it.id == book.id }
        return state.currentChapter < book.chapterCount || (idx in 0 until _books.value.lastIndex)
    }

    fun setReadingMode(mode: ReadingMode) = viewModelScope.launch { prefs.setReadingMode(mode) }
    fun setTheme(theme: ReadingTheme) = viewModelScope.launch { prefs.setTheme(theme) }
    fun setFollowSystemTheme(follow: Boolean) = viewModelScope.launch { prefs.setFollowSystemTheme(follow) }
    fun setAutoLightTheme(theme: ReadingTheme) = viewModelScope.launch { prefs.setAutoLightTheme(theme) }
    fun setAutoDarkTheme(theme: ReadingTheme) = viewModelScope.launch { prefs.setAutoDarkTheme(theme) }
    fun setAccentOption(option: AccentOption) = viewModelScope.launch { prefs.setAccentOption(option) }
    fun setFontFamily(font: ReadingFont) = viewModelScope.launch { prefs.setFontFamily(font) }
    fun setFontSize(sizeSp: Float) = viewModelScope.launch { prefs.setFontSize(sizeSp) }
    fun setLineHeight(mult: Float) = viewModelScope.launch { prefs.setLineHeight(mult) }
    fun setJustify(justify: Boolean) = viewModelScope.launch { prefs.setJustify(justify) }
    fun setShowVerseNumbers(show: Boolean) = viewModelScope.launch { prefs.setShowVerseNumbers(show) }
    fun setUseGreekChapterNumerals(useGreek: Boolean) =
        viewModelScope.launch { prefs.setUseGreekChapterNumerals(useGreek) }
    fun setVerseDividerStyle(style: VerseDividerStyle) =
        viewModelScope.launch { prefs.setVerseDividerStyle(style) }
    fun setKeepScreenOn(keepOn: Boolean) = viewModelScope.launch { prefs.setKeepScreenOn(keepOn) }
    fun setParallelVisibility(orig: Boolean, kol: Boolean, trem: Boolean) =
        viewModelScope.launch { prefs.setParallelVisibility(orig, kol, trem) }
    fun setGithubRepoOverride(repo: String) =
        viewModelScope.launch { prefs.setGithubRepoOverride(repo) }
    fun setAutoCheckUpdates(enabled: Boolean) =
        viewModelScope.launch { prefs.setAutoCheckUpdates(enabled) }
    fun dismissAutoUpdatePrompt() {
        val tag = _autoUpdatePrompt.value?.tagName
        _autoUpdatePrompt.value = null
        if (!tag.isNullOrBlank()) {
            viewModelScope.launch { prefs.setDismissedUpdateTag(tag) }
        }
    }

    fun toggleBookmark(verse: Verse) {
        val book = _readerState.value.currentBook ?: return
        val isSaved = chapterBookmarkedVerses.value.contains(verse.verseNumber)
        val mode = settings.value.readingMode
        viewModelScope.launch {
            if (isSaved) {
                bookmarkDao.deleteByLocation(book.id, verse.chapter, verse.verseNumber)
            } else {
                val snippet = stripInlineBold(verse.textFor(mode).ifBlank { verse.lxxText }).take(180)
                bookmarkDao.upsert(
                    BookmarkEntity(
                        bookId = book.id,
                        bookTitle = book.title,
                        chapter = verse.chapter,
                        verse = verse.verseNumber,
                        readingMode = mode.name,
                        snippet = snippet
                    )
                )
            }
        }
    }

    fun removeBookmark(id: Long) = viewModelScope.launch { bookmarkDao.deleteById(id) }
    fun clearHistory() = viewModelScope.launch { historyDao.clearAll() }

    fun updateSearchQuery(query: String) {
        _searchState.value = _searchState.value.copy(query = query)
        triggerSearch()
    }

    fun updateSearchScope(scope: SearchScope) {
        _searchState.value = _searchState.value.copy(scope = scope)
        triggerSearch()
    }

    fun updateSearchBookFilter(bookId: Int?) {
        _searchState.value = _searchState.value.copy(filterBookId = bookId)
        triggerSearch()
    }

    private fun triggerSearch() {
        searchJob?.cancel()
        val current = _searchState.value
        if (current.query.trim().length < 2) {
            _searchState.value = current.copy(isSearching = false, results = emptyList())
            return
        }
        searchJob = viewModelScope.launch {
            delay(220)
            _searchState.value = _searchState.value.copy(isSearching = true)
            val hits = bibleDb.searchVerses(
                rawQuery = _searchState.value.query,
                scope = _searchState.value.scope,
                bookIdFilter = _searchState.value.filterBookId
            )
            _searchState.value = _searchState.value.copy(isSearching = false, results = hits)
        }
    }

    fun effectiveGithubRepo(): String {
        val override = settings.value.githubRepoOverride.trim()
        return override.ifBlank { BuildConfig.GITHUB_REPO }
    }

    fun checkForUpdates() {
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            runCatching {
                updater.checkForUpdate(effectiveGithubRepo()).collect { _updateState.value = it }
            }.onFailure { err ->
                _updateState.value = UpdateState.Error(err.localizedMessage ?: "Σφάλμα δικτύου.")
            }
        }
    }

    fun downloadUpdate(release: ReleaseInfo) {
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            runCatching {
                updater.downloadAndVerify(release).collect { _updateState.value = it }
            }.onFailure { err ->
                _updateState.value = UpdateState.Error(err.localizedMessage ?: "Σφάλμα λήψης.")
            }
        }
    }

    fun resetUpdateState() {
        _updateState.value = UpdateState.Idle
    }

    companion object {
        private const val SESSION_CHECK_COOLDOWN_MS = 60_000L
    }
}
