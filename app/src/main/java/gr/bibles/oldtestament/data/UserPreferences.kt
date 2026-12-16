package gr.bibles.oldtestament.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "reader_preferences")

data class ReaderSettings(
    val theme: ReadingTheme = ReadingTheme.PAPER,
    val followSystemTheme: Boolean = false,
    val autoLightTheme: ReadingTheme = ReadingTheme.PAPER,
    val autoDarkTheme: ReadingTheme = ReadingTheme.NIGHT,
    val accentOption: AccentOption = AccentOption.DYNAMIC,
    val fontFamily: ReadingFont = ReadingFont.LITERATA,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.65f,
    val textAlignJustify: Boolean = false,
    val showVerseNumbers: Boolean = true,
    val useGreekChapterNumerals: Boolean = false,
    val verseDividerStyle: VerseDividerStyle = VerseDividerStyle.NONE,
    val keepScreenOn: Boolean = false,
    val readingMode: ReadingMode = ReadingMode.KOLITSARAS,
    val parallelShowOriginal: Boolean = true,
    val parallelShowKolitsaras: Boolean = true,
    val parallelShowTrempelas: Boolean = true,
    val lastBookId: Int = 1,
    val lastChapter: Int = 1,
    val lastVerse: Int = 1,
    val hasStartedReading: Boolean = false,
    val githubRepoOverride: String = "",
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val dismissedUpdateTag: String = ""
) {
    fun resolveTheme(systemIsDark: Boolean): ReadingTheme =
        if (followSystemTheme) {
            if (systemIsDark) {
                if (autoDarkTheme.isDark) autoDarkTheme else ReadingTheme.NIGHT
            } else {
                if (!autoLightTheme.isDark) autoLightTheme else ReadingTheme.PAPER
            }
        } else {
            theme
        }
}

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val FOLLOW_SYSTEM_THEME = booleanPreferencesKey("follow_system_theme")
        val AUTO_LIGHT_THEME = stringPreferencesKey("auto_light_theme")
        val AUTO_DARK_THEME = stringPreferencesKey("auto_dark_theme")
        val ACCENT_OPTION = stringPreferencesKey("accent_option")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val FONT_SIZE = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT = floatPreferencesKey("line_height_multiplier")
        val JUSTIFY = booleanPreferencesKey("text_align_justify")
        val SHOW_VERSES = booleanPreferencesKey("show_verse_numbers")
        val USE_GREEK_CHAPTER_NUMERALS = booleanPreferencesKey("use_greek_chapter_numerals")
        val VERSE_DIVIDER_STYLE = stringPreferencesKey("verse_divider_style")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val READING_MODE = stringPreferencesKey("reading_mode")
        val PARALLEL_ORIG = booleanPreferencesKey("parallel_orig")
        val PARALLEL_KOL = booleanPreferencesKey("parallel_kol")
        val PARALLEL_TREM = booleanPreferencesKey("parallel_trem")
        val LAST_BOOK = intPreferencesKey("last_book_id")
        val LAST_CHAPTER = intPreferencesKey("last_chapter")
        val LAST_VERSE = intPreferencesKey("last_verse")
        val HAS_STARTED_READING = booleanPreferencesKey("has_started_reading")
        val GITHUB_REPO = stringPreferencesKey("github_repo_override")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
    }

    val settings: Flow<ReaderSettings> = context.dataStore.data.map { prefs ->
        ReaderSettings(
            theme = prefs[Keys.THEME]?.let { runCatching { ReadingTheme.valueOf(it) }.getOrNull() }
                ?: ReadingTheme.PAPER,
            followSystemTheme = prefs[Keys.FOLLOW_SYSTEM_THEME] ?: false,
            autoLightTheme = prefs[Keys.AUTO_LIGHT_THEME]
                ?.let { runCatching { ReadingTheme.valueOf(it) }.getOrNull() }
                ?.takeIf { !it.isDark }
                ?: ReadingTheme.PAPER,
            autoDarkTheme = prefs[Keys.AUTO_DARK_THEME]
                ?.let { runCatching { ReadingTheme.valueOf(it) }.getOrNull() }
                ?.takeIf { it.isDark }
                ?: ReadingTheme.NIGHT,
            accentOption = prefs[Keys.ACCENT_OPTION]?.let { runCatching { AccentOption.valueOf(it) }.getOrNull() }
                ?: AccentOption.DYNAMIC,
            fontFamily = prefs[Keys.FONT_FAMILY]?.let { runCatching { ReadingFont.valueOf(it) }.getOrNull() }
                ?: ReadingFont.LITERATA,
            fontSizeSp = (prefs[Keys.FONT_SIZE] ?: 18f).coerceIn(14f, 28f),
            lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT] ?: 1.65f).coerceIn(1.35f, 2.0f),
            textAlignJustify = prefs[Keys.JUSTIFY] ?: false,
            showVerseNumbers = prefs[Keys.SHOW_VERSES] ?: true,
            useGreekChapterNumerals = prefs[Keys.USE_GREEK_CHAPTER_NUMERALS] ?: false,
            verseDividerStyle = prefs[Keys.VERSE_DIVIDER_STYLE]
                ?.let { runCatching { VerseDividerStyle.valueOf(it) }.getOrNull() }
                ?: VerseDividerStyle.NONE,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            readingMode = prefs[Keys.READING_MODE]?.let { runCatching { ReadingMode.valueOf(it) }.getOrNull() }
                ?: ReadingMode.KOLITSARAS,
            parallelShowOriginal = prefs[Keys.PARALLEL_ORIG] ?: true,
            parallelShowKolitsaras = prefs[Keys.PARALLEL_KOL] ?: true,
            parallelShowTrempelas = prefs[Keys.PARALLEL_TREM] ?: true,
            lastBookId = prefs[Keys.LAST_BOOK] ?: 1,
            lastChapter = prefs[Keys.LAST_CHAPTER] ?: 1,
            lastVerse = prefs[Keys.LAST_VERSE] ?: 1,
            hasStartedReading = prefs[Keys.HAS_STARTED_READING] ?: false,
            githubRepoOverride = prefs[Keys.GITHUB_REPO] ?: "",
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            dismissedUpdateTag = prefs[Keys.DISMISSED_UPDATE_TAG] ?: ""
        )
    }

    suspend fun setTheme(theme: ReadingTheme) = update {
        it[Keys.THEME] = theme.name
        it[Keys.FOLLOW_SYSTEM_THEME] = false
    }

    suspend fun setFollowSystemTheme(follow: Boolean) = update {
        it[Keys.FOLLOW_SYSTEM_THEME] = follow
    }

    suspend fun setAutoLightTheme(theme: ReadingTheme) = update {
        if (!theme.isDark) {
            it[Keys.AUTO_LIGHT_THEME] = theme.name
        }
    }

    suspend fun setAutoDarkTheme(theme: ReadingTheme) = update {
        if (theme.isDark) {
            it[Keys.AUTO_DARK_THEME] = theme.name
        }
    }

    suspend fun setAccentOption(option: AccentOption) = update {
        it[Keys.ACCENT_OPTION] = option.name
    }
    suspend fun setFontFamily(font: ReadingFont) = update { it[Keys.FONT_FAMILY] = font.name }
    suspend fun setFontSize(sizeSp: Float) = update { it[Keys.FONT_SIZE] = sizeSp.coerceIn(14f, 28f) }
    suspend fun setLineHeight(mult: Float) = update { it[Keys.LINE_HEIGHT] = mult.coerceIn(1.35f, 2.0f) }
    suspend fun setJustify(justify: Boolean) = update { it[Keys.JUSTIFY] = justify }
    suspend fun setShowVerseNumbers(show: Boolean) = update { it[Keys.SHOW_VERSES] = show }
    suspend fun setUseGreekChapterNumerals(useGreek: Boolean) = update {
        it[Keys.USE_GREEK_CHAPTER_NUMERALS] = useGreek
    }
    suspend fun setVerseDividerStyle(style: VerseDividerStyle) = update {
        it[Keys.VERSE_DIVIDER_STYLE] = style.name
    }
    suspend fun setKeepScreenOn(keepOn: Boolean) = update { it[Keys.KEEP_SCREEN_ON] = keepOn }
    suspend fun setReadingMode(mode: ReadingMode) = update { it[Keys.READING_MODE] = mode.name }
    suspend fun setParallelVisibility(orig: Boolean, kol: Boolean, trem: Boolean) = update {
        it[Keys.PARALLEL_ORIG] = orig
        it[Keys.PARALLEL_KOL] = kol
        it[Keys.PARALLEL_TREM] = trem
    }

    suspend fun setLastPosition(bookId: Int, chapter: Int, verse: Int) = update {
        it[Keys.LAST_BOOK] = bookId
        it[Keys.LAST_CHAPTER] = chapter
        it[Keys.LAST_VERSE] = verse
    }

    suspend fun setHasStartedReading(started: Boolean) = update {
        it[Keys.HAS_STARTED_READING] = started
    }

    suspend fun setGithubRepoOverride(repo: String) = update {
        it[Keys.GITHUB_REPO] = repo.trim()
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) = update {
        it[Keys.AUTO_CHECK_UPDATES] = enabled
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) = update {
        it[Keys.LAST_UPDATE_CHECK_MS] = timestampMs
    }

    suspend fun setDismissedUpdateTag(tag: String) = update {
        it[Keys.DISMISSED_UPDATE_TAG] = tag.trim()
    }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }
}
