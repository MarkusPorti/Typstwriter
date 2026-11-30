package net.exinho.typstwriter.tinymist

import com.intellij.openapi.application.PathManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.util.io.NioFiles
import com.intellij.util.io.Decompressor
import com.intellij.util.io.HttpRequests
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/** A Tinymist copy downloaded by the plugin. */
data class ManagedTinymist(val version: TinymistVersion, val executable: Path)

/**
 * Downloads, verifies and unpacks Tinymist releases into the IDE system directory, one folder per
 * version. The newest installed version is used; installing a version removes the others, so
 * installing the tested version again also works as a downgrade.
 */
@Service(Service.Level.APP)
class TinymistInstaller {
    private val baseDir: Path
        get() = PathManager.getSystemDir().resolve("typstwriter").resolve("tinymist")

    /** The newest installed managed copy, if any. */
    fun managed(): ManagedTinymist? {
        val asset = TinymistPlatform.currentAsset() ?: return null
        val dirs = runCatching { baseDir.listDirectoryEntries().filter { it.isDirectory() } }.getOrDefault(emptyList())
        return dirs.mapNotNull { dir ->
            val version = TinymistVersion.parse(dir.name) ?: return@mapNotNull null
            val executable = dir.resolve(asset.executableName)
            if (Files.isRegularFile(executable)) ManagedTinymist(version, executable) else null
        }.maxByOrNull { it.version }
    }

    /** The executable of the newest installed managed copy, if any. */
    fun managedExecutable(): Path? = managed()?.executable

    /** Blocking; call from a background thread. Returns the installed executable. */
    @Throws(IOException::class)
    fun install(indicator: ProgressIndicator, version: TinymistVersion = TinymistPlatform.TESTED_VERSION): Path {
        val asset = TinymistPlatform.currentAsset()
            ?: throw IOException("No Tinymist build is available for ${System.getProperty("os.name")} / ${System.getProperty("os.arch")}.")
        indicator.isIndeterminate = false
        indicator.text = "Downloading Tinymist $version"

        val installDir = baseDir.resolve(version.toString())
        Files.createDirectories(baseDir)
        val workDir = Files.createTempDirectory(baseDir, "download-")
        try {
            val expectedHash = HttpRequests.request(TinymistPlatform.downloadUrl(asset, version, ".sha256"))
                .readString(indicator)
                .let { TinymistPlatform.parseSha256(it) ?: throw IOException("Unexpected checksum file format.") }

            val archive = workDir.resolve(asset.archiveName)
            HttpRequests.request(TinymistPlatform.downloadUrl(asset, version)).saveToFile(archive, indicator)

            indicator.text = "Verifying Tinymist $version"
            val actualHash = sha256(archive)
            if (actualHash != expectedHash) {
                throw IOException("Checksum mismatch for ${asset.archiveName}: expected $expectedHash but was $actualHash.")
            }

            indicator.text = "Unpacking Tinymist $version"
            val unpacked = workDir.resolve("unpacked")
            val decompressor = if (asset.isZip) Decompressor.Zip(archive) else Decompressor.Tar(archive)
            decompressor.removePrefixPath(asset.archiveRoot).extract(unpacked)
            val executable = unpacked.resolve(asset.executableName)
            if (!Files.isRegularFile(executable)) throw IOException("The archive does not contain ${asset.executableName}.")
            executable.toFile().setExecutable(true)

            NioFiles.deleteRecursively(installDir)
            Files.move(unpacked, installDir, StandardCopyOption.ATOMIC_MOVE)
            removeOtherVersions(keep = installDir)
            return installDir.resolve(asset.executableName)
        } finally {
            NioFiles.deleteRecursively(workDir)
        }
    }

    /** Old copies are not needed anymore; a running server of an old copy keeps its files on Unix, and on
     *  Windows a locked folder is simply left behind and removed next time. */
    private fun removeOtherVersions(keep: Path) {
        val dirs = runCatching { baseDir.listDirectoryEntries() }.getOrDefault(emptyList())
        for (dir in dirs) {
            if (dir != keep && dir.isDirectory() && TinymistVersion.parse(dir.name) != null) {
                runCatching { NioFiles.deleteRecursively(dir) }
            }
        }
    }

    private fun sha256(file: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
