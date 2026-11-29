package net.exinho.typstwriter.project

import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Converts between file paths and the string stored in `.idea/typstwriter.xml`.
 * Files inside the project are stored relative to the project directory (with `/` separators) so
 * the configuration survives moving the project; other files are stored as absolute paths.
 */
object MainFilePaths {
    fun encode(projectBase: Path?, file: Path): String {
        val normalized = file.toAbsolutePath().normalize()
        val base = projectBase?.toAbsolutePath()?.normalize()
        return if (base != null && normalized.startsWith(base) && normalized != base) {
            base.relativize(normalized).joinToString("/")
        } else {
            normalized.toString().replace('\\', '/')
        }
    }

    /** Returns the absolute path for a stored value, or `null` if it is empty or malformed. */
    fun decode(projectBase: Path?, stored: String): Path? {
        if (stored.isBlank()) return null
        return try {
            val path = Paths.get(stored)
            if (path.isAbsolute) path.normalize() else projectBase?.resolve(path)?.normalize()
        } catch (_: InvalidPathException) {
            null
        }
    }
}
