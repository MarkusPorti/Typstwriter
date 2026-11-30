package net.exinho.typstwriter.lang

import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import net.exinho.typstwriter.lang.TypstTokenTypes as T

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

    /** Token texts of the given type, in order. */
    private fun textsOf(type: IElementType, text: String) = lex(text).filter { it.first == type }.map { it.second }

    @Test
    fun `tokens cover the whole input without gaps`() {
        val text = "= Title\nSome *bold* text #let x = 1 // c\n$ a^2 $ `raw` @ref <lbl> \\# /* b */\n" +
            "#f(a: 1, [x *y*])[z].w #if a [b] else {c} https://x.y/z ... -- ~ 1. a"
        assertEquals(text, lex(text).joinToString("") { it.second })
    }

    @Test
    fun `restarting at any token with its state yields the same tokens`() {
        val text = "= Head *a _b_*\n#let f(x, y: [t *u*]) = {\n  x + \$a_1 #g(2)\$\n}\n#if x [a\n] else [b]\n" +
            "text #box(width: 2em)[in *str\n\nong*] \$ x \$ end"
        val lexer = TypstLexer()
        lexer.start(text)
        val all = mutableListOf<Triple<Int, Int, IElementType>>()
        val starts = mutableListOf<Pair<Int, Int>>()
        while (lexer.tokenType != null) {
            starts += lexer.tokenStart to lexer.state
            all += Triple(lexer.tokenStart, lexer.tokenEnd, lexer.tokenType!!)
            lexer.advance()
        }
        for ((index, entry) in starts.withIndex()) {
            val restarted = TypstLexer()
            restarted.start(text, entry.first, text.length, entry.second)
            val rest = mutableListOf<Triple<Int, Int, IElementType>>()
            while (restarted.tokenType != null) {
                rest += Triple(restarted.tokenStart, restarted.tokenEnd, restarted.tokenType!!)
                restarted.advance()
            }
            assertEquals("restart at token $index", all.drop(index), rest)
        }
    }

    @Test
    fun `headings are marker plus text and only at line start followed by space`() {
        assertEquals(listOf(T.HEADING_MARKER, T.HEADING_TEXT), types("== Heading"))
        assertEquals(listOf(T.HEADING_MARKER, T.HEADING_TEXT, T.LABEL), types("= Title <intro>"))
        assertEquals(listOf(T.TEXT, T.TEXT, T.TEXT), types("a = b"))
        assertEquals(T.TEXT, types("=nospace").first())
        assertEquals(listOf(T.HEADING_MARKER, T.HEADING_TEXT, T.TEXT), types("= A\nb"))
    }

    @Test
    fun `strong and emphasis`() {
        assertEquals(
            listOf(T.TEXT, T.STRONG_DELIMITER, T.STRONG_TEXT, T.STRONG_DELIMITER, T.TEXT),
            types("a *bold* b"),
        )
        assertEquals(listOf(T.EMPH_DELIMITER, T.EMPH_TEXT, T.EMPH_DELIMITER), types("_it_"))
        assertEquals(
            listOf(T.STRONG_DELIMITER, T.EMPH_DELIMITER, T.STRONG_EMPH_TEXT, T.EMPH_DELIMITER, T.STRONG_DELIMITER),
            types("*_both_*"),
        )
        assertEquals(listOf(T.TEXT, T.TEXT, T.TEXT), types("snake_case_name"))
    }

    @Test
    fun `strong text ends at a paragraph break`() {
        assertEquals(listOf("open", "bold"), textsOf(T.STRONG_TEXT, "*open\nbold\n\nplain").map { it.trim() })
        assertEquals(listOf("plain"), textsOf(T.TEXT, "*open\n\nplain"))
    }

    @Test
    fun `comments`() {
        assertEquals(listOf(T.LINE_COMMENT), types("// hello"))
        assertEquals(listOf(T.BLOCK_COMMENT), types("/* a /* nested */ b */"))
        assertEquals(listOf(T.BLOCK_COMMENT), types("/* unterminated"))
    }

    @Test
    fun `links are not comments`() {
        assertEquals(listOf(T.TEXT, T.LINK, T.TEXT), types("see https://typst.app/docs."))
        assertEquals(listOf("https://typst.app/docs"), textsOf(T.LINK, "see https://typst.app/docs."))
        assertEquals(listOf("https://a.b"), textsOf(T.LINK, "(see https://a.b)"))
    }

    @Test
    fun `keywords, calls and variables after hash`() {
        assertEquals(listOf(T.KEYWORD), types("#let"))
        assertEquals(listOf(T.FUNCTION_CALL, T.BRACKET, T.STRING, T.BRACKET), types("#image(\"a.png\")"))
        assertEquals(listOf(T.IDENTIFIER), types("#name"))
        assertEquals(listOf(T.LITERAL), types("#none"))
        assertEquals(listOf(T.HASH), types("# "))
    }

    @Test
    fun `function calls with named parameters and values`() {
        assertEquals(
            listOf(T.FUNCTION_CALL, T.BRACKET, T.PARAMETER, T.PUNCTUATION, T.NUMBER, T.PUNCTUATION, T.LITERAL, T.BRACKET),
            types("#f(size: 12pt, auto)"),
        )
        assertEquals(listOf("size", "fill"), textsOf(T.PARAMETER, "#text(size: 1pt, fill: red)"))
        assertEquals(listOf("12pt", "1.5em", "50%"), textsOf(T.NUMBER, "#f(12pt, 1.5em, 50%)"))
    }

    @Test
    fun `chained calls, fields and trailing content blocks`() {
        assertEquals(listOf(T.FUNCTION_CALL, T.BRACKET, T.TEXT, T.BRACKET), types("#text[hi]"))
        assertEquals(listOf("emph"), textsOf(T.FUNCTION_CALL, "#emph[x]").map { it.removePrefix("#") })
        assertEquals(listOf(".max"), textsOf(T.FUNCTION_CALL, "#calc.max(1, 2)"))
        assertEquals(listOf(T.IDENTIFIER, T.PROPERTY), types("#a.b"))
        // Markup inside the content argument is lexed as markup, text after it again as plain text.
        assertEquals(listOf("bold"), textsOf(T.STRONG_TEXT, "#box[a *bold*] *x*").take(1))
        assertEquals(listOf("text"), textsOf(T.TEXT, "#f(1) text"))
    }

    @Test
    fun `statements run to the end of the line`() {
        assertEquals(listOf(T.KEYWORD, T.IDENTIFIER, T.OPERATOR, T.NUMBER, T.OPERATOR, T.IDENTIFIER, T.TEXT), types("#let x = 5 + y\nplain"))
        assertEquals(
            listOf(T.KEYWORD, T.IDENTIFIER, T.BRACKET, T.TEXT, T.BRACKET, T.KEYWORD, T.BRACKET, T.TEXT, T.BRACKET),
            types("#if x [a]\nelse [b]"),
        )
        // After the body of an `if` the line is markup again.
        assertEquals(listOf("a", "tail"), textsOf(T.TEXT, "#if x [a] tail"))
    }

    @Test
    fun `strings and escapes in code`() {
        assertEquals(listOf("\"a \\\" b\""), textsOf(T.STRING, "#f(\"a \\\" b\")"))
        assertEquals(listOf("true", "false"), textsOf(T.LITERAL, "#f(true, false)"))
        assertEquals(listOf("#for", "in", "and"), textsOf(T.KEYWORD, "#for x in y and z {}"))
    }

    @Test
    fun `raw blocks respect fence length`() {
        assertEquals(listOf(T.RAW), types("```a ` b```"))
        assertEquals(listOf(T.RAW), types("``"))
    }

    @Test
    fun `math is split into delimiters, variables, symbols, functions and operators`() {
        assertEquals(
            listOf(T.MATH_DELIMITER, T.MATH_VARIABLE, T.MATH_OPERATOR, T.NUMBER, T.MATH_DELIMITER),
            types("$ x^2 $"),
        )
        assertEquals(listOf("x", "y"), textsOf(T.MATH_VARIABLE, "$ x + y $"))
        assertEquals(listOf("alpha", "sum"), textsOf(T.MATH_SYMBOL, "$ alpha sum $"))
        assertEquals(listOf("frac"), textsOf(T.FUNCTION_CALL, "$ frac(a, b) $"))
        assertEquals(listOf("arrow", "r", "long"), textsOf(T.MATH_SYMBOL, "$ arrow.r.long $"))
        assertEquals(listOf("delim"), textsOf(T.PARAMETER, "$ mat(delim: \"[\", 1, 2) $"))
        assertEquals(listOf("_", "^", "/", "&"), textsOf(T.MATH_OPERATOR, "$ a_1^2 / b &= c $"))
        assertEquals(listOf("+", "="), textsOf(T.OPERATOR, "$ a + b = c $"))
        assertEquals(listOf("\"text\""), textsOf(T.STRING, "$ \"text\" $"))
        // A dollar inside math can be escaped; text after the formula is markup again.
        assertEquals(listOf("after"), textsOf(T.TEXT, "$ x \\$ y $ after"))
        // Code can be embedded in math.
        assertEquals(listOf("#f"), textsOf(T.FUNCTION_CALL, "$ a #f(1) $"))
    }

    @Test
    fun `labels, references and escapes`() {
        assertEquals(listOf(T.LABEL), types("<fig-1>"))
        assertEquals(T.TEXT, types("<not a label>").first())
        assertEquals(listOf(T.REFERENCE), types("@fig:1"))
        assertEquals(listOf(T.ESCAPE), types("\\#"))
    }

    @Test
    fun `list markers only at line start`() {
        assertEquals(T.LIST_MARKER, types("- item").first())
        assertEquals(T.LIST_MARKER, types("a\n  + item")[1])
        assertEquals(T.LIST_MARKER, types("1. item").first())
        assertEquals(T.LIST_MARKER, types("/ Term: text").first())
        assertEquals(listOf(T.TEXT, T.TEXT, T.TEXT), types("a - b"))
    }

    @Test
    fun `shorthands`() {
        assertEquals(listOf(T.TEXT, T.SHORTHAND, T.TEXT), types("a -- b"))
        assertEquals(listOf(T.SHORTHAND), types("..."))
        assertEquals(listOf(T.SHORTHAND), types("~"))
    }

    @Test
    fun `deep nesting does not crash and covers the input`() {
        val text = "#a(b(c(d(e(f(g(h(1))))))))[#i[#j[#k[#l[#m[x]]]]]] \$ #n(\$ y \$) \$"
        assertEquals(text, lex(text).joinToString("") { it.second })
    }

    @Test
    fun `function declarations and their parameters`() {
        val text = "#let note(body, kind: \"info\", ..rest) = block(fill: luma(240))[#body]"
        assertEquals(listOf("note"), textsOf(T.FUNCTION_DECLARATION, text))
        assertEquals(listOf("body", "kind", "rest", "fill"), textsOf(T.PARAMETER, text))
        assertEquals(listOf("#block", "luma").map { it.removePrefix("#") }, textsOf(T.FUNCTION_CALL, text))
        // A default value is not a parameter name.
        assertEquals(listOf("x", "y"), textsOf(T.PARAMETER, "#let f(x, y: z) = x"))
        assertEquals(listOf("z"), textsOf(T.IDENTIFIER, "#let f(x, y: z) = 1"))
        // Plain bindings and call arguments are no parameters.
        assertEquals(emptyList<String>(), textsOf(T.PARAMETER, "#let x = f(a, b)"))
        assertEquals(listOf("f"), textsOf(T.FUNCTION_DECLARATION, "#{\n  let f(a) = a\n}"))
    }

    @Test
    fun `closure parameters`() {
        assertEquals(listOf("n"), textsOf(T.PARAMETER, "#range(5).map(n => n * n)"))
        assertEquals(listOf("it"), textsOf(T.PARAMETER, "#show heading: it => it.body"))
        assertEquals(listOf("a", "b"), textsOf(T.PARAMETER, "#let add = (a, b) => a + b"))
        assertEquals(emptyList<String>(), textsOf(T.PARAMETER, "#let t = (a, b)"))
    }

    @Test
    fun `labels in code`() {
        assertEquals(listOf("<intro>"), textsOf(T.LABEL, "#ref(<intro>)"))
        assertEquals(listOf("<fig>"), textsOf(T.LABEL, "#show <fig>: set text(red)"))
        assertEquals(emptyList<String>(), textsOf(T.LABEL, "#if a<b>c {}"))
    }

    @Test
    fun `references drop trailing punctuation`() {
        assertEquals(listOf("@intro"), textsOf(T.REFERENCE, "see @intro."))
        assertEquals(listOf("@fig:plot"), textsOf(T.REFERENCE, "in @fig:plot: x"))
    }

    @Test
    fun `term lists`() {
        assertEquals(listOf(T.LIST_MARKER, T.TERM, T.LIST_MARKER, T.TEXT), types("/ Term: text"))
        assertEquals(listOf("a:b"), textsOf(T.TEXT, "a:b"))
    }

    @Test
    fun `a heading continues after an embedded call`() {
        assertEquals(listOf("Title", "more"), textsOf(T.HEADING_TEXT, "= Title #emph[x] more").map { it.trim() }.filter { it.isNotEmpty() })
    }

    @Test
    fun `unicode escapes`() {
        assertEquals(listOf("\\u{1F600}"), textsOf(T.ESCAPE, "a \\u{1F600} b"))
    }

    @Test
    fun `the showcase example lexes completely and restarts consistently`() {
        val files = java.io.File("examples/showcase").walkTopDown().filter { it.extension == "typ" }.toList()
        assertTrue("no example files found", files.size >= 5)
        for (file in files) {
            val text = file.readText()
            assertEquals("coverage of ${file.path}", text, lex(text).joinToString("") { it.second })
            val lexer = TypstLexer()
            lexer.start(text)
            val all = mutableListOf<Triple<Int, Int, IElementType>>()
            val states = mutableListOf<Int>()
            while (lexer.tokenType != null) {
                all += Triple(lexer.tokenStart, lexer.tokenEnd, lexer.tokenType!!)
                states += lexer.state
                lexer.advance()
            }
            // Restarting at every 7th token keeps the test fast and still covers all token kinds.
            for (index in all.indices step 7) {
                val restarted = TypstLexer()
                restarted.start(text, all[index].first, text.length, states[index])
                val rest = mutableListOf<Triple<Int, Int, IElementType>>()
                while (restarted.tokenType != null) {
                    rest += Triple(restarted.tokenStart, restarted.tokenEnd, restarted.tokenType!!)
                    restarted.advance()
                }
                assertEquals("restart at token $index of ${file.path}", all.drop(index), rest)
            }
        }
    }
}
