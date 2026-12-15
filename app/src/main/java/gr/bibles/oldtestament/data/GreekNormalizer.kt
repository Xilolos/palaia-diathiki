package gr.bibles.oldtestament.data

import java.text.Normalizer
import java.util.Locale

object GreekNormalizer {
    private val COMBINING_MARKS_REGEX = Regex("\\p{Mn}+")
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    /**
     * Normalizes polytonic/monotonic Greek text to lowercase, accent-free form
     * with final sigma (ς) folded to medial sigma (σ).
     * Matches Python's normalize_greek() in tools/scrape_bibles.py.
     */
    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val nfd = Normalizer.normalize(input, Normalizer.Form.NFD)
        val stripped = COMBINING_MARKS_REGEX.replace(nfd, "")
        val lower = stripped.lowercase().replace('ς', 'σ')
        val cleaned = NON_ALNUM_REGEX.replace(lower, " ")
        return MULTI_SPACE_REGEX.replace(cleaned, " ").trim()
    }

    /**
     * Converts Greek strings to uppercase without tonic accents (e.g. "Ιστορικά" -> "ΙΣΤΟΡΙΚΑ")
     * while preserving diaeresis (¨).
     */
    fun toGreekUppercase(text: String): String {
        val nfd = Normalizer.normalize(text, Normalizer.Form.NFD)
        val sb = StringBuilder(nfd.length)
        for (ch in nfd) {
            if (ch == '\u0308' || Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) {
                sb.append(ch)
            }
        }
        return Normalizer.normalize(sb.toString(), Normalizer.Form.NFC)
            .uppercase(Locale("el", "GR"))
    }

    fun tokenize(input: String): List<String> =
        normalize(input)
            .split(' ')
            .filter { it.isNotBlank() }

    /**
     * Builds an FTS4 MATCH expression from user input.
     * Supports multi-word queries and prefix matching on the last token.
     */
    fun buildFtsMatchQuery(rawQuery: String, scope: SearchScope): String? {
        val tokens = tokenize(rawQuery)
        if (tokens.isEmpty()) return null

        val termExpr = tokens.mapIndexed { idx, token ->
            if (idx == tokens.lastIndex && token.length >= 2) "$token*" else token
        }.joinToString(" ")

        return when (scope) {
            SearchScope.ALL -> termExpr
            SearchScope.ORIGINAL -> "lxx_norm:($termExpr)"
            SearchScope.KOLITSARAS -> "kolitsaras_norm:($termExpr)"
            SearchScope.TREMPELAS -> "trempelas_norm:($termExpr)"
        }
    }

    /**
     * Finds character ranges in the original (accented/polytonic) text
     * corresponding to normalized query tokens so search results highlight accurately.
     */
    fun findHighlightRanges(originalText: String, rawQuery: String): List<IntRange> {
        val tokens = tokenize(rawQuery).filter { it.length >= 2 }
        if (tokens.isEmpty() || originalText.isEmpty()) return emptyList()

        // Map each normalized character back to its index in originalText
        val normChars = StringBuilder(originalText.length)
        val origIndices = ArrayList<Int>(originalText.length)

        for (i in originalText.indices) {
            val ch = originalText[i]
            val nfd = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
            for (c in nfd) {
                if (Character.getType(c).toByte() != Character.NON_SPACING_MARK) {
                    val mapped = c.lowercaseChar().let { if (it == 'ς') 'σ' else it }
                    if (mapped.isLetterOrDigit()) {
                        normChars.append(mapped)
                        origIndices.add(i)
                    } else {
                        normChars.append(' ')
                        origIndices.add(i)
                    }
                }
            }
        }

        val normString = normChars.toString()
        val ranges = mutableListOf<IntRange>()
        for (token in tokens) {
            var start = 0
            while (true) {
                val found = normString.indexOf(token, startIndex = start)
                if (found < 0) break
                val atWordStart = found == 0 || normString[found - 1] == ' '
                if (atWordStart) {
                    val startOrig = origIndices[found]
                    val endIdx = (found + token.length - 1).coerceAtMost(origIndices.lastIndex)
                    val endOrig = origIndices[endIdx]
                    ranges.add(startOrig..endOrig)
                }
                start = found + token.length
            }
        }
        return ranges.sortedBy { it.first }
    }
}
