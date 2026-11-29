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

/** Downloads, verifies and unpacks the pinned Tinymist release into the IDE system directory. */
@Service(Service.Level.APP)
class TinymistInstaller {
    private val installDir: Path
        get() = PathManager.getSystemDir().resolve("typstwriter").resolve("tinymist").resolve(TinymistPlatform.VERSION)

    /** The executable of the already installed managed copy, if any. */
    fun managedExecutable(): Path? {
        val asset = TinymistPlatform.currentAsset() ?: return null
        return installDir.resolve(asset.executableName).takeIf { Files.isRegularFile(it) }
    }

    /** Blocking; call from a background thread. Returns the installed executable. */
    @Throws(IOException::class)
    fun install(indicator: ProgressIndicator): Path {
        val asset = TinymistPlatform.currentAsset()
            ?: throw IOException("No Tinymist build is available for ${System.getProperty("os.name")} / ${System.getProperty("os.arch")}.")
        indicator.isIndeterminate = false
        indicator.text = "Downloading Tinymist ${TinymistPlatform.VERSION}"

        val parent = installDir.parent
        Files.createDirectories(parent)
        val workDir = Files.createTempDirectory(parent, "download-")
        try {
            val expectedHash = HttpRequests.request(TinymistPlatform.downloadUrl(asset, ".sha256"))
                .readString(indicator)
                .let { TinymistPlatform.parseSha256(it) ?: throw IOException("Unexpected checksum file format.") }

            val archive = workDir.resolve(asset.archiveName)
            HttpRequests.request(TinymistPlatform.downloadUrl(asset)).saveToFile(archive, indicator)

            indicator.text = "Verifying Tinymist ${TinymistPlatform.VERSION}"
            val actualHash = sha256(archive)
            if (actualHash != expectedHash) {
                throw IOException("Checksum mismatch for ${asset.archiveName}: expected $expectedHash but was $actualHash.")
            }

            indicator.text = "Unpacking Tinymist ${TinymistPlatform.VERSION}"
            val unpacked = workDir.resolve("unpacked")
            val decompressor = if (asset.isZip) Decompressor.Zip(archive) else Decompressor.Tar(archive)
            decompressor.removePrefixPath(asset.archiveRoot).extract(unpacked)
            val executable = unpacked.resolve(asset.executableName)
            if (!Files.isRegularFile(executable)) throw IOException("The archive does not contain ${asset.executableName}.")
            executable.toFile().setExecutable(true)

            NioFiles.deleteRecursively(installDir)
            Files.move(unpacked, installDir, StandardCopyOption.ATOMIC_MOVE)
            return installDir.resolve(asset.executableName)
        } finally {
            NioFiles.deleteRecursively(workDir)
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
