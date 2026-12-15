package gr.bibles.oldtestament.data

enum class BookCategory(val dbKey: String, val label: String, val shortLabel: String) {
    HISTORICAL("historical", "Ιστορικά", "Ιστορικά"),
    POETIC("poetic", "Ποιητικά & Διδακτικά", "Ποιητικά"),
    PROPHETIC("prophetic", "Προφητικά", "Προφητικά");

    companion object {
        fun fromDbKey(key: String): BookCategory =
            entries.firstOrNull { it.dbKey == key } ?: HISTORICAL
    }
}

enum class ReadingMode(val label: String, val shortLabel: String) {
    KOLITSARAS("Ερμηνεία Κολιτσάρα", "Κολιτσάρας"),
    TREMPELAS("Ερμηνεία Τρεμπέλα", "Τρεμπέλας"),
    ORIGINAL("Πρωτότυπο Ο΄", "Ο΄"),
    PARALLEL("Παράλληλη προβολή", "Παράλληλα")
}

enum class SearchScope(val label: String) {
    ALL("Όλα"),
    KOLITSARAS("Κολιτσάρας"),
    TREMPELAS("Τρεμπέλας"),
    ORIGINAL("Πρωτότυπο Ο΄")
}

enum class ReadingTheme(val label: String, val isDark: Boolean) {
    PAPER("Χαρτί", false),
    SEPIA("Σέπια", false),
    NIGHT("Νύχτα", true),
    AMOLED("AMOLED", true)
}

enum class ReadingFont(val label: String) {
    LITERATA("Literata"),
    GENTIUM("Gentium Plus"),
    INTER("Inter")
}

data class Book(
    val id: Int,
    val slug: String,
    val title: String,
    val shortTitle: String,
    val category: BookCategory,
    val sortOrder: Int,
    val chapterCount: Int,
    val introText: String
)

data class Verse(
    val id: Int,
    val bookId: Int,
    val chapter: Int,
    val verseNumber: Int,
    val lxxText: String,
    val kolitsarasText: String,
    val trempelasText: String
) {
    fun textFor(mode: ReadingMode): String = when (mode) {
        ReadingMode.KOLITSARAS -> kolitsarasText
        ReadingMode.TREMPELAS -> trempelasText
        ReadingMode.ORIGINAL -> lxxText
        ReadingMode.PARALLEL -> kolitsarasText
    }
}

data class SearchResult(
    val verseId: Int,
    val bookId: Int,
    val bookTitle: String,
    val bookShortTitle: String,
    val chapter: Int,
    val verseNumber: Int,
    val matchedText: String,
    val matchedMode: ReadingMode
)
