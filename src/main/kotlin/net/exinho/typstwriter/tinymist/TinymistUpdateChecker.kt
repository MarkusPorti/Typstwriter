package net.exinho.typstwriter.tinymist

import com.intellij.ide.BrowserUtil
import com.intellij.notification.Notification
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import com.intellij.openapi.util.text.StringUtil
import net.exinho.typstwriter.settings.TypstSettings
import net.exinho.typstwriter.settings.TypstSettingsConfigurable
import java.awt.datatransfer.StringSelection
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Looks for newer Tinymist releases than the Tinymist in use. Typstwriter's own copy can be updated
 * directly; for a Tinymist installed on the system (custom path or `PATH`) the user gets a hint how
 * to update it, since that is up to the package manager it came from.
 */
object TinymistUpdateChecker {
    private const val NOTIFICATION_GROUP = "Typstwriter"
    private val LOG = logger<TinymistUpdateChecker>()
    private val running = AtomicBoolean(false)

    /** Outcome of a check. */
    sealed interface Result {
        /** Nothing to offer: [version] is in use (or, if unknown, the latest release). */
        data class UpToDate(val version: TinymistVersion) : Result

        /** [release] is newer than [installed]. For a Tinymist installed on the system, [hint] says how to update it. */
        data class Available(
            val release: TinymistRelease,
            val installed: TinymistVersion?,
            val location: TinymistLocation?,
            val hint: UpdateHint?,
        ) : Result {
            /** Typstwriter can install the release itself: its own copy, none at all, or Tinymist from the PATH (which its copy overrides). */
            val canInstall: Boolean get() = location?.source != TinymistSource.CUSTOM
        }

        data class Failed(val message: String) : Result
    }

    /** Checks in the background if enabled and the last check is a day ago; offers an update as a notification. */
    fun checkIfDue(project: Project) {
        val settings = TypstSettings.getInstance().state
        if (!settings.checkTinymistUpdates) return
        if (!TinymistUpdatePolicy.isCheckDue(settings.lastTinymistUpdateCheck, System.currentTimeMillis())) return
        if (!running.compareAndSet(false, true)) return
        ApplicationManager.getApplication().executeOnPooledThread {
            try {
                val result = runCheck(explicit = false)
                if (result is Result.Available) notifyAvailable(project, result)
            } finally {
                running.set(false)
            }
        }
    }

    /**
     * An explicit check (the settings' *Check Now*): reports every outcome to [onResult], on the
     * EDT in [modality], so it also arrives while a modal dialog is open. Ignored versions are offered too.
     */
    fun checkNow(modality: ModalityState, onResult: (Result) -> Unit) {
        ApplicationManager.getApplication().executeOnPooledThread {
            val result = runCheck(explicit = true)
            ApplicationManager.getApplication().invokeLater({ onResult(result) }, modality)
        }
    }

    /** Blocking; call from a background thread. */
    private fun runCheck(explicit: Boolean): Result {
        return try {
            val release = TinymistReleases.fetchLatest()
            val settings = TypstSettings.getInstance().state
            settings.lastTinymistUpdateCheck = System.currentTimeMillis()
            val location = TinymistLocator.locate()
            val installed = location?.version ?: location?.let { SystemTinymist.readVersion(it.executable) }
            val ignored = TinymistVersion.parse(settings.ignoredTinymistVersion)
            if (TinymistUpdatePolicy.shouldOffer(installed, release.version, ignored, explicit)) {
                val hint = location?.takeIf { it.source != TinymistSource.MANAGED }?.let {
                    val realPath = runCatching { it.executable.toRealPath().toString() }.getOrDefault(it.executable.toString())
                    SystemTinymist.updateHint(realPath, SystemInfo.isWindows)
                }
                Result.Available(release, installed, location, hint)
            } else {
                Result.UpToDate(installed ?: release.version)
            }
        } catch (e: Exception) {
            LOG.info("Could not check for Tinymist updates", e)
            Result.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun notifyAvailable(project: Project?, result: Result.Available) {
        val location = result.location
        when (location?.source) {
            TinymistSource.CUSTOM, TinymistSource.PATH -> offerSystemUpdate(project, result.release, result.installed, location)
            else -> offer(project, result.release, result.installed)
        }
    }

    /** Typstwriter's own copy (or none at all): offer to download the new release. */
    private fun offer(project: Project?, release: TinymistRelease, installed: TinymistVersion?) {
        val current = if (installed != null) "You use $installed." else ""
        val notification = NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification("Tinymist ${release.version} is available", "$current${testedNote(release)}".trim(), NotificationType.INFORMATION)
        notification.addAction(NotificationAction.createSimpleExpiring("Update") {
            TinymistSetup.downloadAndRestart(project, release.version)
        })
        addCommonActions(notification, release)
        notification.notify(project)
    }

    /**
     * A Tinymist installed on the system: say how to update it. Typstwriter does not touch it (that
     * would often need admin rights and bypass the package manager it came from).
     */
    private fun offerSystemUpdate(project: Project?, release: TinymistRelease, installed: TinymistVersion?, location: TinymistLocation) {
        val realPath = runCatching { location.executable.toRealPath().toString() }.getOrDefault(location.executable.toString())
        val hint = SystemTinymist.updateHint(realPath, SystemInfo.isWindows)
        val content = buildString {
            append("The Tinymist on your system")
            if (installed != null) append(" is $installed")
            append(" (").append(StringUtil.escapeXmlEntities(location.executable.toString())).append("). ")
            append(StringUtil.escapeXmlEntities(hint.text))
            hint.command?.let { append("<br><code>").append(StringUtil.escapeXmlEntities(it)).append("</code>") }
            append(testedNote(release))
        }
        val notification = NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification("Tinymist ${release.version} is available", content, NotificationType.INFORMATION)
        hint.command?.let { command ->
            notification.addAction(NotificationAction.createSimple("Copy command") {
                CopyPasteManager.getInstance().setContents(StringSelection(command))
            })
        }
        if (location.source == TinymistSource.PATH) {
            // A copy downloaded by Typstwriter takes precedence over the PATH.
            notification.addAction(NotificationAction.createSimpleExpiring("Use Typstwriter's copy") {
                TinymistSetup.downloadAndRestart(project, release.version)
            })
        } else {
            notification.addAction(NotificationAction.createSimple("Settings") {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, TypstSettingsConfigurable::class.java)
            })
        }
        addCommonActions(notification, release)
        notification.notify(project)
    }

    private fun testedNote(release: TinymistRelease): String {
        val tested = TinymistPlatform.TESTED_VERSION
        return if (release.version > tested) {
            " Typstwriter is tested with $tested; newer versions usually work."
        } else {
            ""
        }
    }

    private fun addCommonActions(notification: Notification, release: TinymistRelease) {
        notification.addAction(NotificationAction.createSimple("Release notes") { BrowserUtil.browse(release.notesUrl) })
        notification.addAction(NotificationAction.createSimpleExpiring("Ignore this version") {
            TypstSettings.getInstance().state.ignoredTinymistVersion = release.version.toString()
        })
    }

}
