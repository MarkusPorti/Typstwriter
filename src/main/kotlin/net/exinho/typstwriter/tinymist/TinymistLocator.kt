package net.exinho.typstwriter.tinymist

import com.intellij.execution.configurations.PathEnvironmentVariableUtil
import com.intellij.openapi.components.service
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

data class TinymistLocation(val executable: Path, val source: TinymistSource)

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
        service<TinymistInstaller>().managedExecutable()?.let { return TinymistLocation(it, TinymistSource.MANAGED) }
        PathEnvironmentVariableUtil.findAllExeFilesInPath("tinymist").firstOrNull()?.let { return TinymistLocation(it.toPath(), TinymistSource.PATH) }
        return null
    }
}
