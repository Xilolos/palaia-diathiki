package gr.bibles.oldtestament.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.GZIPInputStream

class BibleDatabase(private val context: Context) {

    private val openMutex = Mutex()
    @Volatile
    private var db: SQLiteDatabase? = null

    private suspend fun getDb(): SQLiteDatabase {
        db?.let { if (it.isOpen) return it }
        return openMutex.withLock {
            db?.let { if (it.isOpen) return it }
            withContext(Dispatchers.IO) {
                val dbFile = context.getDatabasePath(DB_NAME)
                dbFile.parentFile?.mkdirs()
                if (!dbFile.exists() || needsRefresh(dbFile)) {
                    copyAssetDatabase(dbFile)
                }
                val opened = SQLiteDatabase.openDatabase(
                    dbFile.path,
                    null,
                    SQLiteDatabase.OPEN_READONLY
                )
                db = opened
                opened
            }
        }
    }

    private fun needsRefresh(dbFile: File): Boolean {
        return try {
            val prefs = context.getSharedPreferences("bible_db_meta", Context.MODE_PRIVATE)
            val installedVersion = prefs.getInt("asset_content_version", 0)
            installedVersion < EXPECTED_CONTENT_VERSION || dbFile.length() < 1024L
        } catch (_: Exception) {
            true
        }
    }

    private fun copyAssetDatabase(targetFile: File) {
        val tempFile = File(targetFile.parentFile, "$DB_NAME.tmp")
        val inputStream = runCatching { context.assets.open(DB_NAME) }
            .getOrElse { GZIPInputStream(context.assets.open(COMPRESSED_DB_ASSET)) }
        inputStream.use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
            }
        }
        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
        context.getSharedPreferences("bible_db_meta", Context.MODE_PRIVATE)
            .edit()
            .putInt("asset_content_version", EXPECTED_CONTENT_VERSION)
            .apply()
    }

    suspend fun getAllBooks(): List<Book> = withContext(Dispatchers.IO) {
        val database = getDb()
        val list = mutableListOf<Book>()
        database.rawQuery(
            """
            SELECT id, slug, title, short_title, category, sort_order, chapter_count, intro_text
            FROM books
            ORDER BY sort_order ASC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val slug = cursor.getString(1)
                val category = if (slug == "makkabaion-4") {
                    BookCategory.APPENDIX
                } else {
                    BookCategory.fromDbKey(cursor.getString(4))
                }
                list.add(
                    Book(
                        id = cursor.getInt(0),
                        slug = slug,
                        title = cursor.getString(2),
                        shortTitle = cursor.getString(3),
                        category = category,
                        sortOrder = cursor.getInt(5),
                        chapterCount = cursor.getInt(6),
                        introText = cleanIntroText(cursor.getString(7))
                    )
                )
            }
        }
        val (appendix, canonical) = list.partition { it.isAppendix }
        val reorderedCanonical = canonical.mapIndexed { idx, book -> book.copy(sortOrder = idx + 1) }
        val reorderedAppendix = appendix.mapIndexed { idx, book ->
            book.copy(sortOrder = reorderedCanonical.size + idx + 1)
        }
        reorderedCanonical + reorderedAppendix
    }

    suspend fun getChapterVerses(bookId: Int, chapter: Int): List<Verse> = withContext(Dispatchers.IO) {
        val database = getDb()
        val list = mutableListOf<Verse>()
        database.rawQuery(
            """
            SELECT id, book_id, chapter, verse, lxx_text, kolitsaras_text, trempelas_text
            FROM verses
            WHERE book_id = ? AND chapter = ?
            ORDER BY verse ASC, id ASC
            """.trimIndent(),
            arrayOf(bookId.toString(), chapter.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    Verse(
                        id = cursor.getInt(0),
                        bookId = cursor.getInt(1),
                        chapter = cursor.getInt(2),
                        verseNumber = cursor.getInt(3),
                        lxxText = cursor.getString(4),
                        kolitsarasText = cursor.getString(5),
                        trempelasText = cursor.getString(6)
                    )
                )
            }
        }
        list
    }

    suspend fun searchVerses(
        rawQuery: String,
        scope: SearchScope,
        bookIdFilter: Int? = null,
        limit: Int = 120
    ): List<SearchResult> = withContext(Dispatchers.IO) {
        val ftsQuery = GreekNormalizer.buildFtsMatchQuery(rawQuery, scope) ?: return@withContext emptyList()
        val tokens = GreekNormalizer.tokenize(rawQuery)
        val database = getDb()

        val sql = buildString {
            append(
                """
                SELECT v.id, v.book_id, b.title, b.short_title, v.chapter, v.verse,
                       v.lxx_text, v.kolitsaras_text, v.trempelas_text
                FROM verses_fts f
                JOIN verses v ON v.id = f.verse_id
                JOIN books b ON b.id = v.book_id
                WHERE verses_fts MATCH ?
                """.trimIndent()
            )
            if (bookIdFilter != null) {
                append(" AND v.book_id = ?")
            }
            append(" ORDER BY v.book_id ASC, v.chapter ASC, v.verse ASC LIMIT ?")
        }

        val args = if (bookIdFilter != null) {
            arrayOf(ftsQuery, bookIdFilter.toString(), limit.toString())
        } else {
            arrayOf(ftsQuery, limit.toString())
        }

        val results = mutableListOf<SearchResult>()
        database.rawQuery(sql, args).use { cursor ->
            while (cursor.moveToNext()) {
                val lxx = cursor.getString(6)
                val kol = cursor.getString(7)
                val trem = cursor.getString(8)

                val (matchedText, matchedMode) = when (scope) {
                    SearchScope.ORIGINAL -> lxx to ReadingMode.ORIGINAL
                    SearchScope.KOLITSARAS -> kol to ReadingMode.KOLITSARAS
                    SearchScope.TREMPELAS -> trem to ReadingMode.TREMPELAS
                    SearchScope.ALL -> pickBestMatchedText(tokens, kol, trem, lxx)
                }

                results.add(
                    SearchResult(
                        verseId = cursor.getInt(0),
                        bookId = cursor.getInt(1),
                        bookTitle = cursor.getString(2),
                        bookShortTitle = cursor.getString(3),
                        chapter = cursor.getInt(4),
                        verseNumber = cursor.getInt(5),
                        matchedText = matchedText,
                        matchedMode = matchedMode
                    )
                )
            }
        }
        results
    }

    private fun pickBestMatchedText(
        tokens: List<String>,
        kol: String,
        trem: String,
        lxx: String
    ): Pair<String, ReadingMode> {
        val kolNorm = GreekNormalizer.normalize(kol)
        if (tokens.all { kolNorm.contains(it) }) return kol to ReadingMode.KOLITSARAS
        val tremNorm = GreekNormalizer.normalize(trem)
        if (tokens.all { tremNorm.contains(it) }) return trem to ReadingMode.TREMPELAS
        val lxxNorm = GreekNormalizer.normalize(lxx)
        if (tokens.all { lxxNorm.contains(it) }) return lxx to ReadingMode.ORIGINAL
        return kol to ReadingMode.KOLITSARAS
    }

    companion object {
        private const val DB_NAME = "old_testament.db"
        private const val COMPRESSED_DB_ASSET = "old_testament.db.gz"
        private const val EXPECTED_CONTENT_VERSION = 1

        internal fun cleanIntroText(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.startsWith("Η ΓΕΝΕΣΙΣ")) return trimmed
            if (trimmed.length >= 3 && trimmed[0].isLetter() && (trimmed[1] == ' ' || trimmed[1] == '\t')) {
                var idx = 1
                while (idx < trimmed.length && (trimmed[idx] == ' ' || trimmed[idx] == '\t')) {
                    idx++
                }
                if (idx < trimmed.length && trimmed[idx].isLetter()) {
                    return trimmed[0] + trimmed.substring(idx)
                }
            }
            return trimmed
        }
    }
}
