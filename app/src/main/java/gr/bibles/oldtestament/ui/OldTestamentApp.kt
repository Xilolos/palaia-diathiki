package gr.bibles.oldtestament.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.bibles.oldtestament.data.Book
import gr.bibles.oldtestament.data.BookmarkEntity
import gr.bibles.oldtestament.data.ReaderSettings
import gr.bibles.oldtestament.data.ReadingHistoryEntity
import gr.bibles.oldtestament.data.ReadingMode
import gr.bibles.oldtestament.ui.books.BookDetailScreen
import gr.bibles.oldtestament.ui.books.BooksScreen
import gr.bibles.oldtestament.ui.components.FloatingNavBar
import gr.bibles.oldtestament.ui.components.LocalOuterTabPagerState
import gr.bibles.oldtestament.ui.components.NavDestination
import gr.bibles.oldtestament.ui.components.rememberHaptics
import gr.bibles.oldtestament.ui.library.LibraryScreen
import gr.bibles.oldtestament.ui.reader.ReaderScreen
import gr.bibles.oldtestament.ui.reader.TextOptionsSheet
import gr.bibles.oldtestament.ui.search.SearchScreen
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme
import gr.bibles.oldtestament.updater.UpdateInstallBus
import gr.bibles.oldtestament.updater.UpdateState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun OldTestamentApp(
    onThemeDarkChanged: (Boolean) -> Unit,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()
    val readerState by viewModel.readerState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.readingHistory.collectAsStateWithLifecycle()
    val chapterBookmarkedVerses by viewModel.chapterBookmarkedVerses.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val autoUpdatePrompt by viewModel.autoUpdatePrompt.collectAsStateWithLifecycle()

    val destinations = NavDestination.entries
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
    val mainPagerState = rememberPagerState(
        initialPage = currentDest.ordinal,
        pageCount = { destinations.size }
    )
    var lastProgrammaticMainPage by remember { mutableIntStateOf(-1) }
    var navBarScrollJob by remember { mutableStateOf<Job?>(null) }
    var readerChromeVisible by rememberSaveable { mutableStateOf(true) }
    var showTextOptions by rememberSaveable { mutableStateOf(false) }
    var detailBookId by rememberSaveable { mutableStateOf<Int?>(null) }
    val detailBook = remember(books, detailBookId) {
        detailBookId?.let { id -> books.firstOrNull { it.id == id } }
    }
    var lastRenderedDetailBook by remember { mutableStateOf<Book?>(null) }
    if (detailBook != null) {
        lastRenderedDetailBook = detailBook
    }

    fun dismissKeyboardAndFocus() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun animateToMainPage(targetPage: Int, fromNavBar: Boolean = false) {
        if (mainPagerState.currentPage == targetPage && !mainPagerState.isScrollInProgress) return
        val distance = abs(targetPage - mainPagerState.currentPage).coerceAtLeast(1)
        lastProgrammaticMainPage = targetPage
        navBarScrollJob?.cancel()
        navBarScrollJob = scope.launch {
            if (fromNavBar && distance > 1) {
                val layoutInfo = mainPagerState.layoutInfo
                val pageSizePx = layoutInfo.pageSize + layoutInfo.pageSpacing
                if (pageSizePx > 0) {
                    val currentPos = mainPagerState.currentPage + mainPagerState.currentPageOffsetFraction
                    val deltaPx = (targetPage - currentPos) * pageSizePx
                    mainPagerState.animateScrollBy(
                        value = deltaPx,
                        animationSpec = tween(
                            durationMillis = 220 + 135 * distance,
                            easing = FastOutSlowInEasing
                        )
                    )
                    mainPagerState.scrollToPage(targetPage)
                } else {
                    val step = if (targetPage > mainPagerState.currentPage) 1 else -1
                    var p = mainPagerState.currentPage
                    while (p != targetPage) {
                        p += step
                        mainPagerState.animateScrollToPage(
                            page = p,
                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                        )
                    }
                }
            } else {
                mainPagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = tween(
                        durationMillis = if (fromNavBar) 240 else 250 + 60 * distance,
                        easing = FastOutSlowInEasing
                    )
                )
            }
        }
    }

    // Android 17 Predictive Back zoom-out state (BookDetailScreen & Main Tabs)
    val predictiveCurve = remember { CubicBezierEasing(0.1f, 0.1f, 0f, 1f) }
    val detailBackAnim = remember { Animatable(0f) }
    val detailExitAnim = remember { Animatable(0f) }
    var detailExitFromPredictive by remember { mutableStateOf(false) }
    var detailEnterFromBack by remember { mutableStateOf(false) }
    var detailBackEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var detailTouchDeltaY by remember { mutableFloatStateOf(0f) }

    val mainBackAnim = remember { Animatable(0f) }
    val mainExitAnim = remember { Animatable(0f) }
    var mainBackExiting by remember { mutableStateOf(false) }
    var mainBackPreviewBookId by remember { mutableStateOf<Int?>(null) }
    var mainBackPreviewTab by remember { mutableStateOf<NavDestination?>(null) }
    var mainBackEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var mainTouchDeltaY by remember { mutableFloatStateOf(0f) }

    fun navigateTo(dest: NavDestination, fromNavBar: Boolean = false) {
        dismissKeyboardAndFocus()
        if (dest == NavDestination.READER) {
            readerChromeVisible = true
        }
        detailExitFromPredictive = false
        detailEnterFromBack = false
        detailBookId = null
        if (dest != currentDest) {
            backStack = if (dest == NavDestination.BOOKS) {
                listOf(NavDestination.BOOKS)
            } else {
                backStack.filterNot { it == dest } + dest
            }
        }
        animateToMainPage(dest.ordinal, fromNavBar = fromNavBar)
    }

    LaunchedEffect(mainPagerState) {
        snapshotFlow { mainPagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling) {
                    dismissKeyboardAndFocus()
                }
            }
    }

    LaunchedEffect(mainPagerState) {
        var previousPage = mainPagerState.settledPage
        snapshotFlow { mainPagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page != previousPage) {
                    previousPage = page
                    dismissKeyboardAndFocus()
                    val wasProgrammatic = (page == lastProgrammaticMainPage)
                    if (wasProgrammatic) {
                        lastProgrammaticMainPage = -1
                    } else {
                        val swipedDest = destinations[page]
                        if (swipedDest == NavDestination.READER) {
                            readerChromeVisible = true
                        }
                        if (swipedDest != backStack.last()) {
                            backStack = if (swipedDest == NavDestination.BOOKS) {
                                listOf(NavDestination.BOOKS)
                            } else {
                                backStack.filterNot { it == swipedDest } + swipedDest
                            }
                        }
                    }
                }
            }
    }

    // Predictive Back for main tabs (zoom out revealing live destination screen underneath)
    PredictiveBackHandler(enabled = detailBook == null && (backStack.size > 1 || currentDest != NavDestination.BOOKS)) { progressFlow ->
        var startY = Float.NaN
        val previewIsReaderToBook = (currentDest == NavDestination.READER && readerState.currentBook != null)
        val previewBookId = if (previewIsReaderToBook) readerState.currentBook!!.id else null
        val previewTab = if (!previewIsReaderToBook) {
            if (backStack.size > 1) backStack[backStack.lastIndex - 1] else NavDestination.BOOKS
        } else {
            null
        }
        mainBackPreviewBookId = previewBookId
        mainBackPreviewTab = previewTab
        mainExitAnim.snapTo(0f)
        mainBackExiting = false
        try {
            progressFlow.collect { event ->
                if (startY.isNaN()) startY = event.touchY
                mainBackEdge = event.swipeEdge
                mainTouchDeltaY = ((event.touchY - startY) / 22f).coerceIn(-12f, 12f)
                mainBackAnim.snapTo(event.progress)
            }
            mainBackExiting = true
            mainExitAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            )
            if (previewBookId != null) {
                backStack = listOf(NavDestination.BOOKS)
                detailEnterFromBack = true
                detailExitFromPredictive = false
                detailTouchDeltaY = 0f
                detailBackAnim.snapTo(0f)
                detailExitAnim.snapTo(0f)
                detailBookId = previewBookId
                mainPagerState.scrollToPage(NavDestination.BOOKS.ordinal)
            } else {
                val targetDest = previewTab ?: NavDestination.BOOKS
                backStack = if (backStack.size > 1) {
                    backStack.dropLast(1)
                } else {
                    listOf(NavDestination.BOOKS)
                }
                if (targetDest == NavDestination.READER) readerChromeVisible = true
                lastProgrammaticMainPage = targetDest.ordinal
                mainPagerState.scrollToPage(targetDest.ordinal)
            }
            mainBackAnim.snapTo(0f)
            mainExitAnim.snapTo(0f)
            mainTouchDeltaY = 0f
            mainBackExiting = false
            mainBackPreviewBookId = null
            mainBackPreviewTab = null
        } catch (e: CancellationException) {
            scope.launch {
                mainBackAnim.animateTo(0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                mainExitAnim.snapTo(0f)
                mainTouchDeltaY = 0f
                mainBackExiting = false
                mainBackPreviewBookId = null
                mainBackPreviewTab = null
            }
            throw e
        }
    }

    // Predictive Back for Notion-style Book Detail Screen (live window zoom-out + seamless finish)
    PredictiveBackHandler(enabled = detailBook != null) { progressFlow ->
        var startY = Float.NaN
        try {
            progressFlow.collect { event ->
                if (startY.isNaN()) startY = event.touchY
                detailBackEdge = event.swipeEdge
                detailTouchDeltaY = ((event.touchY - startY) / 22f).coerceIn(-12f, 12f)
                detailBackAnim.snapTo(event.progress)
            }
            detailExitFromPredictive = true
            detailExitAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            )
            detailBookId = null
        } catch (e: CancellationException) {
            scope.launch {
                detailBackAnim.animateTo(0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                detailExitAnim.snapTo(0f)
                detailTouchDeltaY = 0f
                detailExitFromPredictive = false
            }
            throw e
        }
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

    val activeNavDest = destinations[mainPagerState.currentPage]
    LaunchedEffect(activeNavDest) {
        if (activeNavDest != NavDestination.READER) {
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

        val easedMainBack = predictiveCurve.transform(mainBackAnim.value.coerceIn(0f, 1f))
        val mainExitProgress = mainExitAnim.value.coerceIn(0f, 1f)
        val easedDetailBack = predictiveCurve.transform(detailBackAnim.value.coerceIn(0f, 1f))
        val detailExitProgress = detailExitAnim.value.coerceIn(0f, 1f)
        val maxShiftPx = with(density) { 18.dp.toPx() }
        val maxDetailShiftPx = with(density) { 22.dp.toPx() }
        val scrimProgress by animateFloatAsState(
            targetValue = if (detailBook != null && !detailExitFromPredictive) 1f else 0f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            label = "detailScrimProgress"
        )
        val activeScrimAlpha = scrimProgress * (1f - maxOf(easedDetailBack, detailExitProgress))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            // Live Predictive Back Destination Underlay (always visible behind zooming-out page)
            val showingMainUnderlay = detailBook == null && (mainBackAnim.value > 0.001f || mainBackExiting)
            if (showingMainUnderlay) {
                val previewBook = remember(books, mainBackPreviewBookId) {
                    mainBackPreviewBookId?.let { id -> books.firstOrNull { it.id == id } }
                }
                val previewTab = mainBackPreviewTab
                if (previewBook != null) {
                    BookDetailScreen(
                        book = previewBook,
                        currentChapter = if (readerState.currentBook?.id == previewBook.id) readerState.currentChapter else null,
                        useGreekChapterNumerals = settings.useGreekChapterNumerals,
                        onUseGreekChapterNumeralsChange = {},
                        onBack = {},
                        onSelectChapter = {}
                    )
                } else if (previewTab != null) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MainTabContent(
                            dest = previewTab,
                            books = books,
                            readerState = readerState,
                            searchState = searchState,
                            settings = settings,
                            bookmarks = bookmarks,
                            history = history,
                            chapterBookmarkedVerses = chapterBookmarkedVerses,
                            readerChromeVisible = true,
                            effectiveGithubRepo = viewModel.effectiveGithubRepo(),
                            updateState = updateState,
                            onNavigate = {},
                            onOpenBookDetail = {},
                            onChromeVisibilityChange = {},
                            onOpenTextOptions = {},
                            viewModel = viewModel
                        )
                        FloatingNavBar(
                            current = previewTab,
                            visible = previewTab != NavDestination.READER,
                            onSelect = {},
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
                val underlayScrim = 0.14f * (1f - maxOf(easedMainBack, mainExitProgress))
                if (underlayScrim > 0.003f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = underlayScrim))
                    )
                }
            }

            val showMainBackTransform = detailBook == null && (mainBackAnim.value > 0.001f || mainBackExiting)
            val mainScale = if (showMainBackTransform) {
                (1f - 0.12f * easedMainBack) * (1f - 0.08f * mainExitProgress)
            } else {
                1f
            }
            val mainCorner = if (showMainBackTransform) {
                lerp(0.dp, 28.dp, maxOf(easedMainBack, mainExitProgress))
            } else {
                0.dp
            }
            val mainShiftX = if (showMainBackTransform) {
                val dir = if (mainBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                val mainExitShiftPx = with(density) { 48.dp.toPx() } * mainExitProgress
                dir * ((maxShiftPx * easedMainBack) + mainExitShiftPx)
            } else {
                0f
            }
            val mainShiftY = if (showMainBackTransform) mainTouchDeltaY * easedMainBack else 0f
            val mainAlpha = if (showMainBackTransform) 1f - mainExitProgress else 1f

            Surface(
                shape = RoundedCornerShape(mainCorner),
                shadowElevation = if (showMainBackTransform && maxOf(easedMainBack, mainExitProgress) > 0.01f) {
                    lerp(0.dp, 18.dp, maxOf(easedMainBack, mainExitProgress))
                } else {
                    0.dp
                },
                color = palette.background,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = mainScale
                        scaleY = mainScale
                        translationX = mainShiftX
                        translationY = mainShiftY
                        alpha = mainAlpha
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalOuterTabPagerState provides mainPagerState) {
                        HorizontalPager(
                            state = mainPagerState,
                            beyondViewportPageCount = destinations.size - 1,
                            userScrollEnabled = detailBook == null,
                            flingBehavior = PagerDefaults.flingBehavior(
                                state = mainPagerState,
                                snapPositionalThreshold = 0.25f
                            ),
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            MainTabContent(
                                dest = destinations[page],
                                books = books,
                                readerState = readerState,
                                searchState = searchState,
                                settings = settings,
                                bookmarks = bookmarks,
                                history = history,
                                chapterBookmarkedVerses = chapterBookmarkedVerses,
                                readerChromeVisible = readerChromeVisible,
                                effectiveGithubRepo = viewModel.effectiveGithubRepo(),
                                updateState = updateState,
                                onNavigate = { navigateTo(it) },
                                onOpenBookDetail = { bookId ->
                                    dismissKeyboardAndFocus()
                                    scope.launch {
                                        detailBackAnim.snapTo(0f)
                                        detailExitAnim.snapTo(0f)
                                        detailTouchDeltaY = 0f
                                        detailExitFromPredictive = false
                                        detailEnterFromBack = false
                                        detailBookId = bookId
                                    }
                                },
                                onChromeVisibilityChange = { readerChromeVisible = it },
                                onOpenTextOptions = { showTextOptions = true },
                                viewModel = viewModel
                            )
                        }
                    }

                    FloatingNavBar(
                        current = activeNavDest,
                        visible = detailBook == null && (activeNavDest != NavDestination.READER || readerChromeVisible),
                        onSelect = { dest ->
                            haptics.tick()
                            navigateTo(dest, fromNavBar = true)
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    if (activeScrimAlpha > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.16f * activeScrimAlpha))
                        )
                    }
                }
            }

            // Notion-style Book Detail Screen Overlay with Android 17 Predictive Back zoom-out
            AnimatedVisibility(
                visible = detailBook != null,
                enter = if (detailEnterFromBack) {
                    EnterTransition.None
                } else {
                    slideInHorizontally(
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                    ) { it } + fadeIn(tween(150))
                },
                exit = if (detailExitFromPredictive) {
                    ExitTransition.None
                } else {
                    slideOutHorizontally(
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                    ) { it } + fadeOut(tween(180))
                }
            ) {
                lastRenderedDetailBook?.let { book ->
                    val detailScale = (1f - (0.12f * easedDetailBack)) * (1f - (0.08f * detailExitProgress))
                    val detailCorner = lerp(0.dp, 28.dp, maxOf(easedDetailBack, detailExitProgress))
                    val edgeDir = if (detailBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                    val exitShiftPx = with(density) { 48.dp.toPx() } * detailExitProgress
                    val detailShiftX = edgeDir * ((maxDetailShiftPx * easedDetailBack) + exitShiftPx)
                    val detailShiftY = detailTouchDeltaY * easedDetailBack
                    val detailAlpha = 1f - detailExitProgress

                    Surface(
                        shape = RoundedCornerShape(detailCorner),
                        shadowElevation = lerp(0.dp, 18.dp, maxOf(easedDetailBack, detailExitProgress)),
                        color = palette.background,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = detailScale
                                scaleY = detailScale
                                translationX = detailShiftX
                                translationY = detailShiftY
                                alpha = detailAlpha
                            }
                    ) {
                        BookDetailScreen(
                            book = book,
                            currentChapter = if (readerState.currentBook?.id == book.id) readerState.currentChapter else null,
                            useGreekChapterNumerals = settings.useGreekChapterNumerals,
                            onUseGreekChapterNumeralsChange = viewModel::setUseGreekChapterNumerals,
                            onBack = {
                                detailExitFromPredictive = false
                                detailBookId = null
                            },
                            onSelectChapter = { ch ->
                                viewModel.openChapter(book.id, ch, scrollToVerse = 1)
                                dismissKeyboardAndFocus()
                                readerChromeVisible = true
                                backStack = backStack.filterNot { it == NavDestination.READER } + NavDestination.READER
                                lastProgrammaticMainPage = NavDestination.READER.ordinal
                                navBarScrollJob?.cancel()
                                scope.launch {
                                    mainPagerState.scrollToPage(NavDestination.READER.ordinal)
                                    detailExitFromPredictive = false
                                    detailBookId = null
                                }
                            }
                        )
                    }
                }
            }
        }

        if (showTextOptions) {
            TextOptionsSheet(
                settings = settings,
                onDismiss = { showTextOptions = false },
                onThemeChange = viewModel::setTheme,
                onFollowSystemThemeChange = viewModel::setFollowSystemTheme,
                onAutoLightThemeChange = viewModel::setAutoLightTheme,
                onAutoDarkThemeChange = viewModel::setAutoDarkTheme,
                onAccentOptionChange = viewModel::setAccentOption,
                onFontChange = viewModel::setFontFamily,
                onFontSizeChange = viewModel::setFontSize,
                onLineHeightChange = viewModel::setLineHeight,
                onJustifyChange = viewModel::setJustify,
                onShowVerseNumbersChange = viewModel::setShowVerseNumbers,
                onVerseDividerStyleChange = viewModel::setVerseDividerStyle,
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
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp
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

@Composable
private fun MainTabContent(
    dest: NavDestination,
    books: List<Book>,
    readerState: ReaderUiState,
    searchState: SearchUiState,
    settings: ReaderSettings,
    bookmarks: List<BookmarkEntity>,
    history: List<ReadingHistoryEntity>,
    chapterBookmarkedVerses: Set<Int>,
    readerChromeVisible: Boolean,
    effectiveGithubRepo: String,
    updateState: UpdateState,
    onNavigate: (NavDestination) -> Unit,
    onOpenBookDetail: (Int) -> Unit,
    onChromeVisibilityChange: (Boolean) -> Unit,
    onOpenTextOptions: () -> Unit,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    when (dest) {
        NavDestination.BOOKS -> {
            BooksScreen(
                books = books,
                currentBook = readerState.currentBook,
                currentChapter = readerState.currentChapter,
                showContinueReading = settings.hasStartedReading,
                hasPreviousChapter = viewModel.hasPreviousChapter(),
                hasNextChapter = viewModel.hasNextChapter(),
                useGreekChapterNumerals = settings.useGreekChapterNumerals,
                onContinueReading = { onNavigate(NavDestination.READER) },
                onPreviousChapter = {
                    viewModel.goPreviousChapter()
                    onNavigate(NavDestination.READER)
                },
                onNextChapter = {
                    viewModel.goNextChapter()
                    onNavigate(NavDestination.READER)
                },
                onOpenBookDetail = onOpenBookDetail
            )
        }

        NavDestination.READER -> {
            ReaderScreen(
                uiState = readerState,
                books = books,
                settings = settings,
                bookmarkedVerses = chapterBookmarkedVerses,
                chromeVisible = readerChromeVisible,
                onChromeVisibilityChange = onChromeVisibilityChange,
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
                onOpenTextOptions = onOpenTextOptions,
                onUseGreekChapterNumeralsChange = viewModel::setUseGreekChapterNumerals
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
                    onNavigate(NavDestination.READER)
                }
            )
        }

        NavDestination.LIBRARY -> {
            LibraryScreen(
                bookmarks = bookmarks,
                history = history,
                settings = settings,
                effectiveGithubRepo = effectiveGithubRepo,
                updateState = updateState,
                onOpenBookmark = { bm ->
                    val mode = runCatching { ReadingMode.valueOf(bm.readingMode) }.getOrNull()
                    viewModel.openChapter(
                        bookId = bm.bookId,
                        chapter = bm.chapter,
                        scrollToVerse = bm.verse,
                        switchMode = mode
                    )
                    onNavigate(NavDestination.READER)
                },
                onDeleteBookmark = viewModel::removeBookmark,
                onOpenHistory = { entry ->
                    viewModel.openChapter(entry.bookId, entry.chapter, scrollToVerse = entry.verse)
                    onNavigate(NavDestination.READER)
                },
                onClearHistory = viewModel::clearHistory,
                onThemeChange = viewModel::setTheme,
                onFollowSystemThemeChange = viewModel::setFollowSystemTheme,
                onAutoLightThemeChange = viewModel::setAutoLightTheme,
                onAutoDarkThemeChange = viewModel::setAutoDarkTheme,
                onAccentOptionChange = viewModel::setAccentOption,
                onFontChange = viewModel::setFontFamily,
                onFontSizeChange = viewModel::setFontSize,
                onLineHeightChange = viewModel::setLineHeight,
                onJustifyChange = viewModel::setJustify,
                onShowVerseNumbersChange = viewModel::setShowVerseNumbers,
                onVerseDividerStyleChange = viewModel::setVerseDividerStyle,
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
                }
            )
        }
    }
}
