package net.exinho.typstwriter.lang

import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors as Defaults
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
        when (tokenType) {
            TypstTokenTypes.LINE_COMMENT -> LINE_COMMENT_KEYS
            TypstTokenTypes.BLOCK_COMMENT -> BLOCK_COMMENT_KEYS
            TypstTokenTypes.HEADING -> HEADING_KEYS
            TypstTokenTypes.RAW -> RAW_KEYS
            TypstTokenTypes.MATH -> MATH_KEYS
            TypstTokenTypes.KEYWORD -> KEYWORD_KEYS
            TypstTokenTypes.HASH_IDENTIFIER -> HASH_IDENTIFIER_KEYS
            TypstTokenTypes.HASH -> KEYWORD_KEYS
            TypstTokenTypes.LABEL, TypstTokenTypes.REFERENCE -> LABEL_KEYS
            TypstTokenTypes.ESCAPE -> ESCAPE_KEYS
            TypstTokenTypes.EMPHASIS_DELIMITER, TypstTokenTypes.LIST_MARKER -> MARKER_KEYS
            else -> EMPTY_KEYS
        }

    companion object {
        val LINE_COMMENT = createTextAttributesKey("TYPST_LINE_COMMENT", Defaults.LINE_COMMENT)
        val BLOCK_COMMENT = createTextAttributesKey("TYPST_BLOCK_COMMENT", Defaults.BLOCK_COMMENT)
        val HEADING = createTextAttributesKey("TYPST_HEADING", Defaults.CLASS_NAME)
        val RAW = createTextAttributesKey("TYPST_RAW", Defaults.STRING)
        val MATH = createTextAttributesKey("TYPST_MATH", Defaults.CONSTANT)
        val KEYWORD = createTextAttributesKey("TYPST_KEYWORD", Defaults.KEYWORD)
        val HASH_IDENTIFIER = createTextAttributesKey("TYPST_HASH_IDENTIFIER", Defaults.FUNCTION_CALL)
        val LABEL = createTextAttributesKey("TYPST_LABEL", Defaults.LABEL)
        val ESCAPE = createTextAttributesKey("TYPST_ESCAPE", Defaults.VALID_STRING_ESCAPE)
        val MARKER = createTextAttributesKey("TYPST_MARKER", Defaults.OPERATION_SIGN)

        private val LINE_COMMENT_KEYS = arrayOf(LINE_COMMENT)
        private val BLOCK_COMMENT_KEYS = arrayOf(BLOCK_COMMENT)
        private val HEADING_KEYS = arrayOf(HEADING)
        private val RAW_KEYS = arrayOf(RAW)
        private val MATH_KEYS = arrayOf(MATH)
        private val KEYWORD_KEYS = arrayOf(KEYWORD)
        private val HASH_IDENTIFIER_KEYS = arrayOf(HASH_IDENTIFIER)
        private val LABEL_KEYS = arrayOf(LABEL)
        private val ESCAPE_KEYS = arrayOf(ESCAPE)
        private val MARKER_KEYS = arrayOf(MARKER)
        private val EMPTY_KEYS = emptyArray<TextAttributesKey>()
    }
}

class TypstSyntaxHighlighterFactory : SyntaxHighlighterFactory() {
    override fun getSyntaxHighlighter(project: Project?, virtualFile: VirtualFile?) = TypstSyntaxHighlighter()
}
