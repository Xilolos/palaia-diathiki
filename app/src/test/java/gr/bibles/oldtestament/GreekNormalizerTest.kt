package gr.bibles.oldtestament

import gr.bibles.oldtestament.data.BibleDatabase
import gr.bibles.oldtestament.data.GreekNormalizer
import gr.bibles.oldtestament.data.ReaderSettings
import gr.bibles.oldtestament.data.ReadingMode
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.data.SearchScope
import gr.bibles.oldtestament.updater.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GreekNormalizerTest {

    @Test
    fun normalizeStripsPolytonicDiacriticsAndFoldsFinalSigma() {
        val polytonic = "Ἐν ἀρχῇ ἐποίησεν ὁ Θεὸς τὸν οὐρανὸν καὶ τὴν γῆν."
        assertEquals(
            "εν αρχη εποιησεν ο θεοσ τον ουρανον και την γην",
            GreekNormalizer.normalize(polytonic)
        )
    }

    @Test
    fun normalizeHandlesMonotonicAndPunctuation() {
        val monotonic = "Μακάριος ἀνήρ, ὃς οὐκ ἐπορεύθη!"
        assertEquals(
            "μακαριοσ ανηρ οσ ουκ επορευθη",
            GreekNormalizer.normalize(monotonic)
        )
    }

    @Test
    fun buildFtsMatchQueryRespectsScopes() {
        val all = GreekNormalizer.buildFtsMatchQuery("εν αρχη", SearchScope.ALL)
        assertEquals("εν αρχη*", all)

        val kol = GreekNormalizer.buildFtsMatchQuery("Κύριος", SearchScope.KOLITSARAS)
        assertEquals("kolitsaras_norm:(κυριοσ*)", kol)

        val trem = GreekNormalizer.buildFtsMatchQuery("Θεός", SearchScope.TREMPELAS)
        assertEquals("trempelas_norm:(θεοσ*)", trem)
    }

    @Test
    fun findHighlightRangesMatchesPolytonicTextWithoutAccents() {
        val text = "Ἐν ἀρχῇ ἐποίησεν ὁ Θεὸς τὸν οὐρανὸν"
        val ranges = GreekNormalizer.findHighlightRanges(text, "αρχη θεος")
        assertTrue(ranges.size == 2)
        assertNotNull(ranges.first())
        assertEquals("ἀρχῇ", text.substring(ranges[0].first, ranges[0].last + 1))
        assertEquals("Θεὸς", text.substring(ranges[1].first, ranges[1].last + 1))
    }

    @Test
    fun semverComparisonWorksProperly() {
        assertTrue(AppUpdater.isNewerVersion("1.0.1", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("1.2.0", "1.1.9"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("0.9.9", "1.0.0"))
    }

    @Test
    fun cleanIntroTextFixesDropCapSpacesWhileKeepingValidArticles() {
        assertEquals(
            "Τὸ δεύτερον βιβλίον τῆς Πεντατεύχου",
            BibleDatabase.cleanIntroText("Τ ὸ δεύτερον βιβλίον τῆς Πεντατεύχου")
        )
        assertEquals(
            "ΗΣΑΪΑΣ ὁ προφήτης",
            BibleDatabase.cleanIntroText("Η ΣΑΪΑΣ ὁ προφήτης")
        )
        assertEquals(
            "ΟΥΔΕΝΟΣ ἄλλου θεοπνεύστου βιβλίου",
            BibleDatabase.cleanIntroText("Ο ΥΔΕΝΟΣ ἄλλου θεοπνεύστου βιβλίου")
        )
        assertEquals(
            "ΤΟ ΒΙΒΛΙΟΝ τοῦτο",
            BibleDatabase.cleanIntroText("Τ Ο ΒΙΒΛΙΟΝ τοῦτο")
        )
        assertEquals(
            "Η ΓΕΝΕΣΙΣ καὶ τὰ τέσσαρα",
            BibleDatabase.cleanIntroText("Η ΓΕΝΕΣΙΣ καὶ τὰ τέσσαρα")
        )
    }

    @Test
    fun toGreekUppercaseStripsAccentsAndKeepsDiaeresis() {
        assertEquals("ΙΣΤΟΡΙΚΑ", GreekNormalizer.toGreekUppercase("Ιστορικά"))
        assertEquals("ΠΟΙΗΤΙΚΑ & ΔΙΔΑΚΤΙΚΑ", GreekNormalizer.toGreekUppercase("Ποιητικά & Διδακτικά"))
        assertEquals("ΕΡΜΗΝΕΙΑ ΚΟΛΙΤΣΑΡΑ", GreekNormalizer.toGreekUppercase("Ερμηνεία Κολιτσάρα"))
        assertEquals("ΠΑΡΑΡΤΗΜΑ", GreekNormalizer.toGreekUppercase("Παράρτημα"))
        assertEquals("ΗΣΑΪΑΣ", GreekNormalizer.toGreekUppercase("Ησαΐας"))
    }

    @Test
    fun toGreekNumeralUsesTraditionalMilesianSystem() {
        val expected = mapOf(
            1 to "Α",
            2 to "Β",
            5 to "Ε",
            6 to "ΣΤ",
            9 to "Θ",
            10 to "Ι",
            11 to "ΙΑ",
            16 to "ΙΣΤ",
            20 to "Κ",
            26 to "ΚΣΤ",
            50 to "Ν",
            66 to "ΞΣΤ",
            90 to "Ϟ",
            96 to "ϞΣΤ",
            100 to "Ρ",
            106 to "ΡΣΤ",
            116 to "ΡΙΣΤ",
            146 to "ΡΜΣΤ",
            150 to "ΡΝ",
            151 to "ΡΝΑ"
        )
        expected.forEach { (num, numeral) ->
            assertEquals("Failed for $num", numeral, GreekNormalizer.toGreekNumeral(num))
        }
        assertEquals("0", GreekNormalizer.toGreekNumeral(0))
        assertEquals("16", GreekNormalizer.formatChapterNumber(16, useGreekNumerals = false))
        assertEquals("ΙΣΤ", GreekNormalizer.formatChapterNumber(16, useGreekNumerals = true))
    }

    @Test
    fun readingModesAndSearchScopesPutOriginalFirst() {
        assertEquals(
            listOf(
                ReadingMode.ORIGINAL,
                ReadingMode.KOLITSARAS,
                ReadingMode.TREMPELAS,
                ReadingMode.PARALLEL
            ),
            ReadingMode.entries
        )
        assertEquals(
            listOf(
                SearchScope.ALL,
                SearchScope.ORIGINAL,
                SearchScope.KOLITSARAS,
                SearchScope.TREMPELAS
            ),
            SearchScope.entries
        )
    }

    @Test
    fun autoThemeResolvesChosenLightAndDarkThemes() {
        val sepiaAmoled = ReaderSettings(
            followSystemTheme = true,
            autoLightTheme = ReadingTheme.SEPIA,
            autoDarkTheme = ReadingTheme.AMOLED
        )
        assertEquals(ReadingTheme.SEPIA, sepiaAmoled.resolveTheme(systemIsDark = false))
        assertEquals(ReadingTheme.AMOLED, sepiaAmoled.resolveTheme(systemIsDark = true))

        val paperNight = ReaderSettings(
            followSystemTheme = true,
            autoLightTheme = ReadingTheme.PAPER,
            autoDarkTheme = ReadingTheme.NIGHT
        )
        assertEquals(ReadingTheme.PAPER, paperNight.resolveTheme(systemIsDark = false))
        assertEquals(ReadingTheme.NIGHT, paperNight.resolveTheme(systemIsDark = true))
    }
}
