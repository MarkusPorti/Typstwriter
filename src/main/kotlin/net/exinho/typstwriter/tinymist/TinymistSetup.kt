package net.exinho.typstwriter.tinymist

import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.components.service
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.platform.lsp.api.LspServerManager
import net.exinho.typstwriter.lsp.TypstLspServerSupportProvider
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

    /** Downloads the pinned Tinymist release in the background, then restarts the language servers. */
    fun downloadAndRestart(project: Project?) {
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Downloading Tinymist", true) {
            override fun run(indicator: ProgressIndicator) {
                service<TinymistInstaller>().install(indicator)
            }

            override fun onSuccess() {
                notify("Tinymist installed", "Tinymist ${TinymistPlatform.VERSION} is ready.", NotificationType.INFORMATION, project)
                restartServers()
            }

            override fun onThrowable(error: Throwable) {
                notify("Could not install Tinymist", error.message ?: error.javaClass.simpleName, NotificationType.ERROR, project)
            }
        })
    }

    /** Restarts the Typst language server in all open projects, e.g. after the executable changed. */
    fun restartServers() {
        for (project in ProjectManager.getInstance().openProjects) {
            if (!project.isDisposed) {
                LspServerManager.getInstance(project).stopAndRestartIfNeeded(TypstLspServerSupportProvider::class.java)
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
