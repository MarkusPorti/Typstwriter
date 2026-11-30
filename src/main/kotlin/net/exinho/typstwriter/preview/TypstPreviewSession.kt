package net.exinho.typstwriter.preview

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspServer
import com.intellij.ide.ui.LafManagerListener
import com.intellij.openapi.editor.colors.EditorColorsListener
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.ui.JBColor
import com.intellij.ui.jcef.JBCefApp
import com.intellij.ui.jcef.JBCefBrowser
import com.intellij.ui.jcef.JBCefBrowserBuilder
import com.intellij.ui.jcef.JBCefScrollbarsHelper
import net.exinho.typstwriter.lsp.TypstLsp
import net.exinho.typstwriter.settings.TypstSettings
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.handler.CefLoadHandlerAdapter
import net.exinho.typstwriter.tinymist.TinymistLocator
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import javax.swing.Timer

/**
 * One running Tinymist preview of one Typst document, shared by all editors that show it.
 *
 * Sharing is what makes switching between the chapters of a multi-file project instant: the preview
 * task and the embedded browser live here, and an editor only hosts the browser while it is visible.
 * All members must be used on the EDT unless stated otherwise.
 */
class TypstPreviewSession(private val project: Project, val target: VirtualFile) : Disposable {
    sealed interface State {
        data object WaitingForServer : State
        data object MissingTinymist : State
        data object Starting : State
        data class Running(val endpoint: PreviewEndpoint) : State
        data class Failed(val message: String) : State
    }

    var state: State = State.WaitingForServer
        private set

    /** The embedded browser showing the preview; `null` until the preview runs or if JCEF is unsupported. */
    var browser: JBCefBrowser? = null
        private set

    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private var timer: Timer? = null
    private var taskId = ""
    private var previewServer: LspServer? = null
    private var failedServer: LspServer? = null
    private var starting = false
    private var disposed = false
    private var lastScroll: Pair<String, SourcePosition>? = null
    // Options the running preview task was started with (Tinymist only takes them as start arguments).
    private var runningOptions = PreviewOptions(dark = false, partialRendering = false)
    private val runningDark: Boolean get() = runningOptions.dark

    init {
        val connection = ApplicationManager.getApplication().messageBus.connect(this)
        connection.subscribe(LafManagerListener.TOPIC, LafManagerListener { applyOptions() })
        connection.subscribe(EditorColorsManager.TOPIC, EditorColorsListener { applyPageStyle() })
    }

    /** Calls [listener] whenever [state] changes, until [parent] is disposed. */
    fun addListener(parent: Disposable, listener: () -> Unit) {
        listeners += listener
        if (timer == null) startPolling()
        Disposer.register(parent) {
            listeners -= listener
            if (listeners.isEmpty()) stopPolling()
        }
        refresh()
    }

    /**
     * Adopts the preview options from the settings and the IDE theme: a changed start option (light
     * or dark, partial rendering) restarts the preview task, otherwise only the page style is updated.
     */
    fun applyOptions() {
        if (disposed) return
        val server = previewServer
        if (server != null && state is State.Running && wantedOptions() != runningOptions) {
            val id = taskId
            previewServer = null
            lastScroll = null
            ApplicationManager.getApplication().executeOnPooledThread {
                runCatching { TinymistPreviewCommands.kill(server, id) }
            }
            refresh()
        } else {
            applyPageStyle()
        }
    }

    /** Forgets a failure and tries to start the preview again. */
    fun retry() {
        failedServer = null
        refresh()
    }

    /**
     * Scrolls the preview to the first of [candidates] that exists in the rendered document (see
     * [ScrollTargets]), if the preview is running. Repeating the previous request is skipped unless
     * [force] is set, which is needed when the preview may have moved elsewhere in between.
     */
    fun scrollTo(path: String, candidates: List<SourcePosition>, force: Boolean = false) {
        val preferred = candidates.firstOrNull() ?: return
        val server = previewServer ?: return
        if (state !is State.Running) return
        val request = path to preferred
        if (!force && request == lastScroll) return
        lastScroll = request
        val id = taskId
        ApplicationManager.getApplication().executeOnPooledThread {
            // Positions that do not exist in the document are ignored by Tinymist, so sending the
            // least preferred first leaves the preview at the most preferred one that does exist.
            for (position in candidates.asReversed()) {
                TinymistPreviewCommands.scroll(server, id, path, position.line, position.character)
            }
        }
    }

    // The language server API offers no stable event for "server (re)started" that plugins may use,
    // so the session polls the cheap in-memory server state while an editor is showing it.
    private fun startPolling() {
        timer = Timer(POLL_INTERVAL_MS) { refresh() }.apply { start() }
    }

    private fun stopPolling() {
        timer?.stop()
        timer = null
    }

    private fun refresh() {
        if (disposed || starting) return
        val server = TypstLsp.runningServer(project)
        when {
            server == null -> {
                previewServer = null
                lastScroll = null
                update(if (TinymistLocator.locate() == null) State.MissingTinymist else State.WaitingForServer)
            }
            server === previewServer -> Unit
            server === failedServer -> Unit
            else -> start(server)
        }
    }

    private fun start(server: LspServer) {
        starting = true
        update(State.Starting)
        val id = "typstwriter-" + UUID.randomUUID()
        taskId = id
        val options = wantedOptions()
        ApplicationManager.getApplication().executeOnPooledThread {
            val result = runCatching { TinymistPreviewCommands.start(server, id, target.path, options) }
            ApplicationManager.getApplication().invokeLater {
                starting = false
                if (disposed) {
                    result.onSuccess { TinymistPreviewCommands.kill(server, id) }
                    return@invokeLater
                }
                result.onSuccess { endpoint ->
                    previewServer = server
                    runningOptions = options
                    failedServer = null
                    lastScroll = null
                    showInBrowser(endpoint)
                    update(State.Running(endpoint))
                }.onFailure { error ->
                    LOG.warn("Could not start the preview of ${target.path}", error)
                    failedServer = server
                    update(State.Failed(error.message ?: error.javaClass.simpleName))
                }
            }
        }
    }

    private fun showInBrowser(endpoint: PreviewEndpoint) {
        if (!JBCefApp.isSupported()) return
        val existing = browser
        if (existing != null) {
            existing.loadURL(endpoint.url)
        } else {
            // CEF delivers at most 30 frames per second from an off-screen browser by default,
            // which makes scrolling the preview visibly choppy.
            browser = JBCefBrowserBuilder().setUrl(endpoint.url).setWindowlessFramerate(FRAME_RATE).build().also { created ->
                Disposer.register(this, created)
                created.jbCefClient.addLoadHandler(object : CefLoadHandlerAdapter() {
                    override fun onLoadEnd(cefBrowser: CefBrowser, frame: CefFrame, httpStatusCode: Int) {
                        if (frame.isMain) ApplicationManager.getApplication().invokeLater { applyPageStyle() }
                    }
                }, created.cefBrowser)
            }
        }
        browser?.component?.background = PreviewColors.background(runningDark)
    }

    private fun wantedOptions(): PreviewOptions {
        val settings = TypstSettings.getInstance().state
        return PreviewOptions(
            dark = settings.previewTheme.isDark(!JBColor.isBright()),
            partialRendering = settings.partialRendering,
        )
    }

    /**
     * Makes Tinymist's page fit into the IDE: it takes the color around the pages from a VS Code
     * variable and otherwise uses a fixed gray, and it shows the browser's default scrollbars.
     */
    private fun applyPageStyle() {
        val current = browser ?: return
        if (disposed || state !is State.Running) return
        val color = PreviewColors.background(runningDark)
        current.component.background = color
        val script = PreviewColors.pageStyleScript(color, runningDark, JBCefScrollbarsHelper.buildScrollbarsStyle())
        current.cefBrowser.executeJavaScript(script, current.cefBrowser.url, 0)
        current.cefBrowser.executeJavaScript(PreviewColors.followPatchScript, current.cefBrowser.url, 0)
    }

    private fun update(newState: State) {
        if (newState == state) return
        state = newState
        listeners.forEach { it() }
    }

    override fun dispose() {
        disposed = true
        stopPolling()
        listeners.clear()
        val server = previewServer
        val id = taskId
        previewServer = null
        if (server != null) {
            ApplicationManager.getApplication().executeOnPooledThread {
                runCatching { TinymistPreviewCommands.kill(server, id) }
            }
        }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 250
        const val FRAME_RATE = 60
        val LOG = logger<TypstPreviewSession>()
    }
}
