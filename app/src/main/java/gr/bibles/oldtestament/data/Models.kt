package gr.bibles.oldtestament.data

enum class BookCategory(val dbKey: String, val label: String, val shortLabel: String) {
    HISTORICAL("historical", "Ιστορικά", "Ιστορικά"),
    POETIC("poetic", "Ποιητικά & Διδακτικά", "Ποιητικά"),
    PROPHETIC("prophetic", "Προφητικά", "Προφητικά"),
    APPENDIX("appendix", "Παράρτημα", "Παράρτημα");

    companion object {
        fun fromDbKey(key: String): BookCategory =
            entries.firstOrNull { it.dbKey == key } ?: HISTORICAL
    }
}

enum class ReadingMode(val label: String, val shortLabel: String) {
    ORIGINAL("Πρωτότυπο Ο΄", "Ο΄"),
    KOLITSARAS("Ερμηνεία Κολιτσάρα", "Κολιτσάρας"),
    TREMPELAS("Ερμηνεία Τρεμπέλα", "Τρεμπέλας"),
    PARALLEL("Παράλληλη προβολή", "Παράλληλα")
}

enum class SearchScope(val label: String) {
    ALL("Όλα"),
    ORIGINAL("Πρωτότυπο Ο΄"),
    KOLITSARAS("Κολιτσάρας"),
    TREMPELAS("Τρεμπέλας")
}

enum class VerseDividerStyle(val label: String) {
    NONE("Χωρίς"),
    ALTERNATING("Εναλλάξ"),
    LINES("Γραμμές")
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
    LITERATA("Κλασική"),
    INTER("Μοντέρνα")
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

    val bannerAsset: String
        get() = BookBanners.assetFor(slug)

    val isAppendix: Boolean
        get() = category == BookCategory.APPENDIX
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

private object BookBanners {
    private val bySlug = mapOf(
        "genesis" to "creation.webp",
        "exodos" to "moses_bush.webp",
        "leyitikon" to "aaron.webp",
        "arithmoi" to "moses.webp",
        "deyteronomion" to "moses.webp",
        "ihsoys" to "joshua.webp",
        "kritai" to "gideon.webp",
        "royth" to "ruth.webp",
        "basileion-1" to "samuel.webp",
        "basileion-2" to "david.webp",
        "basileion-3" to "elijah.webp",
        "basileion-4" to "elijah_chariot.webp",
        "paraleipomenon-1" to "david.webp",
        "paraleipomenon-2" to "solomon.webp",
        "esdras-1" to "ezra.webp",
        "esdras-2" to "ezra.webp",
        "neemias" to "nehemiah.webp",
        "tobit" to "tobit.webp",
        "ioydith" to "judith.webp",
        "esthir" to "esther.webp",
        "makkabaion-1" to "maccabees.webp",
        "makkabaion-2" to "maccabees.webp",
        "makkabaion-3" to "maccabees.webp",
        "makkabaion-4" to "maccabees.webp",
        "psalmoi" to "david.webp",
        "iob" to "job.webp",
        "paroimiai" to "solomon.webp",
        "ekklisiastis" to "solomon.webp",
        "asma" to "solomon.webp",
        "sofia" to "sophia.webp",
        "seirax" to "sophia.webp",
        "osie" to "hosea.webp",
        "amos" to "amos.webp",
        "mixaias" to "micah.webp",
        "ioil" to "joel.webp",
        "obdioy" to "obadiah.webp",
        "ionas" to "jonah.webp",
        "naoym" to "nahum.webp",
        "ambakoym" to "habakkuk.webp",
        "sofonias" to "zephaniah.webp",
        "aggaios" to "haggai.webp",
        "zaxarias" to "zechariah.webp",
        "malaxias" to "malachi.webp",
        "isaias" to "isaiah.webp",
        "ieremias" to "jeremiah.webp",
        "baroyx" to "baruch.webp",
        "thrinoi" to "jeremiah.webp",
        "epistoli" to "jeremiah.webp",
        "iezekiil" to "ezekiel.webp",
        "daniil" to "daniel.webp"
    )

    fun assetFor(slug: String): String = bySlug[slug] ?: "creation.webp"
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
