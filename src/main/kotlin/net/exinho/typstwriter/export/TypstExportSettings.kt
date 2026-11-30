package net.exinho.typstwriter.export

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.StoragePathMacros
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project

/** The last export choices of a project. Personal, so stored in the workspace file. */
@Service(Service.Level.PROJECT)
@State(name = "TypstwriterExportSettings", storages = [Storage(StoragePathMacros.WORKSPACE_FILE)])
class TypstExportSettings : PersistentStateComponent<TypstExportSettings.SettingsState> {
    class SettingsState {
        var format: ExportFormat = ExportFormat.PDF
        var pages: String = ""
        var ppi: Int = TypstExportCommand.DEFAULT_PPI
        /** Standard chosen for this project; `null` follows the default from the IDE settings. */
        var pdfStandard: PdfStandard? = null
        var openAfterExport: Boolean = true

        /** Input file of the last export and the output chosen for it. */
        var lastInput: String = ""
        var lastOutput: String = ""
    }

    private var state = SettingsState()

    override fun getState(): SettingsState = state

    override fun loadState(state: SettingsState) {
        this.state = state
    }

    companion object {
        fun getInstance(project: Project): TypstExportSettings = project.service()
    }
}
