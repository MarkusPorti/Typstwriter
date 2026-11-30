package net.exinho.typstwriter.tinymist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class SystemTinymistTest {
    @Test
    fun `reads the version from tinymist -V`() {
        assertEquals(TinymistVersion(0, 15, 12), SystemTinymist.parseVersionOutput("tinymist 0.15.12\n"))
        assertEquals(TinymistVersion(0, 16, 0), SystemTinymist.parseVersionOutput("tinymist 0.16.0-dev (abc123)"))
        assertNull(SystemTinymist.parseVersionOutput("tinymist \nBuild Timestamp: 2026-11-03"))
        assertNull(SystemTinymist.parseVersionOutput(""))
    }

    @Test
    fun `runs the executable to get its version`() {
        if (System.getProperty("os.name").startsWith("Windows")) return
        val script = Files.createTempFile("tinymist", ".sh")
        try {
            Files.writeString(script, "#!/bin/sh\necho \"tinymist 0.15.10\"\n")
            script.toFile().setExecutable(true)
            assertEquals(TinymistVersion(0, 15, 10), SystemTinymist.readVersion(script))
        } finally {
            Files.deleteIfExists(script)
        }
    }

    @Test
    fun `a missing executable has no version`() {
        assertNull(SystemTinymist.readVersion(java.nio.file.Paths.get("/nonexistent/tinymist")))
    }

    @Test
    fun `update hints by install location`() {
        fun hint(path: String, windows: Boolean = false) = SystemTinymist.updateHint(path, windows)
        assertEquals("cargo install --locked tinymist", hint("/home/u/.cargo/bin/tinymist").command)
        assertEquals("brew upgrade tinymist", hint("/opt/homebrew/Cellar/tinymist/0.15.12/bin/tinymist").command)
        assertEquals("brew upgrade tinymist", hint("/usr/local/Cellar/tinymist/0.15.12/bin/tinymist").command)
        assertEquals("brew upgrade tinymist", hint("/home/linuxbrew/.linuxbrew/bin/tinymist").command)
        assertEquals("scoop update tinymist", hint("C:\\Users\\u\\scoop\\apps\\tinymist\\current\\tinymist.exe", windows = true).command)
        assertEquals(
            "winget upgrade tinymist",
            hint("C:\\Users\\u\\AppData\\Local\\Microsoft\\WinGet\\Packages\\Myriad-Dreamin.tinymist\\tinymist.exe", windows = true).command,
        )
        assertTrue(hint("/nix/store/abc-tinymist-0.15.12/bin/tinymist").text.contains("Nix"))
        assertTrue(hint("/home/u/.local/share/nvim/mason/packages/tinymist/tinymist").text.contains("Mason"))
        assertTrue(hint("/home/u/.vscode/extensions/myriad-dreamin.tinymist-0.15.12/out/tinymist").text.contains("VS Code"))
        assertTrue(hint("/usr/bin/tinymist").text.contains("package manager"))
        assertNull(hint("/home/u/tools/tinymist").command)
    }
}
