package net.exinho.typstwriter.lang

import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet

class TypstTokenType(debugName: String) : IElementType(debugName, TypstLanguage)

/**
 * Token types produced by [TypstLexer].
 *
 * The lexer tracks the three Typst syntax modes (markup, code, math) and the nesting between them,
 * so markup styles (headings, strong, emphasis) and code constructs (functions, parameters, strings,
 * numbers) get their own token types. Semantic tokens from the language server refine this further.
 */
object TypstTokenTypes {
    // Comments
    @JvmField val LINE_COMMENT = TypstTokenType("LINE_COMMENT")
    @JvmField val BLOCK_COMMENT = TypstTokenType("BLOCK_COMMENT")

    // Markup
    @JvmField val HEADING_MARKER = TypstTokenType("HEADING_MARKER")
    @JvmField val HEADING_TEXT = TypstTokenType("HEADING_TEXT")
    @JvmField val STRONG_DELIMITER = TypstTokenType("STRONG_DELIMITER")
    @JvmField val EMPH_DELIMITER = TypstTokenType("EMPH_DELIMITER")
    @JvmField val STRONG_TEXT = TypstTokenType("STRONG_TEXT")
    @JvmField val EMPH_TEXT = TypstTokenType("EMPH_TEXT")
    @JvmField val STRONG_EMPH_TEXT = TypstTokenType("STRONG_EMPH_TEXT")
    @JvmField val LIST_MARKER = TypstTokenType("LIST_MARKER")
    @JvmField val TERM = TypstTokenType("TERM")
    @JvmField val RAW = TypstTokenType("RAW")
    @JvmField val LABEL = TypstTokenType("LABEL")
    @JvmField val REFERENCE = TypstTokenType("REFERENCE")
    @JvmField val ESCAPE = TypstTokenType("ESCAPE")
    @JvmField val SHORTHAND = TypstTokenType("SHORTHAND")
    @JvmField val LINK = TypstTokenType("LINK")
    @JvmField val TEXT = TypstTokenType("TEXT")

    // Code (also used after `#` in markup)
    @JvmField val HASH = TypstTokenType("HASH")
    @JvmField val KEYWORD = TypstTokenType("KEYWORD")
    @JvmField val LITERAL = TypstTokenType("LITERAL")
    @JvmField val FUNCTION_CALL = TypstTokenType("FUNCTION_CALL")
    @JvmField val FUNCTION_DECLARATION = TypstTokenType("FUNCTION_DECLARATION")
    @JvmField val PARAMETER = TypstTokenType("PARAMETER")
    @JvmField val PROPERTY = TypstTokenType("PROPERTY")
    @JvmField val IDENTIFIER = TypstTokenType("IDENTIFIER")
    @JvmField val STRING = TypstTokenType("STRING")
    @JvmField val NUMBER = TypstTokenType("NUMBER")
    @JvmField val OPERATOR = TypstTokenType("OPERATOR")
    @JvmField val PUNCTUATION = TypstTokenType("PUNCTUATION")
    @JvmField val BRACKET = TypstTokenType("BRACKET")

    // Math
    @JvmField val MATH_DELIMITER = TypstTokenType("MATH_DELIMITER")
    @JvmField val MATH_VARIABLE = TypstTokenType("MATH_VARIABLE")
    @JvmField val MATH_SYMBOL = TypstTokenType("MATH_SYMBOL")
    @JvmField val MATH_OPERATOR = TypstTokenType("MATH_OPERATOR")

    @JvmField val COMMENTS: TokenSet = TokenSet.create(LINE_COMMENT, BLOCK_COMMENT)
}
