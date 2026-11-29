package net.exinho.typstwriter.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollTargetsTest {
    private fun lines(vararg text: String) = object : LineSource {
        override val lineCount = text.size
        override fun lineText(line: Int) = text[line]
    }

    private val doc = lines(
        "= Chapter",                  // 0
        "Paragraph one lorem ipsum.", // 1
        "",                           // 2
        "// a comment",               // 3
        "   ",                        // 4
        "Paragraph two.",             // 5
    )

    @Test
    fun `caret before the first word of a heading targets the inside of that word`() {
        // "= Chapter": '=' and ' ' are markup, the word "Chapter" spans columns 2..8. Its first character
        // does not resolve in Tinymist; the middle (column 5) does, as checked against a real Tinymist.
        assertEquals(SourcePosition(0, 5), ScrollTargets.forCaret(doc, 0, 0).first())
    }

    @Test
    fun `caret inside a word is kept, but never on the first character`() {
        assertEquals(SourcePosition(1, 6), ScrollTargets.forCaret(doc, 1, 6).first())
        assertEquals(SourcePosition(1, 1), ScrollTargets.forCaret(doc, 1, 0).first())
    }

    @Test
    fun `caret far behind the last word uses the inside of that word`() {
        // "ipsum" spans columns 20..24
        assertEquals(SourcePosition(1, 22), ScrollTargets.forCaret(doc, 1, 500).first())
    }

    @Test
    fun `caret directly after a word stays inside it`() {
        // Column 25 is the '.' right behind "ipsum" (columns 20..24)
        assertEquals(SourcePosition(1, 24), ScrollTargets.forCaret(doc, 1, 25).first())
    }

    @Test
    fun `candidates continue with the following lines that have text`() {
        val candidates = ScrollTargets.forCaret(doc, 0, 0)
        assertEquals(listOf(0, 1, 5), candidates.map { it.line })
    }

    @Test
    fun `a caret on a blank or comment line starts with the next line that has text`() {
        assertEquals(5, ScrollTargets.forCaret(doc, 2, 0).first().line)
        assertEquals(5, ScrollTargets.forCaret(doc, 3, 4).first().line)
        assertEquals(5, ScrollTargets.forCaret(doc, 4, 2).first().line)
    }

    @Test
    fun `the start of a file made of code reaches the first prose line`() {
        val file = lines(
            "#import \"@preview/foo:0.1.0\": bar",
            "#set text(size: 11pt)",
            "",
            "= Introduction",
            "Some prose follows here.",
        )
        val candidates = ScrollTargets.forCaret(file, 0, 0)
        // Code lines are candidates too (nothing is known about what renders), but the prose is included.
        assertTrue(candidates.any { it.line == 3 })
        assertTrue(candidates.any { it.line == 4 })
        assertEquals(0, candidates.first().line)
    }

    @Test
    fun `visible lines use the longest word of the line`() {
        // "Paragraph two." -> the word "Paragraph" spans columns 0..8, middle 4
        assertEquals(SourcePosition(5, 4), ScrollTargets.forVisibleLine(doc, 5).first())
    }

    @Test
    fun `visible lines skip blanks and comments`() {
        assertEquals(5, ScrollTargets.forVisibleLine(doc, 2).first().line)
    }

    @Test
    fun `indented text is measured from its first character`() {
        // The word "abcdef" spans columns 4..9, middle 7
        assertEquals(SourcePosition(0, 7), ScrollTargets.forVisibleLine(lines("    abcdef"), 0).first())
    }

    @Test
    fun `single character words use their only character`() {
        assertEquals(SourcePosition(0, 0), ScrollTargets.forVisibleLine(lines("a"), 0).first())
    }

    @Test
    fun `the number of candidates is limited`() {
        val many = lines(*Array(20) { "word number $it" })
        assertEquals(4, ScrollTargets.forVisibleLine(many, 0).size)
    }

    @Test
    fun `nothing is returned when there is no text nearby or the line is out of range`() {
        assertTrue(ScrollTargets.forVisibleLine(lines("", "// c", " ", "= ", "- "), 0).isEmpty())
        assertTrue(ScrollTargets.forCaret(doc, 99, 0).isEmpty())
        assertTrue(ScrollTargets.forCaret(doc, -1, 0).isEmpty())
    }

    @Test
    fun `the lookahead is limited`() {
        val far = lines(*Array(60) { "" }, "text")
        assertTrue(ScrollTargets.forVisibleLine(far, 0).isEmpty())
    }
}
