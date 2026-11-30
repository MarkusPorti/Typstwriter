package net.exinho.typstwriter.preview

import com.intellij.ide.BrowserUtil
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.editor.Document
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
import com.intellij.ui.components.JBLabel
import com.intellij.util.Alarm
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import net.exinho.typstwriter.project.TypstMainFileListener
import net.exinho.typstwriter.settings.TypstSettings
import net.exinho.typstwriter.tinymist.TinymistSetup
import java.awt.BorderLayout
import java.awt.CardLayout
import java.awt.GridBagLayout
import java.awt.Point
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import java.awt.event.FocusListener
import java.awt.event.HierarchyEvent
import java.beans.PropertyChangeListener
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.SwingConstants

/**
 * The rendered-document half of the Typst split editor.
 *
 * The editor itself is only a window onto a shared [TypstPreviewSession]: it shows the session's
 * state (or its browser) while visible and forwards the position of the source editor to it.
 */
class TypstPreviewEditor(
    private val project: Project,
    private val file: VirtualFile,
) : UserDataHolderBase(), FileEditor {

    private val root = JPanel(CardLayout())
    private val browserHost = JPanel(BorderLayout())
    private val messageLabel = JBLabel("", SwingConstants.CENTER)
    private val actionButton = JButton().apply { isVisible = false }

    // All of the following is accessed on the EDT only.
    private var disposed = false
    private var subscribedToMainFile = false
    private var session: TypstPreviewSession? = null
    private var sessionListener: Disposable? = null

    private var pendingScroll: List<SourcePosition> = emptyList()
    private var sourceEditor: Editor? = null
    private var sourceFocusListener: FocusListener? = null
    private var initialSyncPending = false
    // True once this editor has seen the session not running, i.e. the page may still be starting up.
    private var sawStartup = false
    private val syncAlarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, this)
    private val scrollAlarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, this)
    private val scrollThrottle = ScrollThrottle(SCROLL_INTERVAL_MS)

    init {
        root.add(createMessagePanel(), MESSAGE_CARD)
        root.add(browserHost, BROWSER_CARD)
        showMessage("Preview not started yet.")
        root.addHierarchyListener { event ->
            if (event.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L && root.isShowing) {
                // Swing delivers this event from inside addNotify(), before the children (such as the
                // shared browser component) have been notified. Laying them out right now fails
                // ("Already disposed" in JBCefOsrComponent), so wait until addNotify() has finished.
                ApplicationManager.getApplication().invokeLater(
                    { if (!disposed && root.isShowing) onShown() },
                    ModalityState.stateForComponent(root),
                )
            }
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

    /** Called every time the editor becomes visible; the browser may have been used by another editor meanwhile. */
    private fun onShown() {
        if (disposed) return
        initialSyncPending = true
        if (!subscribedToMainFile) {
            subscribedToMainFile = true
            project.messageBus.connect(this).subscribe(TypstMainFileListener.TOPIC, TypstMainFileListener {
                ApplicationManager.getApplication().invokeLater { if (root.isShowing) attachSession() }
            })
        }
        attachSession()
    }

    /** Makes sure this editor observes the session of the document that is currently the preview target. */
    private fun attachSession() {
        if (disposed) return
        if (!file.isInLocalFileSystem) {
            detachSession()
            showMessage("Only files on the local file system can be previewed.")
            return
        }
        val target = PreviewTargets.resolve(project, file)
        if (session?.target != target) {
            detachSession()
            val service = TypstPreviewService.getInstance(project)
            val acquired = service.acquire(target)
            val listenerParent = Disposer.newDisposable(this, "typst preview session listener")
            session = acquired
            sessionListener = listenerParent
            acquired.addListener(listenerParent) { render() }
        }
        render()
    }

    private fun detachSession() {
        sessionListener?.let { Disposer.dispose(it) }
        sessionListener = null
        session?.let { TypstPreviewService.getInstance(project).release(it) }
        session = null
    }

    private fun render() {
        val current = session ?: return
        if (disposed || !root.isShowing) return
        val state = current.state
        if (state !is TypstPreviewSession.State.Running) sawStartup = true
        when (state) {
            TypstPreviewSession.State.WaitingForServer -> showMessage("Waiting for the Typst language server…")
            TypstPreviewSession.State.Starting -> showMessage("Starting preview…")
            TypstPreviewSession.State.MissingTinymist ->
                showMessage("Tinymist is needed to render a preview.", "Download Tinymist") {
                    TinymistSetup.downloadAndRestart(project)
                }
            is TypstPreviewSession.State.Failed ->
                showMessage("Could not start the preview: ${state.message}", "Retry") { current.retry() }
            is TypstPreviewSession.State.Running -> {
                showBrowser(current, state.endpoint)
                if (initialSyncPending) {
                    initialSyncPending = false
                    // A page that was just started needs a moment to connect before it can scroll.
                    scheduleSync(if (sawStartup) FRESH_START_SYNC_DELAY_MS else SYNC_DELAY_MS)
                }
                sawStartup = false
            }
        }
    }

    /** Jumps the preview to where the caret of the source editor is, e.g. after switching to this file. */
    private fun scheduleSync(delayMs: Int) {
        syncAlarm.cancelAllRequests()
        syncAlarm.addRequest({ syncToCaret() }, delayMs)
    }

    private fun syncToCaret() {
        val editor = sourceEditor ?: return
        if (disposed || !root.isShowing || editor.isDisposed) return
        if (!TypstSettings.getInstance().state.scrollSyncMode.followsCursor) return
        val offset = editor.caretModel.offset
        val document = editor.document
        val line = document.getLineNumber(offset)
        val candidates = ScrollTargets.forCaret(DocumentLines(document), line, offset - document.getLineStartOffset(line))
        session?.scrollTo(file.path, candidates, force = true)
    }

    private fun showBrowser(current: TypstPreviewSession, endpoint: PreviewEndpoint) {
        val browser = current.browser
        if (browser == null) {
            showMessage("This IDE runtime does not support the embedded browser (JCEF).", "Open Preview in Browser") {
                BrowserUtil.browse(endpoint.url)
            }
            return
        }
        val component = browser.component
        if (component.parent !== browserHost) {
            // The browser is shared: take it over from whichever editor showed it last.
            component.parent?.let { previous ->
                previous.remove(component)
                previous.revalidate()
                previous.repaint()
            }
            browserHost.removeAll()
            browserHost.add(component, BorderLayout.CENTER)
            browserHost.revalidate()
            browserHost.repaint()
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
        sourceEditor = editor
        val lines = DocumentLines(editor.document)
        // Focusing the source editor (e.g. between split windows) also brings the preview to its position.
        val focusListener = object : FocusAdapter() {
            override fun focusGained(event: FocusEvent) {
                if (session != null) scheduleSync(SYNC_DELAY_MS)
            }
        }
        sourceFocusListener = focusListener
        editor.contentComponent.addFocusListener(focusListener)
        editor.caretModel.addCaretListener(object : CaretListener {
            override fun caretPositionChanged(event: CaretEvent) {
                if (!TypstSettings.getInstance().state.scrollSyncMode.followsCursor) return
                val offset = editor.caretModel.offset
                val line = editor.document.getLineNumber(offset)
                requestScroll(ScrollTargets.forCaret(lines, line, offset - editor.document.getLineStartOffset(line)))
            }
        }, this)
        editor.scrollingModel.addVisibleAreaListener(VisibleAreaListener { event ->
            if (!TypstSettings.getInstance().state.scrollSyncMode.followsScrolling) return@VisibleAreaListener
            val old = event.oldRectangle
            val area = event.newRectangle
            if (old != null && old.y == area.y) return@VisibleAreaListener // only scrolled horizontally or resized
            val middle = editor.xyToLogicalPosition(Point(0, area.y + area.height / 2))
            requestScroll(ScrollTargets.forVisibleLine(lines, middle.line))
        }, this)
    }

    private fun requestScroll(candidates: List<SourcePosition>) {
        if (candidates.isEmpty() || disposed || session == null) return
        pendingScroll = candidates
        val delay = scrollThrottle.request() ?: return // a send is already scheduled and takes the latest position
        scrollAlarm.addRequest({
            scrollThrottle.sent()
            sendPendingScroll()
        }, delay)
    }

    private fun sendPendingScroll() {
        if (disposed || !root.isShowing) return
        session?.scrollTo(file.path, pendingScroll)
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
        sourceFocusListener?.let { sourceEditor?.contentComponent?.removeFocusListener(it) }
        sourceFocusListener = null
        sourceEditor = null
        detachSession()
    }

    private class DocumentLines(private val document: Document) : LineSource {
        override val lineCount: Int get() = document.lineCount

        override fun lineText(line: Int): String =
            document.getText(com.intellij.openapi.util.TextRange(document.getLineStartOffset(line), document.getLineEndOffset(line)))
    }

    private companion object {
        // At most one scroll sync per interval, also while scrolling continues (see ScrollThrottle).
        const val SCROLL_INTERVAL_MS = 20L
        const val SYNC_DELAY_MS = 200
        const val FRESH_START_SYNC_DELAY_MS = 1500
        const val MESSAGE_CARD = "message"
        const val BROWSER_CARD = "browser"
    }
}
