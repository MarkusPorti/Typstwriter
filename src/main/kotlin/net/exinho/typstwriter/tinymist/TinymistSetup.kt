package net.exinho.typstwriter.tinymist

import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.components.service
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import net.exinho.typstwriter.lsp.TypstLsp
import net.exinho.typstwriter.settings.TypstSettingsConfigurable
import java.util.concurrent.atomic.AtomicBoolean

/** User-facing flows around getting a working Tinymist: download, notifications, server restarts. */
object TinymistSetup {
    private const val NOTIFICATION_GROUP = "Typstwriter"
    private val missingNotificationShown = AtomicBoolean(false)

    /** Shows the "Tinymist not found" balloon, at most once per IDE session. */
    fun notifyMissing(project: Project) {
        if (!missingNotificationShown.compareAndSet(false, true)) return
        val notification = NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(
                "Tinymist not found",
                "Typstwriter needs the Tinymist language server for completion and diagnostics. " +
                    "You can download version ${TinymistPlatform.VERSION} automatically or choose your own executable.",
                NotificationType.WARNING,
            )
        notification.addAction(NotificationAction.createSimpleExpiring("Download Tinymist") { downloadAndRestart(project) })
        notification.addAction(NotificationAction.createSimple("Choose executable…") {
            ShowSettingsUtil.getInstance().showSettingsDialog(project, TypstSettingsConfigurable::class.java)
        })
        notification.notify(project)
    }

    /**
     * Downloads a Tinymist release (by default the tested one) in the background, then restarts the
     * language servers so they use it.
     */
    fun downloadAndRestart(project: Project?, version: TinymistVersion = TinymistPlatform.TESTED_VERSION) {
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Downloading Tinymist $version", true) {
            override fun run(indicator: ProgressIndicator) {
                service<TinymistInstaller>().install(indicator, version)
            }

            override fun onSuccess() {
                notify("Tinymist installed", "Tinymist $version is ready.", NotificationType.INFORMATION, project)
                restartServers()
            }

            override fun onThrowable(error: Throwable) {
                notify("Could not install Tinymist", error.message ?: error.javaClass.simpleName, NotificationType.ERROR, project)
            }
        })
    }

    /**
     * Downloads a Tinymist release without a progress task and reports to [onDone] (with the error,
     * or `null` on success) on the EDT in [modality]; for the settings dialog, where background task
     * results and notifications would only show after the dialog is closed.
     */
    fun install(version: TinymistVersion, modality: ModalityState, onDone: (Throwable?) -> Unit) {
        ApplicationManager.getApplication().executeOnPooledThread {
            val error = runCatching { service<TinymistInstaller>().install(EmptyProgressIndicator(modality), version) }.exceptionOrNull()
            ApplicationManager.getApplication().invokeLater({
                if (error == null) restartServers()
                onDone(error)
            }, modality)
        }
    }

    /** Restarts the Typst language server in all open projects, e.g. after the executable changed. */
    fun restartServers() {
        for (project in ProjectManager.getInstance().openProjects) {
            if (!project.isDisposed) {
                TypstLsp.restart(project)
            }
        }
    }

    private fun notify(title: String, content: String, type: NotificationType, project: Project?) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(title, content, type)
            .notify(project)
    }
}
