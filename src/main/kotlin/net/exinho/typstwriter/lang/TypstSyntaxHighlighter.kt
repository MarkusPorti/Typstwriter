package net.exinho.typstwriter.lang

import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors as Defaults
import com.intellij.openapi.editor.colors.CodeInsightColors
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase
import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.tree.IElementType

class TypstSyntaxHighlighter : SyntaxHighlighterBase() {
    override fun getHighlightingLexer(): Lexer = TypstLexer()

    override fun getTokenHighlights(tokenType: IElementType): Array<TextAttributesKey> =
        KEYS_BY_TOKEN[tokenType] ?: EMPTY_KEYS

    companion object {
        // Many platform defaults (parameter, label, function call, identifier) have no color in the
        // bundled schemes, so the fallbacks below point to keys that are colored everywhere.
        // Font styles and the few colors without a fitting default come from colorSchemes/Typst*.xml.
        val HEADING = createTextAttributesKey("TYPST_HEADING", Defaults.FUNCTION_DECLARATION)
        val HEADING_MARKER = createTextAttributesKey("TYPST_HEADING_MARKER", HEADING)
        val STRONG = createTextAttributesKey("TYPST_STRONG", Defaults.IDENTIFIER)
        val EMPH = createTextAttributesKey("TYPST_EMPH", Defaults.IDENTIFIER)
        val STRONG_EMPH = createTextAttributesKey("TYPST_STRONG_EMPH", Defaults.IDENTIFIER)
        val TERM = createTextAttributesKey("TYPST_TERM", STRONG)
        val MARKER = createTextAttributesKey("TYPST_MARKER", Defaults.KEYWORD)
        val RAW = createTextAttributesKey("TYPST_RAW", Defaults.STRING)
        val LABEL = createTextAttributesKey("TYPST_LABEL", Defaults.METADATA)
        val REFERENCE = createTextAttributesKey("TYPST_REFERENCE", Defaults.METADATA)
        val ESCAPE = createTextAttributesKey("TYPST_ESCAPE", Defaults.VALID_STRING_ESCAPE)
        val SHORTHAND = createTextAttributesKey("TYPST_SHORTHAND", Defaults.VALID_STRING_ESCAPE)
        val LINK = createTextAttributesKey("TYPST_LINK", CodeInsightColors.HYPERLINK_ATTRIBUTES)

        val LINE_COMMENT = createTextAttributesKey("TYPST_LINE_COMMENT", Defaults.LINE_COMMENT)
        val BLOCK_COMMENT = createTextAttributesKey("TYPST_BLOCK_COMMENT", Defaults.BLOCK_COMMENT)

        val KEYWORD = createTextAttributesKey("TYPST_KEYWORD", Defaults.KEYWORD)
        val LITERAL = createTextAttributesKey("TYPST_LITERAL", Defaults.KEYWORD)
        val FUNCTION_CALL = createTextAttributesKey("TYPST_FUNCTION_CALL", Defaults.FUNCTION_DECLARATION)
        val FUNCTION_DECLARATION = createTextAttributesKey("TYPST_FUNCTION_DECLARATION", Defaults.FUNCTION_DECLARATION)
        val PARAMETER = createTextAttributesKey("TYPST_PARAMETER", Defaults.PARAMETER)
        val PROPERTY = createTextAttributesKey("TYPST_PROPERTY", Defaults.INSTANCE_FIELD)
        val IDENTIFIER = createTextAttributesKey("TYPST_IDENTIFIER", Defaults.IDENTIFIER)
        val STRING = createTextAttributesKey("TYPST_STRING", Defaults.STRING)
        val NUMBER = createTextAttributesKey("TYPST_NUMBER", Defaults.NUMBER)
        val OPERATOR = createTextAttributesKey("TYPST_OPERATOR", Defaults.OPERATION_SIGN)
        val PUNCTUATION = createTextAttributesKey("TYPST_PUNCTUATION", Defaults.COMMA)
        val BRACKET = createTextAttributesKey("TYPST_BRACKET", Defaults.BRACKETS)

        val MATH_DELIMITER = createTextAttributesKey("TYPST_MATH_DELIMITER", Defaults.KEYWORD)
        val MATH_VARIABLE = createTextAttributesKey("TYPST_MATH_VARIABLE", Defaults.IDENTIFIER)
        val MATH_SYMBOL = createTextAttributesKey("TYPST_MATH_SYMBOL", Defaults.CONSTANT)
        val MATH_OPERATOR = createTextAttributesKey("TYPST_MATH_OPERATOR", Defaults.KEYWORD)

        private val EMPTY_KEYS = emptyArray<TextAttributesKey>()

        private val KEYS_BY_TOKEN: Map<IElementType, Array<TextAttributesKey>> = mapOf(
            TypstTokenTypes.LINE_COMMENT to LINE_COMMENT,
            TypstTokenTypes.BLOCK_COMMENT to BLOCK_COMMENT,
            TypstTokenTypes.HEADING_MARKER to HEADING_MARKER,
            TypstTokenTypes.HEADING_TEXT to HEADING,
            TypstTokenTypes.STRONG_TEXT to STRONG,
            TypstTokenTypes.EMPH_TEXT to EMPH,
            TypstTokenTypes.STRONG_EMPH_TEXT to STRONG_EMPH,
            TypstTokenTypes.STRONG_DELIMITER to MARKER,
            TypstTokenTypes.EMPH_DELIMITER to MARKER,
            TypstTokenTypes.LIST_MARKER to MARKER,
            TypstTokenTypes.TERM to TERM,
            TypstTokenTypes.RAW to RAW,
            TypstTokenTypes.LABEL to LABEL,
            TypstTokenTypes.REFERENCE to REFERENCE,
            TypstTokenTypes.ESCAPE to ESCAPE,
            TypstTokenTypes.SHORTHAND to SHORTHAND,
            TypstTokenTypes.LINK to LINK,
            TypstTokenTypes.HASH to KEYWORD,
            TypstTokenTypes.KEYWORD to KEYWORD,
            TypstTokenTypes.LITERAL to LITERAL,
            TypstTokenTypes.FUNCTION_CALL to FUNCTION_CALL,
            TypstTokenTypes.FUNCTION_DECLARATION to FUNCTION_DECLARATION,
            TypstTokenTypes.PARAMETER to PARAMETER,
            TypstTokenTypes.PROPERTY to PROPERTY,
            TypstTokenTypes.IDENTIFIER to IDENTIFIER,
            TypstTokenTypes.STRING to STRING,
            TypstTokenTypes.NUMBER to NUMBER,
            TypstTokenTypes.OPERATOR to OPERATOR,
            TypstTokenTypes.PUNCTUATION to PUNCTUATION,
            TypstTokenTypes.BRACKET to BRACKET,
            TypstTokenTypes.MATH_DELIMITER to MATH_DELIMITER,
            TypstTokenTypes.MATH_VARIABLE to MATH_VARIABLE,
            TypstTokenTypes.MATH_SYMBOL to MATH_SYMBOL,
            TypstTokenTypes.MATH_OPERATOR to MATH_OPERATOR,
        ).mapValues { arrayOf(it.value) }
    }
}

class TypstSyntaxHighlighterFactory : SyntaxHighlighterFactory() {
    override fun getSyntaxHighlighter(project: Project?, virtualFile: VirtualFile?) = TypstSyntaxHighlighter()
}
