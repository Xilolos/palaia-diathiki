package gr.bibles.oldtestament.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.bibles.oldtestament.data.ReadingMode
import gr.bibles.oldtestament.ui.books.BooksScreen
import gr.bibles.oldtestament.ui.components.FloatingNavBar
import gr.bibles.oldtestament.ui.components.NavDestination
import gr.bibles.oldtestament.ui.library.LibraryScreen
import gr.bibles.oldtestament.ui.reader.ReaderScreen
import gr.bibles.oldtestament.ui.reader.TextOptionsSheet
import gr.bibles.oldtestament.ui.search.SearchScreen
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LiterataFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme
import gr.bibles.oldtestament.updater.UpdateInstallBus
import gr.bibles.oldtestament.updater.UpdateState

@Composable
fun OldTestamentApp(
    onThemeDarkChanged: (Boolean) -> Unit,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()
    val readerState by viewModel.readerState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.readingHistory.collectAsStateWithLifecycle()
    val chapterBookmarkedVerses by viewModel.chapterBookmarkedVerses.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val autoUpdatePrompt by viewModel.autoUpdatePrompt.collectAsStateWithLifecycle()

    var backStack by rememberSaveable(
        stateSaver = listSaver(
            save = { list -> list.map { it.name } },
            restore = { saved ->
                saved.mapNotNull { runCatching { NavDestination.valueOf(it) }.getOrNull() }
                    .ifEmpty { listOf(NavDestination.BOOKS) }
            }
        )
    ) { mutableStateOf(listOf(NavDestination.BOOKS)) }
    val currentDest = backStack.last()
    var readerChromeVisible by rememberSaveable { mutableStateOf(true) }
    var showTextOptions by rememberSaveable { mutableStateOf(false) }

    fun navigateTo(dest: NavDestination) {
        if (dest == NavDestination.READER) {
            readerChromeVisible = true
        }
        if (dest == currentDest) return
        backStack = if (dest == NavDestination.BOOKS) {
            listOf(NavDestination.BOOKS)
        } else {
            backStack.filterNot { it == dest } + dest
        }
    }

    fun navigateBack() {
        when {
            backStack.size > 1 -> backStack = backStack.dropLast(1)
            currentDest != NavDestination.BOOKS -> backStack = listOf(NavDestination.BOOKS)
        }
    }

    BackHandler(enabled = backStack.size > 1 || currentDest != NavDestination.BOOKS) {
        navigateBack()
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.checkUpdatesInBackground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        UpdateInstallBus.hasActiveCollector = true
        onDispose { UpdateInstallBus.hasActiveCollector = false }
    }

    LaunchedEffect(context) {
        UpdateInstallBus.confirmIntents.collect { confirmIntent ->
            runCatching {
                val activity = context as? Activity
                if (activity != null) {
                    activity.startActivity(confirmIntent)
                } else {
                    confirmIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(confirmIntent)
                }
            }
        }
    }

    val isSystemDark = isSystemInDarkTheme()
    val effectiveTheme = settings.resolveTheme(isSystemDark)

    LaunchedEffect(effectiveTheme) {
        onThemeDarkChanged(effectiveTheme.isDark)
    }

    LaunchedEffect(currentDest) {
        if (currentDest != NavDestination.READER) {
            readerChromeVisible = true
        }
    }

    OldTestamentTheme(
        readingTheme = effectiveTheme,
        accentOption = settings.accentOption
    ) {
        val palette = LocalReadingPalette.current

        LaunchedEffect(palette.background) {
            (context as? Activity)?.window?.decorView?.setBackgroundColor(palette.background.toArgb())
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            when (currentDest) {
                NavDestination.BOOKS -> {
                    BooksScreen(
                        books = books,
                        currentBook = readerState.currentBook,
                        currentChapter = readerState.currentChapter,
                        showContinueReading = settings.hasStartedReading,
                        onContinueReading = { navigateTo(NavDestination.READER) },
                        onSelectBookChapter = { bookId, ch ->
                            viewModel.openChapter(bookId, ch, scrollToVerse = 1)
                            navigateTo(NavDestination.READER)
                        },
                        onSwipeNextTab = { navigateTo(NavDestination.READER) }
                    )
                }

                NavDestination.READER -> {
                    ReaderScreen(
                        uiState = readerState,
                        books = books,
                        settings = settings,
                        bookmarkedVerses = chapterBookmarkedVerses,
                        chromeVisible = readerChromeVisible,
                        onChromeVisibilityChange = { readerChromeVisible = it },
                        onReadingModeChange = viewModel::setReadingMode,
                        onOpenBookChapter = { bookId, ch ->
                            viewModel.openChapter(bookId, ch, scrollToVerse = 1)
                        },
                        onPreviousChapter = viewModel::goPreviousChapter,
                        onNextChapter = viewModel::goNextChapter,
                        hasPreviousChapter = viewModel.hasPreviousChapter(),
                        hasNextChapter = viewModel.hasNextChapter(),
                        onToggleBookmark = viewModel::toggleBookmark,
                        onVisibleVerseChanged = viewModel::updateVisibleVerse,
                        onClearTargetScroll = viewModel::clearTargetScrollVerse,
                        onOpenTextOptions = { showTextOptions = true },
                        onSwipePrevTab = { navigateTo(NavDestination.BOOKS) },
                        onSwipeNextTab = { navigateTo(NavDestination.SEARCH) }
                    )
                }

                NavDestination.SEARCH -> {
                    SearchScreen(
                        uiState = searchState,
                        books = books,
                        onQueryChange = viewModel::updateSearchQuery,
                        onScopeChange = viewModel::updateSearchScope,
                        onBookFilterChange = viewModel::updateSearchBookFilter,
                        onResultClick = { hit ->
                            viewModel.openChapter(
                                bookId = hit.bookId,
                                chapter = hit.chapter,
                                scrollToVerse = hit.verseNumber,
                                switchMode = hit.matchedMode
                            )
                            navigateTo(NavDestination.READER)
                        },
                        onSwipePrevTab = { navigateTo(NavDestination.READER) },
                        onSwipeNextTab = { navigateTo(NavDestination.LIBRARY) }
                    )
                }

                NavDestination.LIBRARY -> {
                    LibraryScreen(
                        bookmarks = bookmarks,
                        history = history,
                        settings = settings,
                        effectiveGithubRepo = viewModel.effectiveGithubRepo(),
                        updateState = updateState,
                        onOpenBookmark = { bm ->
                            val mode = runCatching { ReadingMode.valueOf(bm.readingMode) }.getOrNull()
                            viewModel.openChapter(
                                bookId = bm.bookId,
                                chapter = bm.chapter,
                                scrollToVerse = bm.verse,
                                switchMode = mode
                            )
                            navigateTo(NavDestination.READER)
                        },
                        onDeleteBookmark = viewModel::removeBookmark,
                        onOpenHistory = { entry ->
                            viewModel.openChapter(entry.bookId, entry.chapter, scrollToVerse = entry.verse)
                            navigateTo(NavDestination.READER)
                        },
                        onClearHistory = viewModel::clearHistory,
                        onThemeChange = viewModel::setTheme,
                        onFollowSystemThemeChange = viewModel::setFollowSystemTheme,
                        onAutoDarkThemeChange = viewModel::setAutoDarkTheme,
                        onAccentOptionChange = viewModel::setAccentOption,
                        onFontChange = viewModel::setFontFamily,
                        onFontSizeChange = viewModel::setFontSize,
                        onLineHeightChange = viewModel::setLineHeight,
                        onJustifyChange = viewModel::setJustify,
                        onShowVerseNumbersChange = viewModel::setShowVerseNumbers,
                        onKeepScreenOnChange = viewModel::setKeepScreenOn,
                        onParallelVisibilityChange = viewModel::setParallelVisibility,
                        onSaveGithubRepo = viewModel::setGithubRepoOverride,
                        onAutoCheckUpdatesChange = viewModel::setAutoCheckUpdates,
                        onCheckUpdates = viewModel::checkForUpdates,
                        onDownloadUpdate = viewModel::downloadUpdate,
                        onInstallApk = { file ->
                            val launched = viewModel.updater.installApk(file)
                            if (!launched) {
                                Toast.makeText(
                                    context,
                                    "Ενεργοποιήστε την άδεια εγκατάστασης από άγνωστες πηγές και πατήστε ξανά.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        onSwipePrevTab = { navigateTo(NavDestination.SEARCH) }
                    )
                }
            }

            FloatingNavBar(
                current = currentDest,
                visible = currentDest != NavDestination.READER || readerChromeVisible,
                onSelect = { dest -> navigateTo(dest) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (showTextOptions) {
            TextOptionsSheet(
                settings = settings,
                onDismiss = { showTextOptions = false },
                onThemeChange = viewModel::setTheme,
                onFollowSystemThemeChange = viewModel::setFollowSystemTheme,
                onAutoDarkThemeChange = viewModel::setAutoDarkTheme,
                onAccentOptionChange = viewModel::setAccentOption,
                onFontChange = viewModel::setFontFamily,
                onFontSizeChange = viewModel::setFontSize,
                onLineHeightChange = viewModel::setLineHeight,
                onJustifyChange = viewModel::setJustify,
                onShowVerseNumbersChange = viewModel::setShowVerseNumbers,
                onKeepScreenOnChange = viewModel::setKeepScreenOn,
                onParallelVisibilityChange = viewModel::setParallelVisibility
            )
        }

        autoUpdatePrompt?.let { release ->
            val palette = LocalReadingPalette.current
            AlertDialog(
                onDismissRequest = {
                    if (updateState !is UpdateState.Downloading) {
                        viewModel.dismissAutoUpdatePrompt()
                    }
                },
                containerColor = palette.surfaceElevated,
                titleContentColor = palette.ink,
                textContentColor = palette.ink,
                title = {
                    Text(
                        text = "Νέα έκδοση ${release.tagName}",
                        fontFamily = LiterataFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (release.releaseNotes.isNotBlank()) {
                            Text(
                                text = release.releaseNotes,
                                fontFamily = InterFontFamily,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = palette.secondaryInk
                            )
                        } else {
                            Text(
                                text = "Υπάρχει διαθέσιμη ενημέρωση της εφαρμογής από το GitHub.",
                                fontFamily = InterFontFamily,
                                fontSize = 13.5.sp,
                                color = palette.secondaryInk
                            )
                        }
                        when (val st = updateState) {
                            is UpdateState.Downloading -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Λήψη ενημέρωσης: ${st.progressPercent}%",
                                        fontFamily = InterFontFamily,
                                        fontSize = 13.sp,
                                        color = palette.ink
                                    )
                                    LinearProgressIndicator(
                                        progress = { st.progressPercent / 100f },
                                        color = palette.accent,
                                        trackColor = palette.divider,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            is UpdateState.Error -> {
                                Text(
                                    text = st.message,
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    color = palette.accent
                                )
                            }
                            else -> Unit
                        }
                    }
                },
                confirmButton = {
                    when (val st = updateState) {
                        is UpdateState.Downloading -> Unit
                        is UpdateState.ReadyToInstall -> {
                            TextButton(onClick = {
                                val launched = viewModel.updater.installApk(st.apkFile)
                                if (!launched) {
                                    Toast.makeText(
                                        context,
                                        "Ενεργοποιήστε την άδεια εγκατάστασης από άγνωστες πηγές και πατήστε ξανά.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    viewModel.dismissAutoUpdatePrompt()
                                }
                            }) {
                                Text("Εγκατάσταση", color = palette.accent, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        else -> {
                            TextButton(onClick = { viewModel.downloadUpdate(release) }) {
                                Text("Ενημέρωση τώρα", color = palette.accent, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                },
                dismissButton = {
                    if (updateState !is UpdateState.Downloading) {
                        TextButton(onClick = viewModel::dismissAutoUpdatePrompt) {
                            Text("Αργότερα", color = palette.secondaryInk, fontFamily = InterFontFamily)
                        }
                    }
                }
            )
        }
    }
}
