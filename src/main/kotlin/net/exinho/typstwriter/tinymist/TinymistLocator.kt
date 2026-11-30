package net.exinho.typstwriter.tinymist

import com.intellij.openapi.components.service
import com.intellij.openapi.util.SystemInfo
import com.intellij.util.EnvironmentUtil
import net.exinho.typstwriter.settings.TypstSettings
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/** Where a Tinymist executable was found. */
enum class TinymistSource(val description: String) {
    CUSTOM("custom path from settings"),
    MANAGED("downloaded by Typstwriter"),
    PATH("found on PATH"),
}

/** [version] is known for the copy managed by the plugin only. */
data class TinymistLocation(val executable: Path, val source: TinymistSource, val version: TinymistVersion? = null)

object TinymistLocator {
    /**
     * Finds a usable Tinymist executable. Order: custom path from the settings, the copy managed by
     * the plugin, then the `PATH`. A configured but invalid custom path is *not* silently ignored.
     */
    fun locate(): TinymistLocation? {
        val custom = TypstSettings.getInstance().state.customTinymistPath.trim()
        if (custom.isNotEmpty()) {
            val path = runCatching { Paths.get(custom) }.getOrNull()
            return if (path != null && Files.isRegularFile(path)) TinymistLocation(path, TinymistSource.CUSTOM) else null
        }
        service<TinymistInstaller>().managed()?.let { return TinymistLocation(it.executable, TinymistSource.MANAGED, it.version) }
        // EnvironmentUtil has the PATH of the login shell, also when the IDE was started from a desktop launcher.
        ExecutableSearch.findFirst(
            name = "tinymist",
            pathValue = EnvironmentUtil.getValue("PATH") ?: System.getenv("PATH"),
            windows = SystemInfo.isWindows,
            windowsExtensions = EnvironmentUtil.getValue("PATHEXT"),
        )?.let { return TinymistLocation(it, TinymistSource.PATH) }
        return null
    }
}
