package net.exinho.typstwriter.export

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import net.exinho.typstwriter.lang.TypstFileType
import net.exinho.typstwriter.project.TypstProjectSettings

/** Opens the export dialog for the project's main file and/or the Typst file in context. */
class ExportDocumentAction : AnAction(AllIcons.ToolbarDecorator.Export), DumbAware {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.putClientProperty(ActionUtil.SHOW_TEXT_IN_TOOLBAR, true)
        val project = e.project
        // In context menus only offer the export on Typst files, not on every file of the project.
        val contextFile = e.getData(CommonDataKeys.VIRTUAL_FILE)
        if (project == null || (e.isFromContextMenu && (contextFile == null || !ExportTargets.isExportable(contextFile)))) {
            e.presentation.isEnabledAndVisible = false
            return
        }
        e.presentation.isEnabledAndVisible = ExportTargets.documents(project, e).isNotEmpty()
        if (e.isFromActionToolbar) e.presentation.text = "Export…"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val documents = ExportTargets.documents(project, e)
        if (documents.isEmpty()) return
        val dialog = TypstExportDialog(project, documents.map { it.toNioPath() })
        if (!dialog.showAndGet()) return
        TypstExporter.export(project, dialog.selectedDocument, dialog.options(), dialog.openAfterExport)
    }
}

/** Which Typst files an export action applies to. */
internal object ExportTargets {
    /**
     * The main file first (it is what the preview renders and usually the only file that compiles
     * on its own), then the file the action was invoked on, or else the selected editor's file.
     */
    fun documents(project: Project, e: AnActionEvent): List<VirtualFile> {
        val contextFile = e.getData(CommonDataKeys.VIRTUAL_FILE)
            ?: FileEditorManager.getInstance(project).selectedFiles.firstOrNull()
        val main = TypstProjectSettings.getInstance(project).mainFile()
        return listOfNotNull(main, contextFile)
            .filter { isExportable(it) }
            .distinct()
    }

    fun isExportable(file: VirtualFile): Boolean =
        file.isValid && !file.isDirectory && file.isInLocalFileSystem && file.fileType == TypstFileType.INSTANCE
}
