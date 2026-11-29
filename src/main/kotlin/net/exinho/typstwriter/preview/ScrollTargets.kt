package net.exinho.typstwriter.preview

/** A 0-based position in a source file. */
data class SourcePosition(val line: Int, val character: Int)

/** Read access to the lines of a document, so the logic below does not depend on the editor. */
interface LineSource {
    val lineCount: Int
    fun lineText(line: Int): String
}

/**
 * Picks source positions that Tinymist can map to a place in the rendered document.
 *
 * Tinymist only resolves positions that lie *inside* a piece of rendered text. Blank lines, comments
 * and the very first character of a text run resolve to nothing, in which case the preview simply
 * does not move. These helpers therefore nudge a position into the text.
 */
object ScrollTargets {
    private const val MAX_LOOKAHEAD = 30

    /** The position to scroll to for a caret at [line] / [column]. */
    fun forCaret(lines: LineSource, line: Int, column: Int): SourcePosition? {
        if (line !in 0 until lines.lineCount) return null
        val content = contentRange(lines.lineText(line)) ?: return forVisibleLine(lines, line)
        return SourcePosition(line, (column + 1).coerceIn(content.first + 1, maxOf(content.first + 1, content.last)))
    }

    /** The position to scroll to when [line] is the line in the middle of the editor viewport. */
    fun forVisibleLine(lines: LineSource, line: Int): SourcePosition? {
        val start = line.coerceAtLeast(0)
        val end = minOf(lines.lineCount, start + MAX_LOOKAHEAD)
        for (candidate in start until end) {
            val content = contentRange(lines.lineText(candidate)) ?: continue
            return SourcePosition(candidate, (content.first + content.last) / 2)
        }
        return null
    }

    /** The range of non-blank characters of a line, or `null` for blank and comment-only lines. */
    private fun contentRange(text: String): IntRange? {
        val first = text.indexOfFirst { !it.isWhitespace() }
        if (first < 0 || text.startsWith("//", first)) return null
        val last = text.indexOfLast { !it.isWhitespace() }
        return first..last
    }
}
