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

enum class AccentOption(val label: String, val lightHex: Long, val darkHex: Long) {
    DYNAMIC("Σύστημα", 0xFF8C2D2DL, 0xFFD98272L),
    BURGUNDY("Βυσσινί", 0xFF8C2D2DL, 0xFFD98272L),
    SAPPHIRE("Μπλε", 0xFF28558AL, 0xFF7DA8E8L),
    OLIVE("Ελιά", 0xFF396444L, 0xFF82BA8EL),
    OCHRE("Ώχρα", 0xFF945916L, 0xFFE3A857L),
    PLUM("Μωβ", 0xFF6B3C7AL, 0xFFC596D6L)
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
) {
    val author: String
        get() = BookAuthors.authorFor(slug)
}

private object BookAuthors {
    private val bySlug = mapOf(
        "genesis" to "Μωυσής",
        "exodos" to "Μωυσής",
        "leyitikon" to "Μωυσής",
        "arithmoi" to "Μωυσής",
        "deyteronomion" to "Μωυσής",
        "ihsoys" to "Ιησούς του Ναυή",
        "kritai" to "Σαμουήλ",
        "royth" to "Σαμουήλ",
        "basileion-1" to "Σαμουήλ, Νάθαν & Γαδ",
        "basileion-2" to "Νάθαν & Γαδ",
        "basileion-3" to "Ιερεμίας",
        "basileion-4" to "Ιερεμίας",
        "paraleipomenon-1" to "Έσδρας",
        "paraleipomenon-2" to "Έσδρας",
        "esdras-1" to "Έσδρας",
        "esdras-2" to "Έσδρας",
        "neemias" to "Νεεμίας",
        "tobit" to "Άγνωστος",
        "ioydith" to "Άγνωστος",
        "esthir" to "Μαρδοχαίος",
        "makkabaion-1" to "Άγνωστος",
        "makkabaion-2" to "Ιάσων Κυρηναίος (επιτομή)",
        "makkabaion-3" to "Άγνωστος",
        "makkabaion-4" to "Άγνωστος",
        "psalmoi" to "Δαβίδ κ.ά.",
        "iob" to "Μωυσής / Άγνωστος",
        "paroimiai" to "Σολομών κ.ά.",
        "ekklisiastis" to "Σολομών",
        "asma" to "Σολομών",
        "sofia" to "Σολομών (παράδοση)",
        "seirax" to "Ιησούς υιός Σειράχ",
        "osie" to "Προφήτης Ωσηέ",
        "amos" to "Προφήτης Αμώς",
        "mixaias" to "Προφήτης Μιχαίας",
        "ioil" to "Προφήτης Ιωήλ",
        "obdioy" to "Προφήτης Οβδιού",
        "ionas" to "Προφήτης Ιωνάς",
        "naoym" to "Προφήτης Ναούμ",
        "ambakoym" to "Προφήτης Αμβακούμ",
        "sofonias" to "Προφήτης Σοφονίας",
        "aggaios" to "Προφήτης Αγγαίος",
        "zaxarias" to "Προφήτης Ζαχαρίας",
        "malaxias" to "Προφήτης Μαλαχίας",
        "isaias" to "Προφήτης Ησαΐας",
        "ieremias" to "Προφήτης Ιερεμίας",
        "baroyx" to "Βαρούχ",
        "thrinoi" to "Προφήτης Ιερεμίας",
        "epistoli" to "Προφήτης Ιερεμίας",
        "iezekiil" to "Προφήτης Ιεζεκιήλ",
        "daniil" to "Προφήτης Δανιήλ"
    )

    fun authorFor(slug: String): String = bySlug[slug] ?: "Άγνωστος"
}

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
