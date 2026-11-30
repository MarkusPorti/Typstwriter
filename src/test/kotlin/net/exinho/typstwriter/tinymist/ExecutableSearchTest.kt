package net.exinho.typstwriter.tinymist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Paths

class ExecutableSearchTest {
    @Test
    fun `finds the first matching directory in path order`() {
        val existing = setOf(Paths.get("/b/tinymist"), Paths.get("/c/tinymist"))
        val found = ExecutableSearch.findFirst("tinymist", "/a:/b:/c", windows = false, separator = ":") { it in existing }
        assertEquals(Paths.get("/b/tinymist"), found)
    }

    @Test
    fun `tries windows extensions and ignores empty and quoted entries`() {
        val existing = setOf(Paths.get("C:\\tools", "tinymist.exe"))
        val found = ExecutableSearch.findFirst(
            "tinymist", ";\"C:\\tools\";", windows = true, windowsExtensions = ".COM;.EXE", separator = ";",
        ) { it in existing }
        assertEquals(Paths.get("C:\\tools", "tinymist.exe"), found)
    }

    @Test
    fun `nothing found or no path`() {
        assertNull(ExecutableSearch.findFirst("tinymist", "/a:/b", windows = false, separator = ":") { false })
        assertNull(ExecutableSearch.findFirst("tinymist", null, windows = false) { true })
        assertNull(ExecutableSearch.findFirst("tinymist", "  ", windows = false) { true })
    }

    @Test
    fun `finds a real executable on this machine`() {
        // `sh` exists on every Unix system the tests run on; skip elsewhere.
        if (System.getProperty("os.name").startsWith("Windows")) return
        val found = ExecutableSearch.findFirst("sh", System.getenv("PATH"), windows = false)
        assertEquals("sh", found?.fileName?.toString())
    }
}
