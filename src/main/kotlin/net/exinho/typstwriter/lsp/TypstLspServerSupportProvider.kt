package net.exinho.typstwriter.lsp

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspServer
import com.intellij.platform.lsp.api.LspServerSupportProvider
import com.intellij.platform.lsp.api.ProjectWideLspServerDescriptor
import com.intellij.platform.lsp.api.lsWidget.LspServerWidgetItem
import net.exinho.typstwriter.icons.TypstIcons
import net.exinho.typstwriter.settings.TypstSettingsConfigurable
import net.exinho.typstwriter.tinymist.TinymistLocator
import net.exinho.typstwriter.tinymist.TinymistSetup
import java.nio.charset.StandardCharsets
import java.nio.file.Path

class TypstLspServerSupportProvider : LspServerSupportProvider {
    override fun fileOpened(project: Project, file: VirtualFile, serverStarter: LspServerSupportProvider.LspServerStarter) {
        if (!isTypstFile(file)) return
        val location = TinymistLocator.locate()
        if (location == null) {
            TinymistSetup.notifyMissing(project)
            return
        }
        serverStarter.ensureServerStarted(TypstLspServerDescriptor(project, location.executable))
    }

    override fun createLspServerWidgetItem(lspServer: LspServer, currentFile: VirtualFile?): LspServerWidgetItem =
        LspServerWidgetItem(lspServer, currentFile, TypstIcons.FILE, TypstSettingsConfigurable::class.java)

    internal companion object {
        fun isTypstFile(file: VirtualFile): Boolean = file.extension.equals("typ", ignoreCase = true)
    }
}

/** Runs `tinymist lsp` (stdio) once per project. */
class TypstLspServerDescriptor(project: Project, private val executable: Path) :
    ProjectWideLspServerDescriptor(project, "Typst") {

    override fun isSupportedFile(file: VirtualFile): Boolean = TypstLspServerSupportProvider.isTypstFile(file)

    override fun createCommandLine(): GeneralCommandLine =
        GeneralCommandLine(executable.toString(), "lsp").withCharset(StandardCharsets.UTF_8)
}

/** Helpers to reach the running Typst language server of a project. */
object TypstLsp {
    /** The language server of [project] if it is up and running, otherwise `null`. */
    fun runningServer(project: Project): LspServer? =
        com.intellij.platform.lsp.api.LspServerManager.getInstance(project)
            .getServersForProvider(TypstLspServerSupportProvider::class.java)
            .firstOrNull { it.state == com.intellij.platform.lsp.api.LspServerState.Running }
}
