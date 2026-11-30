package net.exinho.typstwriter.tinymist

import com.google.gson.JsonParser
import com.intellij.util.io.HttpRequests
import java.io.IOException

/** The newest stable Tinymist release on GitHub. */
data class TinymistRelease(val version: TinymistVersion, val notesUrl: String)

/** Asks GitHub for the newest Tinymist release. */
object TinymistReleases {
    private const val LATEST_URL = "https://api.github.com/repos/Myriad-Dreamin/tinymist/releases/latest"
    private const val TIMEOUT_MS = 10_000

    /** Blocking; call from a background thread. */
    @Throws(IOException::class)
    fun fetchLatest(): TinymistRelease {
        val json = HttpRequests.request(LATEST_URL)
            .accept("application/vnd.github+json")
            .connectTimeout(TIMEOUT_MS)
            .readTimeout(TIMEOUT_MS)
            .readString()
        return parseLatest(json) ?: throw IOException("Unexpected answer from GitHub about the latest Tinymist release.")
    }

    /**
     * Reads the answer of GitHub's "latest release" endpoint. GitHub never returns drafts or
     * pre-releases there, but those are rejected here as well in case that changes.
     */
    fun parseLatest(json: String): TinymistRelease? {
        val release = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        if (release.get("draft")?.asBoolean == true || release.get("prerelease")?.asBoolean == true) return null
        val version = release.get("tag_name")?.takeIf { it.isJsonPrimitive }?.asString?.let(TinymistVersion::parse) ?: return null
        val url = release.get("html_url")?.takeIf { it.isJsonPrimitive }?.asString
            ?: "https://github.com/Myriad-Dreamin/tinymist/releases/tag/v$version"
        return TinymistRelease(version, url)
    }
}
