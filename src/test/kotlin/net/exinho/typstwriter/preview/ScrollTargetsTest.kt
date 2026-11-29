package net.exinho.typstwriter.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `caret positions are nudged into the text`() {
        // The first character of a text run does not resolve in Tinymist, so move one to the right.
        assertEquals(SourcePosition(1, 1), ScrollTargets.forCaret(doc, 1, 0))
        assertEquals(SourcePosition(1, 6), ScrollTargets.forCaret(doc, 1, 5))
    }

    @Test
    fun `caret positions never leave the text`() {
        val text = "Paragraph one lorem ipsum."
        assertEquals(SourcePosition(1, text.length - 1), ScrollTargets.forCaret(doc, 1, 500))
    }

    @Test
    fun `caret on a blank or comment line uses the next line with content`() {
        assertEquals(ScrollTargets.forVisibleLine(doc, 5), ScrollTargets.forCaret(doc, 2, 0))
        assertEquals(ScrollTargets.forVisibleLine(doc, 5), ScrollTargets.forCaret(doc, 3, 4))
        assertEquals(ScrollTargets.forVisibleLine(doc, 5), ScrollTargets.forCaret(doc, 4, 2))
    }

    @Test
    fun `visible lines use the middle of the text`() {
        // "= Chapter" spans columns 0..8, "Paragraph two." columns 0..13
        assertEquals(SourcePosition(0, 4), ScrollTargets.forVisibleLine(doc, 0))
        assertEquals(SourcePosition(5, 6), ScrollTargets.forVisibleLine(doc, 5))
    }

    @Test
    fun `visible lines skip blanks and comments`() {
        assertEquals(SourcePosition(5, 6), ScrollTargets.forVisibleLine(doc, 2))
    }

    @Test
    fun `indented text is measured from its first character`() {
        val indented = lines("    abcdef")
        assertEquals(SourcePosition(0, 6), ScrollTargets.forVisibleLine(indented, 0)) // text spans columns 4..9
    }

    @Test
    fun `nothing is returned when there is no text nearby or the line is out of range`() {
        assertNull(ScrollTargets.forVisibleLine(lines("", "// c", " "), 0))
        assertNull(ScrollTargets.forCaret(doc, 99, 0))
        assertNull(ScrollTargets.forCaret(doc, -1, 0))
    }

    @Test
    fun `the lookahead is limited`() {
        val far = lines(*Array(60) { "" }, "text")
        assertNull(ScrollTargets.forVisibleLine(far, 0))
    }
}
