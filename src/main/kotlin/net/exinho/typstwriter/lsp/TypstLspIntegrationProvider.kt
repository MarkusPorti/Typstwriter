package net.exinho.typstwriter.lsp

import com.google.gson.JsonElement
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.Lsp4jClient
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.platform.lsp.api.LspServerNotificationsHandler
import com.intellij.platform.lsp.api.LspServerState
import com.intellij.platform.lsp.api.ProjectWideLspClientDescriptor
import com.intellij.platform.lsp.api.customization.LspCustomization
import com.intellij.platform.lsp.api.customization.LspSemanticTokensCustomizer
import com.intellij.platform.lsp.api.customization.LspSemanticTokensDisabled
import com.intellij.platform.lsp.api.lsWidget.LspClientWidgetItem
import net.exinho.typstwriter.icons.TypstIcons
import net.exinho.typstwriter.settings.TypstSettingsConfigurable
import net.exinho.typstwriter.tinymist.TinymistLocator
import net.exinho.typstwriter.tinymist.TinymistSetup
import net.exinho.typstwriter.tinymist.TinymistUpdateChecker
import org.eclipse.lsp4j.jsonrpc.services.JsonNotification
import java.nio.charset.StandardCharsets
import java.nio.file.Path

/** Starts Tinymist for Typst files through the platform LSP API. */
class TypstLspIntegrationProvider : LspIntegrationProvider {
    override fun fileOpened(project: Project, file: VirtualFile, clientStarter: LspIntegrationProvider.LspClientStarter) {
        if (!isTypstFile(file)) return
        val location = TinymistLocator.locate()
        if (location == null) {
            TinymistSetup.notifyMissing(project)
            return
        }
        clientStarter.ensureClientStarted(TypstLspClientDescriptor(project, location.executable))
        TinymistUpdateChecker.checkIfDue(project)
    }

    override fun createWidgetItem(lspClient: LspClient, currentFile: VirtualFile?): LspClientWidgetItem =
        LspClientWidgetItem(lspClient, currentFile, TypstIcons.FILE, TypstSettingsConfigurable::class.java)

    internal companion object {
        fun isTypstFile(file: VirtualFile): Boolean = file.extension.equals("typ", ignoreCase = true)
    }
}

/** Runs `tinymist lsp` (stdio) once per project. */
class TypstLspClientDescriptor(project: Project, private val executable: Path) :
    ProjectWideLspClientDescriptor(project, "Typst") {

    override fun isSupportedFile(file: VirtualFile): Boolean = TypstLspIntegrationProvider.isTypstFile(file)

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
    /** The client of [project]'s language server if the server is up and running, otherwise `null`. */
    fun runningClient(project: Project): LspClient? =
        LspClientManager.getInstance(project)
            .getClients(TypstLspIntegrationProvider::class.java)
            .firstOrNull { it.state == LspServerState.Running }

    /** Restarts the Typst language server of [project], e.g. after the executable changed. */
    fun restart(project: Project) {
        LspClientManager.getInstance(project).stopAndRestartClientsIfNeeded(TypstLspIntegrationProvider::class.java)
    }
}
