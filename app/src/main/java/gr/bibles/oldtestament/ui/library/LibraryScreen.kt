package gr.bibles.oldtestament.ui.library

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.bibles.oldtestament.BuildConfig
import gr.bibles.oldtestament.data.AccentOption
import gr.bibles.oldtestament.data.BookmarkEntity
import gr.bibles.oldtestament.data.ReaderSettings
import gr.bibles.oldtestament.data.ReadingFont
import gr.bibles.oldtestament.data.ReadingHistoryEntity
import gr.bibles.oldtestament.data.ReadingMode
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.data.VerseDividerStyle
import gr.bibles.oldtestament.ui.components.EditorialLazyScrollbar
import gr.bibles.oldtestament.ui.components.EditorialUnderlineTabs
import gr.bibles.oldtestament.ui.components.NestedInnerPager
import gr.bibles.oldtestament.ui.components.rememberHaptics
import gr.bibles.oldtestament.ui.reader.TextOptionsControls
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.toFontFamily
import gr.bibles.oldtestament.updater.ReleaseInfo
import gr.bibles.oldtestament.updater.UpdateState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File

enum class LibraryTab(val label: String) {
    SAVED("Σελιδοδείκτες"),
    UPDATES("Ρυθμίσεις")
}

@Composable
fun LibraryScreen(
    bookmarks: List<BookmarkEntity>,
    history: List<ReadingHistoryEntity>,
    settings: ReaderSettings,
    effectiveGithubRepo: String,
    updateState: UpdateState,
    onOpenBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onOpenHistory: (ReadingHistoryEntity) -> Unit,
    onClearHistory: () -> Unit,
    onThemeChange: (ReadingTheme) -> Unit,
    onFollowSystemThemeChange: (Boolean) -> Unit = {},
    onAutoLightThemeChange: (ReadingTheme) -> Unit = {},
    onAutoDarkThemeChange: (ReadingTheme) -> Unit = {},
    onAccentOptionChange: (AccentOption) -> Unit = {},
    onFontChange: (ReadingFont) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onJustifyChange: (Boolean) -> Unit,
    onShowVerseNumbersChange: (Boolean) -> Unit,
    onVerseDividerStyleChange: (VerseDividerStyle) -> Unit = {},
    onKeepScreenOnChange: (Boolean) -> Unit,
    onParallelVisibilityChange: (Boolean, Boolean, Boolean) -> Unit,
    onSaveGithubRepo: (String) -> Unit,
    onAutoCheckUpdatesChange: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (ReleaseInfo) -> Unit,
    onInstallApk: (File) -> Unit,
    initialTab: LibraryTab = LibraryTab.SAVED
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val tabs = LibraryTab.entries
    val pagerState = rememberPagerState(
        initialPage = initialTab.ordinal,
        pageCount = { tabs.size }
    )
    var lastProgrammaticPage by remember { mutableIntStateOf(-1) }
    var repoInput by rememberSaveable(effectiveGithubRepo) { mutableStateOf(effectiveGithubRepo) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Βιβλιοθήκη",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                color = palette.ink,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
            )

            EditorialUnderlineTabs(
                items = tabs,
                selected = tabs[pagerState.currentPage],
                labelOf = { it.label },
                onSelect = { tab ->
                    lastProgrammaticPage = tab.ordinal
                    scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        NestedInnerPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            val tab = tabs[page]
            when (tab) {
                LibraryTab.SAVED -> {
                    val savedListState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = savedListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 116.dp)
                        ) {
                        item(key = "bookmarks_header") {
                            Text(
                                text = "Σελιδοδείκτες (${bookmarks.size})",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.secondaryInk,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                            )
                        }

                        if (bookmarks.isEmpty()) {
                            item(key = "empty_bookmarks") {
                                Text(
                                    text = "Δεν υπάρχουν αποθηκευμένοι στίχοι ακόμα. Πατήστε πάνω σε οποιονδήποτε στίχο κατά την ανάγνωση για προσθήκη σελιδοδείκτη.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 14.sp,
                                    lineHeight = 21.sp,
                                    color = palette.secondaryInk,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                )
                            }
                        } else {
                            items(bookmarks, key = { "bm_${it.id}" }) { bm ->
                                val modeLabel = runCatching { ReadingMode.valueOf(bm.readingMode).shortLabel }.getOrDefault("")
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.tick()
                                            onOpenBookmark(bm)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bookmark,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier
                                                .padding(top = 3.dp, end = 12.dp)
                                                .size(17.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "${bm.bookTitle} ${bm.chapter}:${bm.verse}",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.accent
                                                )
                                                if (modeLabel.isNotBlank()) {
                                                    Text(
                                                        text = "· $modeLabel",
                                                        fontFamily = InterFontFamily,
                                                        fontSize = 11.5.sp,
                                                        color = palette.secondaryInk
                                                    )
                                                }
                                            }
                                            Text(
                                                text = bm.snippet,
                                                fontFamily = InterFontFamily,
                                                fontSize = 14.5.sp,
                                                lineHeight = 21.sp,
                                                color = palette.ink,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Διαγραφή",
                                                tint = palette.secondaryInk
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 20.dp),
                                        thickness = 0.5.dp,
                                        color = palette.divider.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }

                        if (history.isNotEmpty()) {
                            item(key = "history_header") {
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Πρόσφατη ανάγνωση",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.secondaryInk
                                    )
                                    TextButton(onClick = onClearHistory) {
                                        Text("Εκκαθάριση", fontFamily = InterFontFamily, fontSize = 12.sp, color = palette.accent)
                                    }
                                }
                            }

                            items(history, key = { "hist_${it.id}" }) { entry ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.tick()
                                            onOpenHistory(entry)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = palette.secondaryInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "${entry.bookTitle} · Κεφ. ${entry.chapter}",
                                            fontFamily = InterFontFamily,
                                            fontSize = 15.sp,
                                            color = palette.ink
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 20.dp),
                                        thickness = 0.5.dp,
                                        color = palette.divider.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                    EditorialLazyScrollbar(
                        state = savedListState,
                        modifier = Modifier.align(Alignment.CenterEnd),
                        topPadding = 6.dp,
                        bottomPadding = 96.dp
                    )
                }
                }

                LibraryTab.UPDATES -> {
                    val updatesListState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = updatesListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 116.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                        // Display & Reading Appearance Card
                        item(key = "appearance_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surfaceElevated,
                                border = BorderStroke(0.5.dp, palette.divider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Text(
                                        text = "Εμφάνιση & Ανάγνωση",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = palette.ink
                                    )

                                    // Live verse sample preview (2 verses to demonstrate verse dividers)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.background,
                                        border = BorderStroke(0.5.dp, palette.divider),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val previewVerses = listOf(
                                            1 to "Ἐν ἀρχῇ ἐποίησεν ὁ Θεὸς τὸν οὐρανὸν καὶ τὴν γῆν.",
                                            2 to "Καὶ εἶπεν ὁ Θεός· γενηθήτω φῶς. Καὶ ἐγένετο φῶς."
                                        )
                                        Column(modifier = Modifier.padding(6.dp)) {
                                            previewVerses.forEachIndexed { idx, (num, sampleBody) ->
                                                val sampleAnnotated = buildAnnotatedString {
                                                    if (settings.showVerseNumbers) {
                                                        withStyle(
                                                            SpanStyle(
                                                                fontFamily = InterFontFamily,
                                                                fontSize = (settings.fontSizeSp * 0.68f).sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = palette.accent,
                                                                baselineShift = BaselineShift.Superscript
                                                            )
                                                        ) {
                                                            append("$num\u2009 ")
                                                        }
                                                    }
                                                    append(sampleBody)
                                                }
                                                val stripeColor = if (settings.verseDividerStyle == VerseDividerStyle.ALTERNATING && idx % 2 == 1) {
                                                    palette.surface.copy(alpha = if (palette.isDark) 0.78f else 0.72f)
                                                } else {
                                                    androidx.compose.ui.graphics.Color.Transparent
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(stripeColor, RoundedCornerShape(8.dp))
                                                ) {
                                                    Text(
                                                        text = sampleAnnotated,
                                                        fontFamily = settings.fontFamily.toFontFamily(),
                                                        fontSize = settings.fontSizeSp.sp,
                                                        lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                                                        textAlign = if (settings.textAlignJustify) TextAlign.Justify else TextAlign.Start,
                                                        color = palette.ink,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                                                    )
                                                    if (settings.verseDividerStyle == VerseDividerStyle.LINES && idx == 0) {
                                                        HorizontalDivider(
                                                            thickness = 1.dp,
                                                            color = palette.secondaryInk.copy(
                                                                alpha = if (palette.isDark) 0.38f else 0.30f
                                                            ),
                                                            modifier = Modifier.padding(horizontal = 8.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    TextOptionsControls(
                                        settings = settings,
                                        showParallelControls = true,
                                        onThemeChange = onThemeChange,
                                        onFollowSystemThemeChange = onFollowSystemThemeChange,
                                        onAutoLightThemeChange = onAutoLightThemeChange,
                                        onAutoDarkThemeChange = onAutoDarkThemeChange,
                                        onAccentOptionChange = onAccentOptionChange,
                                        onFontChange = onFontChange,
                                        onFontSizeChange = onFontSizeChange,
                                        onLineHeightChange = onLineHeightChange,
                                        onJustifyChange = onJustifyChange,
                                        onShowVerseNumbersChange = onShowVerseNumbersChange,
                                        onVerseDividerStyleChange = onVerseDividerStyleChange,
                                        onKeepScreenOnChange = onKeepScreenOnChange,
                                        onParallelVisibilityChange = onParallelVisibilityChange
                                    )
                                }
                            }
                        }

                        // GitHub Releases Updates Card
                        item(key = "updates_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surfaceElevated,
                                border = BorderStroke(0.5.dp, palette.divider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SystemUpdate,
                                            contentDescription = null,
                                            tint = palette.accent
                                        )
                                        Column {
                                            Text(
                                                text = "Ενημερώσεις APK (GitHub Releases)",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 15.sp,
                                                color = palette.ink
                                            )
                                            Text(
                                                text = "Τρέχουσα έκδοση: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.5.sp,
                                                color = palette.secondaryInk
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = repoInput,
                                        onValueChange = { repoInput = it },
                                        label = {
                                            Text("GitHub Repository (owner/repo)", fontFamily = InterFontFamily, fontSize = 12.sp)
                                        },
                                        placeholder = {
                                            Text("π.χ. Xilolos/palaia-diathiki", fontFamily = InterFontFamily, fontSize = 13.sp)
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = palette.accent,
                                            unfocusedBorderColor = palette.divider,
                                            focusedTextColor = palette.ink,
                                            unfocusedTextColor = palette.ink
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 44.dp)
                                            .clickable {
                                                haptics.tick()
                                                onAutoCheckUpdatesChange(!settings.autoCheckUpdates)
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Αυτόματος έλεγχος ενημερώσεων",
                                            fontFamily = InterFontFamily,
                                            fontSize = 14.sp,
                                            color = palette.ink
                                        )
                                        Switch(
                                            checked = settings.autoCheckUpdates,
                                            onCheckedChange = {
                                                haptics.tick()
                                                onAutoCheckUpdatesChange(it)
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = palette.onAccent,
                                                checkedTrackColor = palette.accent,
                                                uncheckedThumbColor = palette.secondaryInk,
                                                uncheckedTrackColor = palette.surface,
                                                uncheckedBorderColor = palette.divider
                                            )
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            haptics.tick()
                                            onSaveGithubRepo(repoInput)
                                            onCheckUpdates()
                                        },
                                        enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(
                                            text = "Έλεγχος ενημερώσεων",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                    }

                                    UpdateStatusBlock(
                                        state = updateState,
                                        onDownload = onDownloadUpdate,
                                        onInstall = onInstallApk
                                    )
                                }
                            }
                        }

                        // About Card
                        item(key = "about_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surface,
                                border = BorderStroke(0.5.dp, palette.divider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Σχετικά με την εφαρμογή",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = palette.ink
                                    )
                                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                                    Text(
                                        text = "Περιέχει τα 49 κανονικά βιβλία της Παλαιάς Διαθήκης κατά τους Ο΄ (Εβδομήκοντα) καθώς και το Μακκαβαίων Δ΄ (Παράρτημα), μαζί με τις ερμηνευτικές αποδόσεις του Ιωάννη Κολιτσάρα και του Παναγιώτη Τρεμπέλα, βασισμένα στο ψηφιακό αρχείο του bibles.gr.\n\nΌλα τα κείμενα και η αναζήτηση λειτουργούν 100% offline. Σύνδεση στο διαδίκτυο απαιτείται μόνο όταν γίνεται έλεγχος ενημερώσεων.",
                                        fontFamily = InterFontFamily,
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp,
                                        color = palette.secondaryInk
                                    )
                                }
                            }
                        }
                    }
                    EditorialLazyScrollbar(
                        state = updatesListState,
                        modifier = Modifier.align(Alignment.CenterEnd),
                        topPadding = 6.dp,
                        bottomPadding = 96.dp
                    )
                }
                }
            }
        }
    }
}

@Composable
private fun UpdateStatusBlock(
    state: UpdateState,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: (File) -> Unit
) {
    val palette = LocalReadingPalette.current
    when (state) {
        UpdateState.Idle -> Unit
        UpdateState.Checking -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                Text("Γίνεται έλεγχος στο GitHub...", fontFamily = InterFontFamily, fontSize = 13.sp, color = palette.secondaryInk)
            }
        }
        UpdateState.UpToDate -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Text("Έχετε την πιο πρόσφατη έκδοση.", fontFamily = InterFontFamily, fontSize = 13.sp, color = palette.ink)
            }
        }
        is UpdateState.Available -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.highlightSurface,
                border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Νέα έκδοση διαθέσιμη: ${state.release.tagName}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = palette.accent
                    )
                    if (state.release.releaseNotes.isNotBlank()) {
                        Text(
                            text = state.release.releaseNotes,
                            fontFamily = InterFontFamily,
                            fontSize = 12.5.sp,
                            color = palette.ink,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { onDownload(state.release) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Λήψη & Εγκατάσταση", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        is UpdateState.Downloading -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Λήψη ενημέρωσης: ${state.progressPercent}%",
                    fontFamily = InterFontFamily,
                    fontSize = 13.sp,
                    color = palette.ink
                )
                LinearProgressIndicator(
                    progress = { state.progressPercent / 100f },
                    color = palette.accent,
                    trackColor = palette.divider,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        is UpdateState.ReadyToInstall -> {
            Button(
                onClick = { onInstall(state.apkFile) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Εγκατάσταση APK τώρα", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
            }
        }
        is UpdateState.Error -> {
            Text(
                text = state.message,
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                color = palette.accent
            )
        }
    }
}
