package net.exinho.typstwriter.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Path

class TypstExportCommandTest {
    private val input = Path.of("/project/chapters/thesis.typ")
    private val root = Path.of("/project")

    private fun options(format: ExportFormat, pages: String = "", standard: PdfStandard = PdfStandard.DEFAULT, output: String = "/out/x") =
        ExportOptions(format, pages, 300, standard, Path.of(output))

    @Test
    fun `pdf arguments with pages and standard`() {
        assertEquals(
            listOf(
                "compile", "--root", "/project", "--format", "pdf", "--pages", "1,3-5",
                "--pdf-standard", "a-2b", "/project/chapters/thesis.typ", "/out/x.pdf",
            ),
            TypstExportCommand.arguments(input, root, options(ExportFormat.PDF, " 1, 3-5 ", PdfStandard.A_2B, "/out/x.pdf")),
        )
    }

    @Test
    fun `default pdf standard and blank pages pass nothing`() {
        val args = TypstExportCommand.arguments(input, root, options(ExportFormat.PDF))
        assertFalse("--pdf-standard" in args)
        assertFalse("--pages" in args)
    }

    @Test
    fun `ppi only for png and standard only for pdf`() {
        val png = TypstExportCommand.arguments(input, root, options(ExportFormat.PNG, standard = PdfStandard.A_2B))
        assertTrue(png.containsAll(listOf("--ppi", "300")))
        assertFalse("--pdf-standard" in png)
        val svg = TypstExportCommand.arguments(input, root, options(ExportFormat.SVG))
        assertFalse("--ppi" in svg)
        assertEquals("svg", svg[svg.indexOf("--format") + 1])
    }

    @Test
    fun `page validation`() {
        for (valid in listOf("", "  ", "1", "2,5", "2,3-6,8-", "-4", "1 - 3")) {
            assertNull(valid, TypstExportCommand.validatePages(valid))
        }
        for (invalid in listOf("0", "a", "1,,2", "5-3", "-", "1-2-3", "1.5", ",")) {
            assertNotNull(invalid, TypstExportCommand.validatePages(invalid))
        }
    }

    @Test
    fun `default output next to the document`() {
        assertEquals(Path.of("/project/chapters/thesis.pdf"), TypstExportCommand.defaultOutput(input, ExportFormat.PDF))
        assertEquals(Path.of("/project/chapters/thesis-{0p}.png"), TypstExportCommand.defaultOutput(input, ExportFormat.PNG))
    }

    @Test
    fun `retargeting switches extension and default template`() {
        val pdf = Path.of("/out/thesis.pdf")
        val png = TypstExportCommand.retarget(pdf, ExportFormat.PNG)
        assertEquals(Path.of("/out/thesis-{0p}.png"), png)
        assertEquals(Path.of("/out/thesis-{0p}.svg"), TypstExportCommand.retarget(png, ExportFormat.SVG))
        assertEquals(pdf, TypstExportCommand.retarget(png, ExportFormat.PDF))
        // A custom template and unknown extensions are kept.
        assertEquals(Path.of("/out/page{p}of{t}.svg"), TypstExportCommand.retarget(Path.of("/out/page{p}of{t}.png"), ExportFormat.SVG))
        assertEquals(Path.of("/out/v1.2.pdf"), TypstExportCommand.retarget(Path.of("/out/v1.2"), ExportFormat.PDF))
    }

    @Test
    fun `page template detection and produced file names`() {
        assertTrue(TypstExportCommand.hasPageTemplate(Path.of("/out/a-{0p}.png")))
        assertFalse(TypstExportCommand.hasPageTemplate(Path.of("/out/{0p}/a.png")))
        val pattern = TypstExportCommand.outputFileNamePattern(Path.of("/out/a.b-{0p}-of-{t}.png"))
        assertTrue(pattern.matches("a.b-01-of-12.png"))
        assertFalse(pattern.matches("aXb-01-of-12.png"))
        assertFalse(pattern.matches("a.b-01-of-12.svg"))
    }
}
