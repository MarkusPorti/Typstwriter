package net.exinho.typstwriter.preview

import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.components.serviceIfCreated
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.Alarm

/**
 * Keeps one [TypstPreviewSession] per previewed document and hands it out to the editors showing it.
 *
 * A session without editors is kept alive for a grace period, so closing one chapter and opening
 * another does not shut the preview down and render it again from scratch. EDT only.
 */
@Service(Service.Level.PROJECT)
class TypstPreviewService(private val project: Project) : Disposable {
    private class Entry(val session: TypstPreviewSession) {
        var references = 0
        lateinit var idleDispose: Runnable
    }

    private val entries = HashMap<String, Entry>()
    private val alarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, this)

    /** Returns the shared session for [target]; every call must be paired with [release]. */
    fun acquire(target: VirtualFile): TypstPreviewSession {
        val entry = entries.getOrPut(target.url) {
            Entry(TypstPreviewSession(project, target)).also { created ->
                created.idleDispose = Runnable {
                    if (created.references == 0 && entries.remove(target.url) === created) {
                        Disposer.dispose(created.session)
                    }
                }
            }
        }
        entry.references++
        alarm.cancelRequest(entry.idleDispose)
        return entry.session
    }

    fun release(session: TypstPreviewSession) {
        val entry = entries[session.target.url] ?: return
        if (entry.session !== session || entry.references == 0) return
        entry.references--
        if (entry.references == 0) alarm.addRequest(entry.idleDispose, IDLE_GRACE_MS)
    }

    /** Lets every session adopt the current preview options (restarting those whose start options changed). */
    fun applyOptions() {
        entries.values.forEach { it.session.applyOptions() }
    }

    override fun dispose() {
        entries.values.forEach { Disposer.dispose(it.session) }
        entries.clear()
    }

    companion object {
        const val IDLE_GRACE_MS = 60_000

        fun getInstance(project: Project): TypstPreviewService = project.service()

        /** [applyOptions] in all open projects that have previews. EDT only. */
        fun applyOptionsEverywhere() {
            for (project in ProjectManager.getInstance().openProjects) {
                if (!project.isDisposed) project.serviceIfCreated<TypstPreviewService>()?.applyOptions()
            }
        }
    }
}
