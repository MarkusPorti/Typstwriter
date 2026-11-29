package net.exinho.typstwriter.preview

import com.intellij.ide.BrowserUtil
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspServer
import com.intellij.platform.lsp.api.LspServerManager
import com.intellij.platform.lsp.api.LspServerManagerListener
import com.intellij.platform.lsp.api.LspServerState
import com.intellij.ui.components.JBLabel
import com.intellij.ui.jcef.JBCefApp
import com.intellij.ui.jcef.JBCefBrowser
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import net.exinho.typstwriter.lsp.TypstLsp
import net.exinho.typstwriter.tinymist.TinymistLocator
import net.exinho.typstwriter.tinymist.TinymistSetup
import java.awt.BorderLayout
import java.awt.CardLayout
import java.awt.GridBagLayout
import java.awt.event.HierarchyEvent
import java.beans.PropertyChangeListener
import java.util.UUID
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.SwingConstants

/**
 * The rendered-document half of the Typst split editor.
 *
 * The preview is produced by Tinymist's preview server, which is started through the language
 * server (so the document is compiled once and unsaved changes show up live) and displayed in an
 * embedded browser (JCEF). The preview is started lazily, when the component is first shown.
 */
class TypstPreviewEditor(
    private val project: Project,
    private val file: VirtualFile,
) : UserDataHolderBase(), FileEditor {

    private val taskId = "typstwriter-" + UUID.randomUUID()
    private val root = JPanel(CardLayout())
    private val messageLabel = JBLabel("", SwingConstants.CENTER)
    private val actionButton = JButton().apply { isVisible = false }
    private var browser: JBCefBrowser? = null

    // Accessed on the EDT only.
    private var started = false
    private var disposed = false
    private var previewServer: LspServer? = null
    private var starting = false
    private var currentEndpoint: PreviewEndpoint? = null

    init {
        root.add(createMessagePanel(), MESSAGE_CARD)
        showMessage("Preview not started yet.")
        root.addHierarchyListener { event ->
            if (event.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L && root.isShowing) onShown()
        }
    }

    private fun createMessagePanel(): JComponent {
        val panel = JPanel(GridBagLayout())
        val content = JPanel(BorderLayout(0, JBUI.scale(8)))
        content.isOpaque = false
        content.add(messageLabel, BorderLayout.CENTER)
        content.add(JPanel().apply { isOpaque = false; add(actionButton) }, BorderLayout.SOUTH)
        panel.add(content)
        panel.background = UIUtil.getPanelBackground()
        return panel
    }

    private fun onShown() {
        if (started || disposed) return
        started = true
        LspServerManager.getInstance(project).addLspServerManagerListener(object : LspServerManagerListener {
            override fun serverStateChanged(lspServer: LspServer) {
                ApplicationManager.getApplication().invokeLater { onServerStateChanged(lspServer) }
            }
        }, this, true)
        refresh()
    }

    private fun onServerStateChanged(server: LspServer) {
        if (disposed) return
        if (server.state == LspServerState.Running && server !== previewServer) {
            refresh()
        } else if (server === previewServer && server.state != LspServerState.Running) {
            previewServer = null
            currentEndpoint = null
            refresh()
        }
    }

    /** Brings the preview in line with the current state of the language server. */
    private fun refresh() {
        if (disposed || starting) return
        val server = TypstLsp.runningServer(project)
        if (server == null) {
            if (TinymistLocator.locate() == null) {
                showMessage("Tinymist is needed to render a preview.", "Download Tinymist") {
                    TinymistSetup.downloadAndRestart(project)
                }
            } else {
                showMessage("Waiting for the Typst language server…")
            }
            return
        }
        if (server === previewServer) return
        if (!file.isInLocalFileSystem) {
            showMessage("Only files on the local file system can be previewed.")
            return
        }
        start(server)
    }

    private fun start(server: LspServer) {
        starting = true
        showMessage("Starting preview…")
        val input = PreviewTargets.resolve(project, file)
        ApplicationManager.getApplication().executeOnPooledThread {
            val result = runCatching { TinymistPreviewCommands.start(server, taskId, input.path) }
            ApplicationManager.getApplication().invokeLater {
                starting = false
                if (disposed) {
                    result.onSuccess { TinymistPreviewCommands.kill(server, taskId) }
                    return@invokeLater
                }
                result.onSuccess { endpoint ->
                    previewServer = server
                    currentEndpoint = endpoint
                    showPreview(endpoint)
                }.onFailure { error ->
                    LOG.warn("Could not start the preview", error)
                    showMessage("Could not start the preview: ${error.message}", "Retry") { refresh() }
                }
            }
        }
    }

    private fun showPreview(endpoint: PreviewEndpoint) {
        if (!JBCefApp.isSupported()) {
            showMessage("This IDE runtime does not support the embedded browser (JCEF).", "Open Preview in Browser") {
                BrowserUtil.browse(endpoint.url)
            }
            return
        }
        val existing = browser
        if (existing != null) {
            existing.loadURL(endpoint.url)
        } else {
            val created = JBCefBrowser(endpoint.url)
            Disposer.register(this, created)
            browser = created
            root.add(created.component, BROWSER_CARD)
        }
        (root.layout as CardLayout).show(root, BROWSER_CARD)
    }

    private fun showMessage(text: String, buttonText: String? = null, onClick: (() -> Unit)? = null) {
        messageLabel.text = text
        actionButton.actionListeners.forEach { actionButton.removeActionListener(it) }
        actionButton.isVisible = buttonText != null
        if (buttonText != null && onClick != null) {
            actionButton.text = buttonText
            actionButton.addActionListener { onClick() }
        }
        (root.layout as CardLayout).show(root, MESSAGE_CARD)
    }

    override fun getComponent(): JComponent = root

    override fun getPreferredFocusedComponent(): JComponent? = null

    override fun getName(): String = "Typst Preview"

    override fun getFile(): VirtualFile = file

    override fun setState(state: FileEditorState) {}

    override fun isModified(): Boolean = false

    override fun isValid(): Boolean = file.isValid

    override fun addPropertyChangeListener(listener: PropertyChangeListener) {}

    override fun removePropertyChangeListener(listener: PropertyChangeListener) {}

    override fun dispose() {
        disposed = true
        previewServer?.let { server ->
            ApplicationManager.getApplication().executeOnPooledThread {
                runCatching { TinymistPreviewCommands.kill(server, taskId) }
            }
        }
        previewServer = null
    }

    private companion object {
        const val MESSAGE_CARD = "message"
        const val BROWSER_CARD = "browser"
        val LOG = logger<TypstPreviewEditor>()
    }
}
