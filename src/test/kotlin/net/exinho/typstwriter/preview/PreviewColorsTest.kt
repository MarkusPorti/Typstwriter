package net.exinho.typstwriter.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color

class PreviewColorsTest {
    @Test
    fun `js strings escape quotes, backslashes, line breaks and tags`() {
        assertEquals("""'a\'b\\c\nd\x3c/style>'""", PreviewColors.jsString("a'b\\c\nd</style>"))
    }

    @Test
    fun `page style script sets background, color scheme and scrollbar css`() {
        val script = PreviewColors.pageStyleScript(Color(0x1E, 0x1F, 0x22), dark = true, scrollbarCss = "::-webkit-scrollbar { width: 10px; }")
        assertTrue(script.contains("'--typst-preview-background-color', '#1e1f22'"))
        assertTrue(script.contains("colorScheme = 'dark'"))
        assertTrue(script.contains("style.textContent = '::-webkit-scrollbar { width: 10px; }'"))
    }

    @Test
    fun `follow patch is bundled and guards against being applied twice`() {
        val script = PreviewColors.followPatchScript
        assertTrue(script.contains("window.__typstwriterFollowPatch"))
        assertTrue(script.contains("Element.prototype.scrollTo"))
        assertTrue(script.contains("requestAnimationFrame"))
    }
}
