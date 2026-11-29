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
 * Tinymist only resolves positions that lie *inside* a piece of rendered text. Blank lines, comments,
 * markup characters (`=`, `-`, `#`...), code lines and the very first character of a word resolve to
 * nothing, in which case the preview simply does not move. There is no feedback about this, so the
 * functions return several candidates, nearest first: the caller sends them from the least to the most
 * preferred one, so the preview ends up at the nearest position that actually exists in the document.
 */
object ScrollTargets {
    private const val MAX_LOOKAHEAD = 30
    private const val MAX_CANDIDATES = 4

    /** Candidates for a caret at [line] / [column], nearest first. */
    fun forCaret(lines: LineSource, line: Int, column: Int): List<SourcePosition> =
        candidates(lines, line, column)

    /** Candidates for the line in the middle of the editor viewport, nearest first. */
    fun forVisibleLine(lines: LineSource, line: Int): List<SourcePosition> =
        candidates(lines, line, null)

    private fun candidates(lines: LineSource, startLine: Int, column: Int?): List<SourcePosition> {
        if (startLine !in 0 until lines.lineCount) return emptyList()
        val result = ArrayList<SourcePosition>(MAX_CANDIDATES)
        val end = minOf(lines.lineCount, startLine + MAX_LOOKAHEAD)
        for (line in startLine until end) {
            val text = lines.lineText(line)
            if (isComment(text)) continue
            // The caret column only applies to the line the caret is on.
            val character = wordPosition(text, if (line == startLine) column else null) ?: continue
            result += SourcePosition(line, character)
            if (result.size == MAX_CANDIDATES) break
        }
        return result
    }

    /**
     * A character index inside a word of [text]: inside the word at/after [column] if given, otherwise
     * inside the longest word (the most likely prose). `null` if the line has no words.
     */
    private fun wordPosition(text: String, column: Int?): Int? {
        val words = wordRanges(text)
        if (words.isEmpty()) return null
        val word = if (column == null) {
            words.maxByOrNull { it.last - it.first }!!
        } else {
            words.firstOrNull { column in it.first..it.last + 1 }
                ?: words.firstOrNull { it.first > column }
                ?: words.last()
        }
        val length = word.last - word.first + 1
        val wanted = if (column != null && column in word.first..word.last + 1) column else word.first + length / 2
        // The first character of a word does not resolve, so stay strictly inside (unless it has one char).
        return if (length >= 2) wanted.coerceIn(word.first + 1, word.last) else word.first
    }

    private fun wordRanges(text: String): List<IntRange> {
        val ranges = ArrayList<IntRange>()
        var start = -1
        for (index in text.indices) {
            if (text[index].isLetterOrDigit()) {
                if (start < 0) start = index
            } else if (start >= 0) {
                ranges += start until index
                start = -1
            }
        }
        if (start >= 0) ranges += start until text.length
        return ranges
    }

    private fun isComment(text: String): Boolean {
        val first = text.indexOfFirst { !it.isWhitespace() }
        return first >= 0 && text.startsWith("//", first)
    }
}
