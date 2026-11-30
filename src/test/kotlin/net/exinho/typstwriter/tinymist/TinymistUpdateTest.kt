package net.exinho.typstwriter.tinymist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TinymistUpdateTest {
    private fun v(text: String) = TinymistVersion.parse(text)!!

    @Test
    fun `parses versions and release tags, but not pre-releases`() {
        assertEquals(TinymistVersion(0, 15, 12), TinymistVersion.parse("v0.15.12"))
        assertEquals(TinymistVersion(1, 0, 0), TinymistVersion.parse("1.0.0"))
        assertNull(TinymistVersion.parse("v0.15.12-rc1"))
        assertNull(TinymistVersion.parse("latest"))
        assertNull(TinymistVersion.parse(""))
        assertEquals("0.15.12", v("v0.15.12").toString())
    }

    @Test
    fun `compares numerically, not as text`() {
        assertTrue(v("0.15.12") > v("0.15.9"))
        assertTrue(v("0.16.0") > v("0.15.99"))
        assertTrue(v("1.0.0") > v("0.99.99"))
    }

    @Test
    fun `the tested version is valid`() {
        assertEquals(TinymistPlatform.VERSION, TinymistPlatform.TESTED_VERSION.toString())
    }

    @Test
    fun `reads the latest release from the GitHub answer`() {
        val json = """{"tag_name": "v0.16.0", "html_url": "https://github.com/x/y/releases/tag/v0.16.0", "draft": false, "prerelease": false}"""
        val release = TinymistReleases.parseLatest(json)!!
        assertEquals(v("0.16.0"), release.version)
        assertEquals("https://github.com/x/y/releases/tag/v0.16.0", release.notesUrl)
    }

    @Test
    fun `rejects pre-releases, drafts and unexpected answers`() {
        assertNull(TinymistReleases.parseLatest("""{"tag_name": "v0.16.0", "prerelease": true}"""))
        assertNull(TinymistReleases.parseLatest("""{"tag_name": "v0.16.0", "draft": true}"""))
        assertNull(TinymistReleases.parseLatest("""{"tag_name": "nightly"}"""))
        assertNull(TinymistReleases.parseLatest("""{"message": "API rate limit exceeded"}"""))
        assertNull(TinymistReleases.parseLatest("not json"))
    }

    @Test
    fun `a check is due once a day`() {
        val day = TinymistUpdatePolicy.CHECK_INTERVAL_MS
        assertTrue(TinymistUpdatePolicy.isCheckDue(0, 1_000))
        assertFalse(TinymistUpdatePolicy.isCheckDue(1_000, 1_000 + day - 1))
        assertTrue(TinymistUpdatePolicy.isCheckDue(1_000, 1_000 + day))
        // Clock went backwards: check rather than wait for a long time.
        assertTrue(TinymistUpdatePolicy.isCheckDue(10_000, 5_000))
    }

    @Test
    fun `offers only newer versions that are not ignored`() {
        assertTrue(TinymistUpdatePolicy.shouldOffer(v("0.15.12"), v("0.16.0"), ignored = null, explicit = false))
        assertFalse(TinymistUpdatePolicy.shouldOffer(v("0.15.12"), v("0.15.12"), ignored = null, explicit = false))
        assertFalse(TinymistUpdatePolicy.shouldOffer(v("0.16.0"), v("0.15.12"), ignored = null, explicit = false))
        // Ignored: not offered automatically, but a newer one is, and an explicit check offers it anyway.
        assertFalse(TinymistUpdatePolicy.shouldOffer(v("0.15.12"), v("0.16.0"), ignored = v("0.16.0"), explicit = false))
        assertTrue(TinymistUpdatePolicy.shouldOffer(v("0.15.12"), v("0.16.1"), ignored = v("0.16.0"), explicit = false))
        assertTrue(TinymistUpdatePolicy.shouldOffer(v("0.15.12"), v("0.16.0"), ignored = v("0.16.0"), explicit = true))
        // Unknown installed version: only an explicit check offers the release.
        assertTrue(TinymistUpdatePolicy.shouldOffer(null, v("0.16.0"), ignored = null, explicit = true))
        assertFalse(TinymistUpdatePolicy.shouldOffer(null, v("0.16.0"), ignored = null, explicit = false))
    }

    @Test
    fun `release download urls use the requested version`() {
        val asset = TinymistPlatform.assetFor("Linux", "amd64")!!
        assertEquals(
            "https://github.com/Myriad-Dreamin/tinymist/releases/download/v0.16.0/tinymist-x86_64-unknown-linux-gnu.tar.gz",
            TinymistPlatform.downloadUrl(asset, v("0.16.0")),
        )
    }
}
