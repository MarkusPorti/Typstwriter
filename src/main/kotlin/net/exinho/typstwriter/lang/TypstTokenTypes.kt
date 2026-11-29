package net.exinho.typstwriter.lang

import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet

class TypstTokenType(debugName: String) : IElementType(debugName, TypstLanguage)

/**
 * Token types produced by [TypstLexer].
 *
 * The lexer is a deliberately shallow baseline that colors the most recognizable markup constructs
 * immediately. Context-sensitive highlighting (strings, numbers, scripting) is refined later
 * through semantic tokens from the language server.
 */
object TypstTokenTypes {
    @JvmField val LINE_COMMENT = TypstTokenType("LINE_COMMENT")
    @JvmField val BLOCK_COMMENT = TypstTokenType("BLOCK_COMMENT")
    @JvmField val HEADING = TypstTokenType("HEADING")
    @JvmField val RAW = TypstTokenType("RAW")
    @JvmField val MATH = TypstTokenType("MATH")
    @JvmField val KEYWORD = TypstTokenType("KEYWORD")
    @JvmField val HASH_IDENTIFIER = TypstTokenType("HASH_IDENTIFIER")
    @JvmField val HASH = TypstTokenType("HASH")
    @JvmField val LABEL = TypstTokenType("LABEL")
    @JvmField val REFERENCE = TypstTokenType("REFERENCE")
    @JvmField val ESCAPE = TypstTokenType("ESCAPE")
    @JvmField val EMPHASIS_DELIMITER = TypstTokenType("EMPHASIS_DELIMITER")
    @JvmField val LIST_MARKER = TypstTokenType("LIST_MARKER")
    @JvmField val TEXT = TypstTokenType("TEXT")

    @JvmField val COMMENTS: TokenSet = TokenSet.create(LINE_COMMENT, BLOCK_COMMENT)
}
