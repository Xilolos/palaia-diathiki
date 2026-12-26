package gr.bibles.oldtestament.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private const val BOLD_OPEN = "<b>"
private const val BOLD_CLOSE = "</b>"

/**
 * Strips inline `<b>` / `</b>` emphasis tags for search indexing, clipboard copy,
 * sharing, and plain-text previews.
 */
fun stripInlineBold(text: String): String {
    if (!text.contains(BOLD_OPEN) && !text.contains(BOLD_CLOSE)) return text
    return text.replace(BOLD_OPEN, "").replace(BOLD_CLOSE, "")
}

/**
 * Appends text to an [AnnotatedString.Builder], rendering `<b>...</b>` segments as bold.
 * Unclosed `<b>` tags are safely rendered as plain text (without exposing raw tag chars).
 */
fun AnnotatedString.Builder.appendInlineBold(text: String) {
    if (!text.contains(BOLD_OPEN)) {
        append(if (text.contains(BOLD_CLOSE)) text.replace(BOLD_CLOSE, "") else text)
        return
    }
    var cursor = 0
    while (cursor < text.length) {
        val openIdx = text.indexOf(BOLD_OPEN, startIndex = cursor)
        if (openIdx < 0) {
            append(text.substring(cursor).replace(BOLD_CLOSE, ""))
            break
        }
        if (openIdx > cursor) {
            append(text.substring(cursor, openIdx).replace(BOLD_CLOSE, ""))
        }
        val contentStart = openIdx + BOLD_OPEN.length
        val closeIdx = text.indexOf(BOLD_CLOSE, startIndex = contentStart)
        if (closeIdx < 0) {
            // Unclosed tag: render remaining text normally without raw tag
            append(text.substring(contentStart))
            break
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(text.substring(contentStart, closeIdx))
        }
        cursor = closeIdx + BOLD_CLOSE.length
    }
}

/**
 * Parses inline `<b>...</b>` tags into a Compose [AnnotatedString].
 */
fun parseInlineBold(text: String): AnnotatedString {
    if (!text.contains(BOLD_OPEN) && !text.contains(BOLD_CLOSE)) {
        return AnnotatedString(text)
    }
    return buildAnnotatedString {
        appendInlineBold(text)
    }
}
