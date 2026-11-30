package net.exinho.typstwriter.tinymist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TinymistPlatformTest {
    @Test
    fun `maps operating systems and architectures to release assets`() {
        assertEquals("tinymist-x86_64-unknown-linux-gnu.tar.gz", TinymistPlatform.assetFor("Linux", "amd64")?.archiveName)
        assertEquals("tinymist-aarch64-unknown-linux-gnu.tar.gz", TinymistPlatform.assetFor("Linux", "aarch64")?.archiveName)
        assertEquals("tinymist-aarch64-apple-darwin.tar.gz", TinymistPlatform.assetFor("Mac OS X", "aarch64")?.archiveName)
        assertEquals("tinymist-x86_64-apple-darwin.tar.gz", TinymistPlatform.assetFor("Mac OS X", "x86_64")?.archiveName)
        assertEquals("tinymist-x86_64-pc-windows-msvc.zip", TinymistPlatform.assetFor("Windows 11", "amd64")?.archiveName)
    }

    @Test
    fun `unsupported platforms yield no asset`() {
        assertNull(TinymistPlatform.assetFor("FreeBSD", "amd64"))
        assertNull(TinymistPlatform.assetFor("Linux", "riscv64"))
    }

    @Test
    fun `executable names and archive roots`() {
        val windows = TinymistPlatform.assetFor("Windows 11", "amd64")!!
        assertEquals("tinymist.exe", windows.executableName)
        assertEquals("tinymist-x86_64-pc-windows-msvc", windows.archiveRoot)
        assertEquals("tinymist", TinymistPlatform.assetFor("Linux", "amd64")!!.executableName)
    }

    @Test
    fun `builds download urls`() {
        val asset = TinymistPlatform.assetFor("Linux", "amd64")!!
        assertEquals(
            "https://github.com/Myriad-Dreamin/tinymist/releases/download/v${TinymistPlatform.VERSION}/tinymist-x86_64-unknown-linux-gnu.tar.gz.sha256",
            TinymistPlatform.downloadUrl(asset, TinymistPlatform.TESTED_VERSION, ".sha256"),
        )
    }

    @Test
    fun `parses sha256 files`() {
        val hash = "95f98715f2bc3ecff528124dd691db074c15de1fe0ed2dfa8be43dda6dbbb967"
        assertEquals(hash, TinymistPlatform.parseSha256("$hash *tinymist-x86_64-unknown-linux-gnu.tar.gz\n"))
        assertEquals(hash, TinymistPlatform.parseSha256(hash.uppercase()))
        assertNull(TinymistPlatform.parseSha256("<html>not found</html>"))
        assertNull(TinymistPlatform.parseSha256(""))
    }
}
