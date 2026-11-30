package net.exinho.typstwriter.tinymist

import java.util.Locale

/** A downloadable Tinymist release archive for one operating system / CPU architecture. */
data class TinymistAsset(val target: String, val isZip: Boolean) {
    /** File name of the archive on the GitHub release page. */
    val archiveName: String get() = "tinymist-$target" + if (isZip) ".zip" else ".tar.gz"

    /** Name of the directory inside the archive that holds the executable. */
    val archiveRoot: String get() = "tinymist-$target"

    val executableName: String get() = if (isZip) "tinymist.exe" else "tinymist"
}

object TinymistPlatform {
    /** The Tinymist version the plugin downloads by default and is tested against. */
    const val VERSION = "0.15.12"

    val TESTED_VERSION: TinymistVersion = TinymistVersion.parse(VERSION)!!

    private const val RELEASE_BASE_URL = "https://github.com/Myriad-Dreamin/tinymist/releases/download"

    fun downloadUrl(asset: TinymistAsset, version: TinymistVersion, suffix: String = ""): String =
        "$RELEASE_BASE_URL/v$version/${asset.archiveName}$suffix"

    /** Resolves the asset for the given `os.name` / `os.arch` system property values, or `null` if unsupported. */
    fun assetFor(osName: String, osArch: String): TinymistAsset? {
        val os = osName.lowercase(Locale.ROOT)
        val arch = when (osArch.lowercase(Locale.ROOT)) {
            "amd64", "x86_64", "x64" -> "x86_64"
            "aarch64", "arm64" -> "aarch64"
            else -> return null
        }
        return when {
            os.startsWith("windows") -> TinymistAsset("$arch-pc-windows-msvc", isZip = true)
            os.startsWith("mac") -> TinymistAsset("$arch-apple-darwin", isZip = false)
            os.startsWith("linux") -> TinymistAsset("$arch-unknown-linux-gnu", isZip = false)
            else -> null
        }
    }

    fun currentAsset(): TinymistAsset? = assetFor(System.getProperty("os.name"), System.getProperty("os.arch"))

    /** Extracts the SHA-256 hex digest from the contents of a `*.sha256` file (`<hash> *<file name>`). */
    fun parseSha256(fileContent: String): String? {
        val token = fileContent.trim().split(Regex("\\s+")).firstOrNull()?.lowercase(Locale.ROOT)
        return token?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
    }
}
