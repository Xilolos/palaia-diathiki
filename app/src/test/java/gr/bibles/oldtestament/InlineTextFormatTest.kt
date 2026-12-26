package gr.bibles.oldtestament

import androidx.compose.ui.text.font.FontWeight
import gr.bibles.oldtestament.data.GreekNormalizer
import gr.bibles.oldtestament.ui.components.parseInlineBold
import gr.bibles.oldtestament.ui.components.stripInlineBold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineTextFormatTest {

    @Test
    fun stripInlineBold_removesTagsAndKeepsPlainText() {
        assertEquals("απλό κείμενο", stripInlineBold("απλό κείμενο"))
        assertEquals("αὕτη ἡ βίβλος γενέσεως", stripInlineBold("αὕτη ἡ βίβλος <b>γενέσεως</b>"))
        assertEquals("Γένεσιν καὶ Ἔξοδος", stripInlineBold("<b>Γένεσιν</b> καὶ <b>Ἔξοδος</b>"))
    }

    @Test
    fun parseInlineBold_appliesBoldSpanToTaggedWord() {
        val parsed = parseInlineBold("βίβλος <b>γενέσεως</b> οὐρανοῦ")
        assertEquals("βίβλος γενέσεως οὐρανοῦ", parsed.text)
        assertEquals(1, parsed.spanStyles.size)
        val span = parsed.spanStyles.first()
        assertEquals(FontWeight.Bold, span.item.fontWeight)
        assertEquals("γενέσεως", parsed.text.substring(span.start, span.end))
    }

    @Test
    fun parseInlineBold_handlesMultipleAndUnclosedTagsSafely() {
        val multi = parseInlineBold("<b>Γένεσιν</b> καὶ <b>Ἔξοδος</b>")
        assertEquals("Γένεσιν καὶ Ἔξοδος", multi.text)
        assertEquals(2, multi.spanStyles.size)

        val unclosed = parseInlineBold("αρχή <b>μέση")
        assertEquals("αρχή μέση", unclosed.text)
        assertTrue(unclosed.spanStyles.isEmpty())
    }

    @Test
    fun greekNormalizer_ignoresBoldMarkup() {
        assertEquals("γενεσεωσ", GreekNormalizer.normalize("<b>γενέσεως</b>"))
        val ranges = GreekNormalizer.findHighlightRanges("βίβλος <b>γενέσεως</b>", "γενέσεως")
        assertEquals(1, ranges.size)
    }
}
