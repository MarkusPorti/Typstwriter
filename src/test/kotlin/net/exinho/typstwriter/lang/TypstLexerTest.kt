package net.exinho.typstwriter.lang

import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.junit.Assert.assertEquals
import org.junit.Test

class TypstLexerTest {
    private fun lex(text: String): List<Pair<IElementType, String>> {
        val lexer = TypstLexer()
        lexer.start(text)
        val tokens = mutableListOf<Pair<IElementType, String>>()
        while (lexer.tokenType != null) {
            tokens += lexer.tokenType!! to text.substring(lexer.tokenStart, lexer.tokenEnd)
            lexer.advance()
        }
        return tokens
    }

    private fun types(text: String) = lex(text).map { it.first }.filter { it != TokenType.WHITE_SPACE }

    @Test
    fun `tokens cover the whole input without gaps`() {
        val text = "= Title\nSome *bold* text #let x = 1 // c\n$ a^2 $ `raw` @ref <lbl> \\# /* b */"
        assertEquals(text, lex(text).joinToString("") { it.second })
    }

    @Test
    fun `heading is only recognized at line start followed by space`() {
        assertEquals(listOf(TypstTokenTypes.HEADING), types("== Heading"))
        assertEquals(listOf(TypstTokenTypes.TEXT, TypstTokenTypes.TEXT, TypstTokenTypes.TEXT), types("a = b"))
        assertEquals(TypstTokenTypes.TEXT, types("=nospace").first())
    }

    @Test
    fun `comments`() {
        assertEquals(listOf(TypstTokenTypes.LINE_COMMENT), types("// hello"))
        assertEquals(listOf(TypstTokenTypes.BLOCK_COMMENT), types("/* a /* nested */ b */"))
        assertEquals(listOf(TypstTokenTypes.BLOCK_COMMENT), types("/* unterminated"))
    }

    @Test
    fun `keywords and identifiers after hash`() {
        assertEquals(listOf(TypstTokenTypes.KEYWORD), types("#let"))
        assertEquals(listOf(TypstTokenTypes.HASH_IDENTIFIER), types("#image"))
        assertEquals(listOf(TypstTokenTypes.HASH), types("# "))
    }

    @Test
    fun `raw blocks respect fence length`() {
        assertEquals(listOf(TypstTokenTypes.RAW), types("```a ` b```"))
        assertEquals(listOf(TypstTokenTypes.RAW), types("``"))
    }

    @Test
    fun `math, labels, references and escapes`() {
        assertEquals(listOf(TypstTokenTypes.MATH), types("$ x \\$ y $"))
        assertEquals(listOf(TypstTokenTypes.LABEL), types("<fig-1>"))
        assertEquals(TypstTokenTypes.TEXT, types("<not a label>").first())
        assertEquals(listOf(TypstTokenTypes.REFERENCE), types("@fig:1"))
        assertEquals(listOf(TypstTokenTypes.ESCAPE), types("\\#"))
    }

    @Test
    fun `list markers only at line start`() {
        assertEquals(TypstTokenTypes.LIST_MARKER, types("- item").first())
        assertEquals(TypstTokenTypes.LIST_MARKER, types("a\n  + item")[1])
        assertEquals(listOf(TypstTokenTypes.TEXT, TypstTokenTypes.TEXT, TypstTokenTypes.TEXT), types("a - b"))
    }
}
