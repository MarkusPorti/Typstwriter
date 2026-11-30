package net.exinho.typstwriter.tinymist

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import java.nio.charset.StandardCharsets
import java.nio.file.Path

/** How to update a Tinymist that is installed on the system (not by Typstwriter). */
data class UpdateHint(val text: String, val command: String? = null)

/** Version and update hints for a Tinymist executable the user installed. */
object SystemTinymist {
    private const val VERSION_TIMEOUT_MS = 5_000

    /** Runs `tinymist -V`. Blocking; call from a background thread. `null` if it fails. */
    fun readVersion(executable: Path): TinymistVersion? {
        val output = runCatching {
            CapturingProcessHandler(GeneralCommandLine(executable.toString(), "-V").withCharset(StandardCharsets.UTF_8))
                .runProcess(VERSION_TIMEOUT_MS)
        }.getOrNull() ?: return null
        if (output.isTimeout || output.exitCode != 0) return null
        return parseVersionOutput(output.stdout)
    }

    /**
     * Reads the version from the output of `tinymist -V` (`tinymist 0.15.12`). Development builds
     * like `0.16.0-dev` count as their release version.
     */
    fun parseVersionOutput(output: String): TinymistVersion? {
        val match = Regex("""(\d+)\.(\d+)\.(\d+)""").find(output.lineSequence().firstOrNull { it.isNotBlank() } ?: return null)
            ?: return null
        return TinymistVersion.parse(match.value)
    }

    /**
     * Guesses from where the executable really lives (symlinks resolved) how it was installed,
     * and how to update it that way.
     */
    fun updateHint(realPath: String, windows: Boolean): UpdateHint {
        val path = realPath.replace('\\', '/').lowercase()
        return when {
            "/.cargo/bin/" in path -> UpdateHint("It was installed with Cargo.", "cargo install --locked tinymist")
            "/cellar/" in path || path.startsWith("/opt/homebrew/") || path.startsWith("/home/linuxbrew/") ->
                UpdateHint("It was installed with Homebrew.", "brew upgrade tinymist")
            "/scoop/" in path -> UpdateHint("It was installed with Scoop.", "scoop update tinymist")
            "/microsoft/winget/" in path -> UpdateHint("It was installed with WinGet.", "winget upgrade tinymist")
            path.startsWith("/nix/store/") || "/.nix-profile/" in path -> UpdateHint("It comes from Nix; update it through your Nix configuration.")
            "/mason/" in path -> UpdateHint("It was installed by Mason (Neovim); update it there.")
            "/.vscode/extensions/" in path || "/.vscode-oss/extensions/" in path || "/.cursor/extensions/" in path ->
                UpdateHint("It belongs to the Tinymist extension of VS Code and is updated with it.")
            !windows && (path.startsWith("/usr/bin/") || path.startsWith("/bin/")) ->
                UpdateHint("It was installed by your system's package manager; update it there.")
            else -> UpdateHint("Update it the way you installed it.")
        }
    }
}
