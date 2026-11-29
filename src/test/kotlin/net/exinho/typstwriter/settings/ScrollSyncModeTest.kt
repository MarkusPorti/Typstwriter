package net.exinho.typstwriter.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollSyncModeTest {
    @Test
    fun `modes enable the expected triggers`() {
        assertFalse(ScrollSyncMode.OFF.followsCursor)
        assertFalse(ScrollSyncMode.OFF.followsScrolling)
        assertTrue(ScrollSyncMode.CURSOR.followsCursor)
        assertFalse(ScrollSyncMode.CURSOR.followsScrolling)
        assertTrue(ScrollSyncMode.SCROLL_AND_CURSOR.followsCursor)
        assertTrue(ScrollSyncMode.SCROLL_AND_CURSOR.followsScrolling)
    }
}
