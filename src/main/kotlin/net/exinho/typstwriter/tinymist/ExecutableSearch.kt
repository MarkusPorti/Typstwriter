package net.exinho.typstwriter.tinymist

import java.io.File
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Looks up an executable in a `PATH` value. Own implementation because the platform helpers that
 * exist in 2026.2 are scheduled for removal in 2026.3, and their replacement only exists from 2026.3.
 * Once the minimum IDE is 2026.3, replace this with `PathEnvironmentVariableUtil.findFirst(name)`.
 */
object ExecutableSearch {
    /**
     * The first file named [name] in the directories of [pathValue] that [isExecutable] accepts.
     * On Windows the extensions from [windowsExtensions] (`PATHEXT`) are tried as well.
     */
    fun findFirst(
        name: String,
        pathValue: String?,
        windows: Boolean,
        windowsExtensions: String? = null,
        separator: String = File.pathSeparator,
        isExecutable: (Path) -> Boolean = { Files.isRegularFile(it) && Files.isExecutable(it) },
    ): Path? {
        if (pathValue.isNullOrBlank()) return null
        val candidates = if (windows) {
            val extensions = (windowsExtensions ?: ".COM;.EXE;.BAT;.CMD").split(';').filter { it.isNotBlank() }
            listOf(name) + extensions.map { name + it.lowercase() }
        } else {
            listOf(name)
        }
        for (directory in pathValue.split(separator)) {
            val dir = directory.trim().removeSurrounding("\"")
            if (dir.isEmpty()) continue
            for (candidate in candidates) {
                val file = try {
                    Paths.get(dir, candidate)
                } catch (_: InvalidPathException) {
                    continue
                }
                if (isExecutable(file)) return file
            }
        }
        return null
    }
}
