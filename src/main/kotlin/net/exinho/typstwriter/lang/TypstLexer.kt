package net.exinho.typstwriter.lang

import com.intellij.lexer.LexerBase
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType

/**
 * A hand-written, stateless lexer for Typst markup.
 *
 * Every token is fully contained in a single lexer step (multi-line comments, raw blocks and math
 * included), so the lexer state is always `0` and incremental re-lexing is trivial.
 */
class TypstLexer : LexerBase() {
    private var buffer: CharSequence = ""
    private var endOffset = 0
    private var tokenStart = 0
    private var tokenEnd = 0
    private var tokenType: IElementType? = null

    override fun start(buffer: CharSequence, startOffset: Int, endOffset: Int, initialState: Int) {
        this.buffer = buffer
        this.endOffset = endOffset
        this.tokenStart = startOffset
        this.tokenEnd = startOffset
        advance()
    }

    override fun getState(): Int = 0

    override fun getTokenType(): IElementType? = tokenType

    override fun getTokenStart(): Int = tokenStart

    override fun getTokenEnd(): Int = tokenEnd

    override fun advance() {
        tokenStart = tokenEnd
        if (tokenStart >= endOffset) {
            tokenType = null
            return
        }
        tokenType = lexToken(tokenStart)
    }

    override fun getBufferSequence(): CharSequence = buffer

    override fun getBufferEnd(): Int = endOffset

    /** Lexes one token starting at [start], sets [tokenEnd] and returns the token type. */
    private fun lexToken(start: Int): IElementType {
        val c = buffer[start]
        return when {
            c.isWhitespace() -> {
                tokenEnd = scanWhile(start) { it.isWhitespace() }
                TokenType.WHITE_SPACE
            }
            c == '/' && charAt(start + 1) == '/' -> {
                tokenEnd = scanWhile(start) { it != '\n' }
                TypstTokenTypes.LINE_COMMENT
            }
            c == '/' && charAt(start + 1) == '*' -> {
                tokenEnd = scanBlockComment(start)
                TypstTokenTypes.BLOCK_COMMENT
            }
            c == '=' && isAtLineStart(start) && isHeadingMarker(start) -> {
                tokenEnd = scanWhile(start) { it != '\n' }
                TypstTokenTypes.HEADING
            }
            c == '`' -> {
                tokenEnd = scanRaw(start)
                TypstTokenTypes.RAW
            }
            c == '$' -> {
                tokenEnd = scanMath(start)
                TypstTokenTypes.MATH
            }
            c == '#' -> lexHash(start)
            c == '<' && isLabel(start) -> {
                tokenEnd = scanWhile(start + 1) { isNameChar(it) } + 1
                TypstTokenTypes.LABEL
            }
            c == '@' && isNameStart(charAt(start + 1)) -> {
                tokenEnd = scanWhile(start + 1) { isNameChar(it) }
                TypstTokenTypes.REFERENCE
            }
            c == '\\' -> {
                val next = charAt(start + 1)
                tokenEnd = if (next == NONE || next == '\n') start + 1 else start + 2
                TypstTokenTypes.ESCAPE
            }
            c == '*' || c == '_' -> {
                tokenEnd = start + 1
                TypstTokenTypes.EMPHASIS_DELIMITER
            }
            (c == '-' || c == '+') && isAtLineStart(start) && charAt(start + 1) == ' ' -> {
                tokenEnd = start + 1
                TypstTokenTypes.LIST_MARKER
            }
            else -> {
                // Plain text: always consume at least one character, then a run of "boring" ones.
                tokenEnd = scanWhile(start + 1) { !isSpecial(it) }
                TypstTokenTypes.TEXT
            }
        }
    }

    private fun lexHash(start: Int): IElementType {
        if (!isNameStart(charAt(start + 1))) {
            tokenEnd = start + 1
            return TypstTokenTypes.HASH
        }
        val nameEnd = scanWhile(start + 1) { isIdentifierChar(it) }
        tokenEnd = nameEnd
        val name = buffer.subSequence(start + 1, nameEnd).toString()
        return if (name in KEYWORDS) TypstTokenTypes.KEYWORD else TypstTokenTypes.HASH_IDENTIFIER
    }

    private fun isHeadingMarker(start: Int): Boolean {
        val afterMarkers = scanWhile(start) { it == '=' }
        val next = charAt(afterMarkers)
        return next == ' ' || next == '\t'
    }

    private fun isLabel(start: Int): Boolean {
        if (!isNameStart(charAt(start + 1))) return false
        val nameEnd = scanWhile(start + 1) { isNameChar(it) }
        return charAt(nameEnd) == '>'
    }

    private fun isAtLineStart(offset: Int): Boolean {
        var i = offset - 1
        while (i >= 0) {
            val ch = buffer[i]
            if (ch == '\n') return true
            if (ch != ' ' && ch != '\t') return false
            i--
        }
        return true
    }

    private fun scanBlockComment(start: Int): Int {
        var depth = 0
        var i = start
        while (i < endOffset) {
            if (buffer[i] == '/' && charAt(i + 1) == '*') {
                depth++
                i += 2
            } else if (buffer[i] == '*' && charAt(i + 1) == '/') {
                depth--
                i += 2
                if (depth == 0) return i
            } else {
                i++
            }
        }
        return endOffset
    }

    private fun scanRaw(start: Int): Int {
        val fenceLength = scanWhile(start) { it == '`' } - start
        // `` is an empty raw element.
        if (fenceLength == 2) return start + 2
        var i = start + fenceLength
        while (i < endOffset) {
            if (buffer[i] == '`') {
                val runEnd = scanWhile(i) { it == '`' }
                if (runEnd - i == fenceLength) return runEnd
                i = runEnd
            } else {
                i++
            }
        }
        return endOffset
    }

    private fun scanMath(start: Int): Int {
        var i = start + 1
        while (i < endOffset) {
            when (buffer[i]) {
                '\\' -> i += 2
                '$' -> return i + 1
                else -> i++
            }
        }
        return endOffset
    }

    private inline fun scanWhile(from: Int, predicate: (Char) -> Boolean): Int {
        var i = from
        while (i < endOffset && predicate(buffer[i])) i++
        return i
    }

    private fun charAt(offset: Int): Char = if (offset in 0 until endOffset) buffer[offset] else NONE

    private fun isNameStart(c: Char): Boolean = c.isLetter() || c == '_'

    /** Characters allowed in labels and references. */
    private fun isNameChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c == '-' || c == '.' || c == ':'

    /** Characters allowed in identifiers after `#`; `.` is excluded so `#foo.bar` highlights `foo` only. */
    private fun isIdentifierChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c == '-'

    private fun isSpecial(c: Char): Boolean = c.isWhitespace() || c in SPECIAL_CHARS

    private companion object {
        const val NONE = '\u0000'
        const val SPECIAL_CHARS = "/=`$#<@\\*_-+"

        val KEYWORDS = setOf(
            "let", "set", "show", "if", "else", "for", "while", "in", "not", "and", "or",
            "import", "include", "return", "break", "continue", "context", "as", "none", "auto",
            "true", "false",
        )
    }
}
