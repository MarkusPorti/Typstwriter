package net.exinho.typstwriter.project

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.messages.Topic
import java.nio.file.Path
import java.nio.file.Paths

/** Notified after the main file of a project was set or cleared. */
fun interface TypstMainFileListener {
    fun mainFileChanged()

    companion object {
        @JvmField
        val TOPIC: Topic<TypstMainFileListener> = Topic.create("Typst main file changed", TypstMainFileListener::class.java)
    }
}

/** Per-project settings, stored in `.idea/typstwriter.xml`. */
@Service(Service.Level.PROJECT)
@State(name = "TypstwriterProjectSettings", storages = [Storage("typstwriter.xml")])
class TypstProjectSettings(private val project: Project) : PersistentStateComponent<TypstProjectSettings.SettingsState> {
    class SettingsState {
        /** Main file as written by [MainFilePaths.encode]; empty if none is configured. */
        var mainFile: String = ""
    }

    private var state = SettingsState()

    override fun getState(): SettingsState = state

    override fun loadState(state: SettingsState) {
        this.state = state
    }

    private val projectBase: Path? get() = project.basePath?.let { Paths.get(it) }

    /** The configured main file, or `null` if none is set or it does not exist anymore. */
    fun mainFile(): VirtualFile? {
        val path = MainFilePaths.decode(projectBase, state.mainFile) ?: return null
        return LocalFileSystem.getInstance().findFileByNioFile(path)?.takeIf { it.isValid && !it.isDirectory }
    }

    fun isMainFile(file: VirtualFile): Boolean = mainFile() == file

    /** Sets (or, with `null`, clears) the main file and notifies listeners. */
    fun setMainFile(file: VirtualFile?) {
        val encoded = file?.let { MainFilePaths.encode(projectBase, Paths.get(it.path)) } ?: ""
        if (encoded == state.mainFile) return
        state.mainFile = encoded
        project.messageBus.syncPublisher(TypstMainFileListener.TOPIC).mainFileChanged()
    }

    companion object {
        fun getInstance(project: Project): TypstProjectSettings = project.service()
    }
}
