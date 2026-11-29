package net.exinho.typstwriter.preview

import com.intellij.ide.BrowserUtil
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.event.CaretEvent
import com.intellij.openapi.editor.event.CaretListener
import com.intellij.openapi.editor.event.VisibleAreaListener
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
import com.intellij.util.SingleAlarm
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import net.exinho.typstwriter.lsp.TypstLsp
import net.exinho.typstwriter.project.TypstMainFileListener
import net.exinho.typstwriter.settings.TypstSettings
import net.exinho.typstwriter.tinymist.TinymistLocator
import net.exinho.typstwriter.tinymist.TinymistSetup
import java.awt.BorderLayout
import java.awt.CardLayout
import java.awt.GridBagLayout
import java.awt.Point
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

    // A fresh id per start, so a restarted preview never clashes with the one being shut down.
    private var taskId = newTaskId()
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
    private var restartRequested = false
    private var lastSent: SourcePosition? = null
    private val scrollAlarm = SingleAlarm(::sendPendingScroll, SCROLL_DEBOUNCE_MS, this)
    private var pendingScroll: SourcePosition? = null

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
        project.messageBus.connect(this).subscribe(TypstMainFileListener.TOPIC, TypstMainFileListener {
            ApplicationManager.getApplication().invokeLater { restart() }
        })
        refresh()
    }

    /** Re-renders from scratch, e.g. because a different main file was selected. */
    private fun restart() {
        if (!started || disposed) return
        if (starting) {
            restartRequested = true
            return
        }
        previewServer?.let { TinymistPreviewCommands.kill(it, taskId) }
        previewServer = null
        currentEndpoint = null
        lastSent = null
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
        val startedTaskId = newTaskId().also { taskId = it }
        ApplicationManager.getApplication().executeOnPooledThread {
            val result = runCatching { TinymistPreviewCommands.start(server, startedTaskId, input.path) }
            ApplicationManager.getApplication().invokeLater {
                starting = false
                if (disposed || restartRequested) {
                    result.onSuccess { TinymistPreviewCommands.kill(server, startedTaskId) }
                    if (restartRequested && !disposed) {
                        restartRequested = false
                        refresh()
                    }
                    return@invokeLater
                }
                result.onSuccess { endpoint ->
                    previewServer = server
                    currentEndpoint = endpoint
                    lastSent = null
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

    /** Mirrors the caret and scroll position of [editor] in the preview, depending on the settings. */
    fun bindSourceEditor(editor: Editor) {
        editor.caretModel.addCaretListener(object : CaretListener {
            override fun caretPositionChanged(event: CaretEvent) {
                if (!TypstSettings.getInstance().state.scrollSyncMode.followsCursor) return
                val position = event.newPosition
                requestScroll(SourcePosition(position.line, position.column))
            }
        }, this)
        editor.scrollingModel.addVisibleAreaListener(VisibleAreaListener { event ->
            if (!TypstSettings.getInstance().state.scrollSyncMode.followsScrolling) return@VisibleAreaListener
            val old = event.oldRectangle
            val area = event.newRectangle
            if (old != null && old.y == area.y) return@VisibleAreaListener // only scrolled horizontally or resized
            val middle = editor.xyToLogicalPosition(Point(0, area.y + area.height / 2))
            requestScroll(SourcePosition(middle.line, 0))
        }, this)
    }

    private fun requestScroll(position: SourcePosition) {
        if (currentEndpoint == null || disposed) return
        pendingScroll = position
        scrollAlarm.cancelAndRequest()
    }

    private fun sendPendingScroll() {
        val position = pendingScroll ?: return
        val server = previewServer ?: return
        if (position == lastSent) return
        lastSent = position
        val currentTask = taskId
        ApplicationManager.getApplication().executeOnPooledThread {
            TinymistPreviewCommands.scroll(server, currentTask, file.path, position.line, position.character)
        }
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

    /** A 0-based position in the source file. */
    private data class SourcePosition(val line: Int, val character: Int)

    private companion object {
        const val SCROLL_DEBOUNCE_MS = 120
        fun newTaskId() = "typstwriter-" + UUID.randomUUID()
        const val MESSAGE_CARD = "message"
        const val BROWSER_CARD = "browser"
        val LOG = logger<TypstPreviewEditor>()
    }
}
