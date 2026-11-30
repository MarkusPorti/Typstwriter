package net.exinho.typstwriter.lsp

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.google.gson.JsonElement
import com.intellij.platform.lsp.api.Lsp4jClient
import com.intellij.platform.lsp.api.LspServer
import com.intellij.platform.lsp.api.LspServerNotificationsHandler
import com.intellij.platform.lsp.api.LspServerSupportProvider
import com.intellij.platform.lsp.api.ProjectWideLspServerDescriptor
import com.intellij.platform.lsp.api.customization.LspCustomization
import com.intellij.platform.lsp.api.customization.LspSemanticTokensCustomizer
import com.intellij.platform.lsp.api.customization.LspSemanticTokensDisabled
import com.intellij.platform.lsp.api.lsWidget.LspServerWidgetItem
import net.exinho.typstwriter.icons.TypstIcons
import net.exinho.typstwriter.settings.TypstSettingsConfigurable
import net.exinho.typstwriter.tinymist.TinymistLocator
import net.exinho.typstwriter.tinymist.TinymistSetup
import org.eclipse.lsp4j.jsonrpc.services.JsonNotification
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

    // The lexer already colors everything, and the platform's default mapping of Tinymist's semantic
    // tokens painted over those colors (mostly with "plain"). So do not request them at all, which
    // also saves Tinymist computing and sending them after every change.
    override val lspCustomization: LspCustomization = object : LspCustomization() {
        override val semanticTokensCustomizer: LspSemanticTokensCustomizer = LspSemanticTokensDisabled
    }

    override fun createCommandLine(): GeneralCommandLine =
        GeneralCommandLine(executable.toString(), "lsp").withCharset(StandardCharsets.UTF_8)

    override fun createLsp4jClient(handler: LspServerNotificationsHandler): Lsp4jClient = TypstLsp4jClient(handler)
}

/**
 * Receives Tinymist's custom notifications. The IDE has no use for them, but without a handler it
 * logs a warning for every single one.
 */
class TypstLsp4jClient(handler: LspServerNotificationsHandler) : Lsp4jClient(handler) {
    @JsonNotification("tinymist/documentOutline")
    fun documentOutline(params: JsonElement?) {
    }

    @JsonNotification("tinymist/preview/dispose")
    fun previewDispose(params: JsonElement?) {
    }

    @JsonNotification("tinymist/preview/windowState")
    fun previewWindowState(params: JsonElement?) {
    }
}

/** Helpers to reach the running Typst language server of a project. */
object TypstLsp {
    /** The language server of [project] if it is up and running, otherwise `null`. */
    fun runningServer(project: Project): LspServer? =
        com.intellij.platform.lsp.api.LspServerManager.getInstance(project)
            .getServersForProvider(TypstLspServerSupportProvider::class.java)
            .firstOrNull { it.state == com.intellij.platform.lsp.api.LspServerState.Running }
}
