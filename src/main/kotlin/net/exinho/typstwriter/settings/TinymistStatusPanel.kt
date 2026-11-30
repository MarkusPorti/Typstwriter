package net.exinho.typstwriter.settings

import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.util.text.StringUtil
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import net.exinho.typstwriter.tinymist.TinymistSetup
import net.exinho.typstwriter.tinymist.TinymistUpdateChecker
import net.exinho.typstwriter.tinymist.TinymistVersion
import java.awt.FlowLayout
import java.awt.datatransfer.StringSelection
import javax.swing.JPanel

/**
 * Shows checks for updates and downloads right in the settings dialog. Notifications and the
 * results of background tasks would only appear after the modal dialog is closed.
 */
class TinymistStatusPanel(private val onInstalled: () -> Unit) : JPanel(FlowLayout(FlowLayout.LEFT, JBUI.scale(8), 0)) {
    private val label = JBLabel()
    private val updateLink = ActionLink("Update") { pendingInstall?.let(::install) }
    private val copyLink = ActionLink("Copy command") { pendingCommand?.let { CopyPasteManager.getInstance().setContents(StringSelection(it)) } }
    private var pendingInstall: TinymistVersion? = null
    private var pendingCommand: String? = null
    private var busy = false

    init {
        isOpaque = false
        add(label)
        add(updateLink)
        add(copyLink)
        show("")
    }

    fun check() {
        if (busy) return
        busy = true
        show("Checking for Tinymist updates…")
        TinymistUpdateChecker.checkNow(modality()) { result ->
            busy = false
            when (result) {
                is TinymistUpdateChecker.Result.UpToDate -> show("Tinymist ${result.version} is the latest release.")
                is TinymistUpdateChecker.Result.Failed -> show("Could not check for updates: ${result.message}", error = true)
                is TinymistUpdateChecker.Result.Available if result.location == null ->
                    show("No Tinymist found. Tinymist ${result.release.version} can be downloaded.", install = result.release.version, installText = "Download")
                is TinymistUpdateChecker.Result.Available -> {
                    val installed = result.installed?.let { " (you use $it)" } ?: ""
                    val hint = result.hint
                    val text = buildString {
                        append("Tinymist ${result.release.version} is available$installed.")
                        if (hint != null) append(" ").append(hint.text)
                        hint?.command?.let { append(" <code>").append(StringUtil.escapeXmlEntities(it)).append("</code>") }
                    }
                    show(
                        text,
                        install = result.release.version.takeIf { result.canInstall },
                        command = hint?.command,
                        installText = if (hint != null) "Use Typstwriter's copy" else "Update",
                    )
                }
            }
        }
    }

    fun install(version: TinymistVersion) {
        if (busy) return
        busy = true
        show("Downloading Tinymist $version…")
        TinymistSetup.install(version, modality()) { error ->
            busy = false
            if (error == null) {
                show("Tinymist $version is installed and in use.")
                onInstalled()
            } else {
                show("Could not install Tinymist $version: ${error.message ?: error.javaClass.simpleName}", error = true)
            }
        }
    }

    private fun show(
        text: String,
        error: Boolean = false,
        install: TinymistVersion? = null,
        command: String? = null,
        installText: String = "Update",
    ) {
        label.text = if (text.isEmpty()) "" else "<html>$text</html>"
        label.foreground = if (error) UIUtil.getErrorForeground() else UIUtil.getLabelForeground()
        pendingInstall = install
        pendingCommand = command
        updateLink.text = installText
        updateLink.isVisible = install != null
        copyLink.isVisible = command != null
        revalidate()
        repaint()
    }

    private fun modality(): ModalityState = ModalityState.stateForComponent(this)
}
