package net.exinho.typstwriter.lang

import com.intellij.lexer.LexerBase
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType

/**
 * A hand-written lexer for Typst that follows the three syntax modes (markup, code, math).
 *
 * The lexer keeps a stack of open contexts (content blocks, parentheses, braces, formulas, `#let`
 * statements) plus flags of the current context (strong, emphasis, heading, ...). Each distinct
 * combination is interned in [TypstLexerStates] and the lexer state is its id, so incremental
 * re-lexing works: the state at the start of a token fully determines how it is lexed.
 *
 * Every token is fully contained in one lexer step (comments, strings and raw blocks included).
 */
class TypstLexer : LexerBase() {
    private var buffer: CharSequence = ""
    private var endOffset = 0
    private var tokenStart = 0
    private var tokenEnd = 0
    private var tokenType: IElementType? = null
    private var tokenState = 0

    private var flags = 0
    private var stack: Frame? = null

    // Most tokens do not change the state; avoid the table lookup for them.
    private var cachedFlags = 0
    private var cachedStack: Frame? = null
    private var cachedId = 0

    override fun start(buffer: CharSequence, startOffset: Int, endOffset: Int, initialState: Int) {
        this.buffer = buffer
        this.endOffset = endOffset
        this.tokenStart = startOffset
        this.tokenEnd = startOffset
        val state = TypstLexerStates.state(initialState)
        this.flags = state.flags
        this.stack = state.stack
        advance()
    }

    override fun getState(): Int = tokenState

    override fun getTokenType(): IElementType? = tokenType

    override fun getTokenStart(): Int = tokenStart

    override fun getTokenEnd(): Int = tokenEnd

    override fun advance() {
        tokenStart = tokenEnd
        if (tokenStart >= endOffset) {
            tokenType = null
            return
        }
        if (flags != cachedFlags || stack !== cachedStack) {
            cachedFlags = flags
            cachedStack = stack
            cachedId = TypstLexerStates.id(flags, stack)
        }
        tokenState = cachedId
        // CHAIN and AFTER_LET only apply to the very next (non-blank) token.
        val chain = flags and CHAIN != 0
        val afterLet = flags and AFTER_LET != 0
        flags = flags and (CHAIN or AFTER_LET).inv()
        val stackBefore = stack
        tokenType = lexToken(tokenStart, chain, afterLet)
        if (tokenType == TokenType.WHITE_SPACE && stack === stackBefore) {
            if (afterLet) flags = flags or AFTER_LET
        }
    }

    override fun getBufferSequence(): CharSequence = buffer

    override fun getBufferEnd(): Int = endOffset

    // ---- Stack handling ---------------------------------------------------------------------

    private fun top(): Int = stack?.kind ?: ROOT

    /** Opens a context; the current flags are restored when it is closed. */
    private fun push(kind: Int): Boolean {
        val depth = (stack?.depth ?: 0) + 1
        if (depth > MAX_DEPTH) return false
        stack = Frame(kind, flags and (CHAIN or AFTER_LET).inv(), stack, depth)
        flags = 0
        return true
    }

    private fun pop() {
        val frame = stack ?: return
        stack = frame.parent
        flags = frame.savedFlags
    }

    /** Closes the context matching [closer], also ending open statements on top of it. */
    private fun close(closer: Char) {
        var frame = stack
        while (frame != null && frame.kind == STATEMENT) frame = frame.parent
        val kind = frame?.kind ?: return
        val matches = when (closer) {
            ')' -> kind == PAREN || kind == CHAIN_PAREN
            ']' -> kind == BLOCK || kind == CHAIN_BLOCK
            '}' -> kind == BRACE
            else -> false
        }
        if (!matches) return
        stack = frame
        pop()
        if (kind == CHAIN_PAREN || kind == CHAIN_BLOCK) flags = flags or CHAIN
        // `#if x [a] text`: a statement ends with its body unless it continues (`else`, `.x`, `+ 1`, ...).
        if ((kind == BLOCK || kind == CHAIN_BLOCK || kind == BRACE) && top() == STATEMENT && !continuesStatement(tokenEnd)) {
            pop()
        }
    }

    private fun continuesStatement(from: Int): Boolean {
        if (isElseAhead(from)) return true
        val next = charAt(scanWhile(from) { it == ' ' || it == '\t' })
        return next in ".[(+-*/=<>&|,:"
    }

    private fun isMarkup(kind: Int) = kind == ROOT || kind == BLOCK || kind == CHAIN_BLOCK

    // ---- Dispatch ---------------------------------------------------------------------------

    private fun lexToken(start: Int, chain: Boolean, afterLet: Boolean): IElementType {
        val c = buffer[start]
        val kind = top()
        if (chain) {
            val chained = if (isMarkup(kind) || kind == MATH) lexChain(start, c) else lexParameterList(start, c)
            if (chained != null) return chained
        }
        return when {
            c.isWhitespace() -> lexWhitespace(start, kind)
            c == '/' && charAt(start + 1) == '/' -> {
                tokenEnd = scanWhile(start) { it != '\n' }
                TypstTokenTypes.LINE_COMMENT
            }
            c == '/' && charAt(start + 1) == '*' -> {
                tokenEnd = scanBlockComment(start)
                TypstTokenTypes.BLOCK_COMMENT
            }
            kind == MATH -> lexMath(start, c)
            isMarkup(kind) -> lexMarkup(start, c)
            else -> lexCode(start, c, kind, afterLet)
        }
    }

    private fun lexWhitespace(start: Int, kind: Int): IElementType {
        val end = scanWhile(start) { it.isWhitespace() }
        tokenEnd = end
        var newlines = 0
        for (i in start until end) if (buffer[i] == '\n') newlines++
        if (newlines > 0) {
            if (isMarkup(kind)) {
                flags = flags and (HEADING or TERM).inv()
                if (newlines >= 2) flags = flags and (STRONG or EMPH).inv()
            } else if (kind == STATEMENT && !isElseAhead(end)) {
                pop()
            }
        }
        return TokenType.WHITE_SPACE
    }

    /** Continuation of a `#` expression: call arguments, content blocks and field access. */
    private fun lexChain(start: Int, c: Char): IElementType? {
        when {
            c == '(' -> if (push(CHAIN_PAREN)) {
                tokenEnd = start + 1
                return TypstTokenTypes.BRACKET
            }
            c == '[' -> if (push(CHAIN_BLOCK)) {
                tokenEnd = start + 1
                return TypstTokenTypes.BRACKET
            }
            c == '.' && isNameStart(charAt(start + 1)) -> {
                val nameEnd = scanWhile(start + 1) { isIdentifierChar(it) }
                tokenEnd = nameEnd
                flags = flags or CHAIN
                return if (isCallAhead(nameEnd)) TypstTokenTypes.FUNCTION_CALL else TypstTokenTypes.PROPERTY
            }
        }
        return null
    }

    /** The `(` directly after the name in `let name(`: opens a parameter list. */
    private fun lexParameterList(start: Int, c: Char): IElementType? {
        if (c != '(' || !push(PAREN)) return null
        flags = flags or PARAMS
        tokenEnd = start + 1
        return TypstTokenTypes.BRACKET
    }

    // ---- Markup -----------------------------------------------------------------------------

    private fun lexMarkup(start: Int, c: Char): IElementType {
        return when {
            c == '=' && isAtLineStart(start) && isHeadingMarker(start) -> {
                tokenEnd = scanWhile(start) { it == '=' }
                flags = flags or HEADING
                TypstTokenTypes.HEADING_MARKER
            }
            c == '`' -> {
                tokenEnd = scanRaw(start)
                TypstTokenTypes.RAW
            }
            c == '$' -> {
                tokenEnd = start + 1
                push(MATH)
                TypstTokenTypes.MATH_DELIMITER
            }
            c == '#' -> lexHash(start)
            c == '<' && isLabel(start) -> {
                tokenEnd = scanLabel(start)
                TypstTokenTypes.LABEL
            }
            c == '@' && isNameStart(charAt(start + 1)) -> {
                tokenEnd = scanReference(start)
                TypstTokenTypes.REFERENCE
            }
            c == '\\' -> lexEscape(start)
            (c == '*' || c == '_') && !isInWord(start) -> {
                tokenEnd = start + 1
                if (c == '*') {
                    flags = flags xor STRONG
                    TypstTokenTypes.STRONG_DELIMITER
                } else {
                    flags = flags xor EMPH
                    TypstTokenTypes.EMPH_DELIMITER
                }
            }
            c == ']' && (top() == BLOCK || top() == CHAIN_BLOCK) -> {
                tokenEnd = start + 1
                close(']')
                TypstTokenTypes.BRACKET
            }
            c == ':' && flags and TERM != 0 -> {
                tokenEnd = start + 1
                flags = flags and TERM.inv()
                TypstTokenTypes.LIST_MARKER
            }
            isAtLineStart(start) && isListMarker(start) -> {
                tokenEnd = scanListMarker(start)
                if (c == '/') flags = flags or TERM
                TypstTokenTypes.LIST_MARKER
            }
            isShorthand(start) -> {
                tokenEnd = scanShorthand(start)
                TypstTokenTypes.SHORTHAND
            }
            isUrlStart(start) -> {
                tokenEnd = scanUrl(start)
                TypstTokenTypes.LINK
            }
            else -> {
                // Plain text: always consume at least one character, then a run of "boring" ones.
                var i = start + 1
                while (i < endOffset && !isTextBreak(i)) i++
                tokenEnd = i
                textType()
            }
        }
    }

    private fun textType(): IElementType = when {
        flags and HEADING != 0 -> TypstTokenTypes.HEADING_TEXT
        flags and TERM != 0 -> TypstTokenTypes.TERM
        flags and STRONG != 0 && flags and EMPH != 0 -> TypstTokenTypes.STRONG_EMPH_TEXT
        flags and STRONG != 0 -> TypstTokenTypes.STRONG_TEXT
        flags and EMPH != 0 -> TypstTokenTypes.EMPH_TEXT
        else -> TypstTokenTypes.TEXT
    }

    private fun lexEscape(start: Int): IElementType {
        val next = charAt(start + 1)
        tokenEnd = when {
            next == NONE || next == '\n' -> start + 1
            // Unicode escape: \u{1F600}
            next == 'u' && charAt(start + 2) == '{' -> {
                val close = scanWhile(start + 3) { it.isLetterOrDigit() }
                if (charAt(close) == '}') close + 1 else start + 2
            }
            else -> start + 2
        }
        return TypstTokenTypes.ESCAPE
    }

    /** `#` in markup or math: keyword, function call, variable, or the start of a code block. */
    private fun lexHash(start: Int): IElementType {
        val next = charAt(start + 1)
        when (next) {
            '{', '(', '[' -> {
                tokenEnd = start + 2
                push(when (next) { '{' -> BRACE; '(' -> PAREN; else -> BLOCK })
                return TypstTokenTypes.BRACKET
            }
            '"' -> {
                tokenEnd = scanString(start + 1)
                return TypstTokenTypes.STRING
            }
        }
        if (!isNameStart(next)) {
            tokenEnd = start + 1
            return TypstTokenTypes.HASH
        }
        val nameEnd = scanWhile(start + 1) { isIdentifierChar(it) }
        tokenEnd = nameEnd
        val name = buffer.subSequence(start + 1, nameEnd).toString()
        return when {
            name in STATEMENT_KEYWORDS -> {
                push(STATEMENT)
                if (name == "let") flags = flags or AFTER_LET
                TypstTokenTypes.KEYWORD
            }
            name in KEYWORDS -> TypstTokenTypes.KEYWORD
            name in LITERALS -> TypstTokenTypes.LITERAL
            else -> {
                flags = flags or CHAIN
                if (isCallAhead(nameEnd)) TypstTokenTypes.FUNCTION_CALL else TypstTokenTypes.IDENTIFIER
            }
        }
    }

    // ---- Code -------------------------------------------------------------------------------

    private fun lexCode(start: Int, c: Char, kind: Int, afterLet: Boolean): IElementType {
        return when {
            c == '"' -> {
                tokenEnd = scanString(start)
                TypstTokenTypes.STRING
            }
            c.isDigit() || (c == '.' && charAt(start + 1).isDigit() && !isNameChar(charAt(start - 1))) -> {
                tokenEnd = scanNumber(start, allowUnit = true)
                TypstTokenTypes.NUMBER
            }
            isNameStart(c) -> lexCodeIdentifier(start, kind, afterLet)
            c == '(' -> {
                tokenEnd = start + 1
                // `(a, b) => ...`: the parentheses hold closure parameters.
                if (push(PAREN) && isClosureParameterList(start)) flags = flags or PARAMS
                TypstTokenTypes.BRACKET
            }
            c == '{' || c == '[' -> {
                tokenEnd = start + 1
                push(if (c == '{') BRACE else BLOCK)
                TypstTokenTypes.BRACKET
            }
            c == ')' || c == '}' || c == ']' -> {
                tokenEnd = start + 1
                close(c)
                TypstTokenTypes.BRACKET
            }
            c == '$' -> {
                tokenEnd = start + 1
                push(MATH)
                TypstTokenTypes.MATH_DELIMITER
            }
            c == '`' -> {
                tokenEnd = scanRaw(start)
                TypstTokenTypes.RAW
            }
            c == '<' && isLabel(start) && isOperandPosition(start) -> {
                tokenEnd = scanLabel(start)
                TypstTokenTypes.LABEL
            }
            c == ',' || c == ':' -> {
                tokenEnd = start + 1
                TypstTokenTypes.PUNCTUATION
            }
            c == ';' -> {
                tokenEnd = start + 1
                if (kind == STATEMENT) pop()
                TypstTokenTypes.PUNCTUATION
            }
            c in CODE_OPERATOR_CHARS -> {
                tokenEnd = scanOperator(start, CODE_OPERATOR_CHARS)
                TypstTokenTypes.OPERATOR
            }
            else -> {
                tokenEnd = start + 1
                TypstTokenTypes.PUNCTUATION
            }
        }
    }

    private fun lexCodeIdentifier(start: Int, kind: Int, afterLet: Boolean): IElementType {
        val nameEnd = scanWhile(start) { isIdentifierChar(it) }
        tokenEnd = nameEnd
        val afterDot = charAt(start - 1) == '.' && charAt(start - 2) != '.'
        if (!afterDot) {
            val name = buffer.subSequence(start, nameEnd).toString()
            if (name in STATEMENT_KEYWORDS || name in KEYWORDS) {
                if (name == "let") flags = flags or AFTER_LET
                return TypstTokenTypes.KEYWORD
            }
            if (name in LITERALS) return TypstTokenTypes.LITERAL
        }
        val inParens = kind == PAREN || kind == CHAIN_PAREN
        return when {
            afterLet && charAt(nameEnd) == '(' -> {
                // `let name(...)`: the next `(` opens the parameter list.
                flags = flags or CHAIN
                TypstTokenTypes.FUNCTION_DECLARATION
            }
            isCallAhead(nameEnd) -> TypstTokenTypes.FUNCTION_CALL
            afterDot -> TypstTokenTypes.PROPERTY
            inParens && charAt(nameEnd) == ':' && charAt(nameEnd + 1) != ':' -> TypstTokenTypes.PARAMETER
            isArrowAhead(nameEnd) -> TypstTokenTypes.PARAMETER
            inParens && flags and PARAMS != 0 && isParameterPosition(start) -> TypstTokenTypes.PARAMETER
            else -> TypstTokenTypes.IDENTIFIER
        }
    }

    // ---- Math -------------------------------------------------------------------------------

    private fun lexMath(start: Int, c: Char): IElementType {
        return when {
            c == '$' -> {
                tokenEnd = start + 1
                pop()
                TypstTokenTypes.MATH_DELIMITER
            }
            c == '"' -> {
                tokenEnd = scanString(start)
                TypstTokenTypes.STRING
            }
            c == '#' -> lexHash(start)
            c == '\\' -> lexEscape(start)
            c == '`' -> {
                tokenEnd = scanRaw(start)
                TypstTokenTypes.RAW
            }
            c.isDigit() -> {
                tokenEnd = scanNumber(start, allowUnit = false)
                TypstTokenTypes.NUMBER
            }
            c.isLetter() -> lexMathIdentifier(start)
            c in "()[]{}" -> {
                tokenEnd = start + 1
                TypstTokenTypes.BRACKET
            }
            c in MATH_STRUCTURE_CHARS -> {
                tokenEnd = start + 1
                TypstTokenTypes.MATH_OPERATOR
            }
            c in MATH_OPERATOR_CHARS -> {
                tokenEnd = scanOperator(start, MATH_OPERATOR_CHARS)
                TypstTokenTypes.OPERATOR
            }
            else -> {
                tokenEnd = start + 1
                TypstTokenTypes.MATH_VARIABLE
            }
        }
    }

    private fun lexMathIdentifier(start: Int): IElementType {
        val nameEnd = scanWhile(start) { it.isLetterOrDigit() }
        tokenEnd = nameEnd
        val multiLetter = nameEnd - start > 1
        return when {
            charAt(nameEnd) == '(' -> TypstTokenTypes.FUNCTION_CALL
            // Symbol modifiers: `arrow.r.long`
            charAt(start - 1) == '.' && charAt(start - 2).isLetterOrDigit() -> TypstTokenTypes.MATH_SYMBOL
            // Named argument: `mat(delim: "[", ...)`
            multiLetter && charAt(nameEnd) == ':' && charAt(nameEnd + 1) == ' ' -> TypstTokenTypes.PARAMETER
            multiLetter -> TypstTokenTypes.MATH_SYMBOL
            else -> TypstTokenTypes.MATH_VARIABLE
        }
    }

    // ---- Scanning helpers -------------------------------------------------------------------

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

    private fun scanLabel(start: Int): Int = scanWhile(start + 1) { isNameChar(it) } + 1

    /** `@name`, without trailing punctuation (`see @intro.` refers to `intro`). */
    private fun scanReference(start: Int): Int {
        var end = scanWhile(start + 1) { isNameChar(it) }
        while (end > start + 2 && buffer[end - 1] in ".:") end--
        return end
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

    /** `*` and `_` between two alphanumerics (e.g. `snake_case`) are plain text. */
    private fun isInWord(offset: Int): Boolean =
        charAt(offset - 1).isLetterOrDigit() && charAt(offset + 1).isLetterOrDigit()

    /** `-`/`+`/`/` followed by a space, or `1.` followed by a space (the caller checks the line start). */
    private fun isListMarker(start: Int): Boolean {
        val c = buffer[start]
        if (c == '-' || c == '+' || c == '/') return charAt(start + 1) == ' '
        if (c.isDigit()) {
            val digitsEnd = scanWhile(start) { it.isDigit() }
            return charAt(digitsEnd) == '.' && charAt(digitsEnd + 1) == ' '
        }
        return false
    }

    private fun scanListMarker(start: Int): Int {
        val c = buffer[start]
        return if (c.isDigit()) scanWhile(start) { it.isDigit() } + 1 else start + 1
    }

    private fun isShorthand(start: Int): Boolean = when (buffer[start]) {
        '~' -> true
        '-' -> charAt(start + 1) == '-' || charAt(start + 1) == '?'
        '.' -> charAt(start + 1) == '.' && charAt(start + 2) == '.'
        else -> false
    }

    private fun scanShorthand(start: Int): Int = when (buffer[start]) {
        '-' -> if (charAt(start + 1) == '?') start + 2 else scanWhile(start) { it == '-' }.coerceAtMost(start + 3)
        '.' -> start + 3
        else -> start + 1
    }

    private fun isUrlStart(i: Int): Boolean {
        if (buffer[i] != 'h' || charAt(i - 1).isLetterOrDigit()) return false
        val prefixLength = when {
            buffer.startsWith("https://", i) -> 8
            buffer.startsWith("http://", i) -> 7
            else -> return false
        }
        val next = charAt(i + prefixLength)
        return next != NONE && !next.isWhitespace()
    }

    private fun scanUrl(start: Int): Int {
        var end = scanWhile(start) { !it.isWhitespace() && it != '<' && it != '>' && it != '"' }
        while (end > start) {
            val last = buffer[end - 1]
            val trim = when (last) {
                '.', ',', ':', ';', '!', '?', '\'' -> true
                ')' -> countIn(start, end, '(') < countIn(start, end, ')')
                ']' -> countIn(start, end, '[') < countIn(start, end, ']')
                else -> false
            }
            if (!trim) break
            end--
        }
        return end
    }

    private fun countIn(from: Int, to: Int, ch: Char): Int {
        var n = 0
        for (i in from until to) if (buffer[i] == ch) n++
        return n
    }

    /** Whether the plain-text run must end before [i]. */
    private fun isTextBreak(i: Int): Boolean {
        val c = buffer[i]
        return when (c) {
            '`', '$', '#', '<', '@', '\\', '*', '_', ']', '~' -> true
            ':' -> flags and TERM != 0
            '/' -> charAt(i + 1) == '/' || charAt(i + 1) == '*'
            '-' -> charAt(i + 1) == '-'
            '.' -> charAt(i + 1) == '.' && charAt(i + 2) == '.'
            'h' -> isUrlStart(i)
            else -> c.isWhitespace()
        }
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

    private fun scanString(start: Int): Int {
        var i = start + 1
        while (i < endOffset) {
            when (buffer[i]) {
                '\\' -> i += 2
                '"' -> return i + 1
                else -> i++
            }
        }
        return endOffset
    }

    private fun scanNumber(start: Int, allowUnit: Boolean): Int {
        var i = start
        if (buffer[i] == '0' && charAt(i + 1) in "xXbBoO" && charAt(i + 2).isLetterOrDigit()) {
            return scanWhile(i + 2) { it.isLetterOrDigit() || it == '_' }
        }
        i = scanWhile(i) { it.isDigit() }
        if (charAt(i) == '.' && charAt(i + 1).isDigit()) i = scanWhile(i + 1) { it.isDigit() }
        if (charAt(i) == 'e' || charAt(i) == 'E') {
            val sign = charAt(i + 1)
            if (sign.isDigit()) i = scanWhile(i + 1) { it.isDigit() }
            else if ((sign == '+' || sign == '-') && charAt(i + 2).isDigit()) i = scanWhile(i + 2) { it.isDigit() }
        }
        if (allowUnit) i = if (charAt(i) == '%') i + 1 else scanWhile(i) { it.isLetter() }
        return i
    }

    private fun scanOperator(start: Int, chars: String): Int {
        var i = start + 1
        while (i < endOffset && buffer[i] in chars && !(buffer[i] == '/' && (charAt(i + 1) == '/' || charAt(i + 1) == '*'))) i++
        return i
    }

    private fun isElseAhead(from: Int): Boolean {
        val i = scanWhile(from) { it.isWhitespace() }
        return buffer.startsWith("else", i) && !isIdentifierChar(charAt(i + 4))
    }

    /** `name =>` (a closure with a single parameter). */
    private fun isArrowAhead(from: Int): Boolean {
        val i = scanWhile(from) { it == ' ' || it == '\t' }
        return charAt(i) == '=' && charAt(i + 1) == '>'
    }

    /** Whether the `(` at [open] is followed, after its matching `)`, by `=>`. */
    private fun isClosureParameterList(open: Int): Boolean {
        var depth = 0
        var i = open
        val limit = minOf(endOffset, open + CLOSURE_SCAN_LIMIT)
        while (i < limit) {
            when (buffer[i]) {
                '(', '[', '{' -> depth++
                ')', ']', '}' -> {
                    depth--
                    if (depth == 0) return isArrowAhead(i + 1)
                }
                '"' -> {
                    i = scanString(i)
                    continue
                }
            }
            i++
        }
        return false
    }

    /** Directly after `(`, `,` or `..` (ignoring whitespace): where a parameter name can stand. */
    private fun isParameterPosition(start: Int): Boolean {
        var i = start - 1
        while (i >= 0 && buffer[i].isWhitespace()) i--
        val previous = charAt(i)
        return previous == '(' || previous == ',' || (previous == '.' && charAt(i - 1) == '.')
    }

    /** Whether an operand (not an operator like `<`) is expected at [start]. */
    private fun isOperandPosition(start: Int): Boolean {
        var i = start - 1
        while (i >= 0 && buffer[i].isWhitespace()) i--
        return i < 0 || buffer[i] in "([{,:=;" || isWordEndingWith(i, "show")
    }

    private fun isWordEndingWith(end: Int, word: String): Boolean {
        val from = end - word.length + 1
        return from >= 0 && buffer.startsWith(word, from) && !isIdentifierChar(charAt(from - 1))
    }

    /** Whether a call (`(`) or a trailing content argument (`[`) directly follows [offset]. */
    private fun isCallAhead(offset: Int): Boolean = charAt(offset) == '(' || charAt(offset) == '['

    private inline fun scanWhile(from: Int, predicate: (Char) -> Boolean): Int {
        var i = from
        while (i < endOffset && predicate(buffer[i])) i++
        return i
    }

    private fun charAt(offset: Int): Char = if (offset in 0 until endOffset) buffer[offset] else NONE

    private fun isNameStart(c: Char): Boolean = c.isLetter() || c == '_'

    /** Characters allowed in labels and references. */
    private fun isNameChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c == '-' || c == '.' || c == ':'

    /** Characters allowed in identifiers; `.` is excluded so `#foo.bar` highlights `foo` only. */
    private fun isIdentifierChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c == '-'

    internal companion object {
        const val NONE = '\u0000'

        // Flags of the current context.
        const val STRONG = 1
        const val EMPH = 2
        const val HEADING = 4
        const val TERM = 8

        /** A `#` expression may continue with `(`, `[` or `.name` directly after this token. */
        const val CHAIN = 16

        /** The current parentheses hold parameter names (`let f(a, b)` or `(a, b) =>`). */
        const val PARAMS = 32

        /** The previous token was `let`, so a following `name(` declares a function. */
        const val AFTER_LET = 64

        // Context kinds.
        const val ROOT = 0
        const val BLOCK = 1
        const val CHAIN_BLOCK = 2
        const val BRACE = 3
        const val PAREN = 4
        const val CHAIN_PAREN = 5
        const val MATH = 6
        const val STATEMENT = 7

        /** Deeper nesting is lexed as if the brackets were plain characters. */
        const val MAX_DEPTH = 64
        const val CLOSURE_SCAN_LIMIT = 2000

        const val CODE_OPERATOR_CHARS = "+-*/=<>!.%&|^~?@"
        const val MATH_STRUCTURE_CHARS = "^_&/"
        const val MATH_OPERATOR_CHARS = "+-*=<>!|~'?:;,%@"

        /** Keywords that, after `#`, start a statement that extends to the end of the line. */
        val STATEMENT_KEYWORDS = setOf(
            "let", "set", "show", "if", "for", "while", "import", "include", "return", "context",
        )
        val KEYWORDS = setOf("else", "in", "not", "and", "or", "as", "break", "continue")
        val LITERALS = setOf("none", "auto", "true", "false")
    }
}

/** An open context of [TypstLexer] with the flags of the enclosing context to restore on close. */
internal data class Frame(val kind: Int, val savedFlags: Int, val parent: Frame?, val depth: Int)

internal data class LexerState(val flags: Int, val stack: Frame?)

/**
 * Interns lexer states, so a state fits into the `Int` the platform stores per token.
 * Id `0` is the initial state (top-level markup without flags). The number of distinct states in
 * real documents is small, and the nesting depth is limited, so the table stays small.
 */
internal object TypstLexerStates {
    private val ids = HashMap<LexerState, Int>()
    private val states = ArrayList<LexerState>()

    init {
        id(0, null)
    }

    @Synchronized
    fun id(flags: Int, stack: Frame?): Int {
        val state = LexerState(flags, stack)
        return ids.getOrPut(state) {
            states += state
            states.size - 1
        }
    }

    @Synchronized
    fun state(id: Int): LexerState = states.getOrNull(id) ?: states[0]
}
