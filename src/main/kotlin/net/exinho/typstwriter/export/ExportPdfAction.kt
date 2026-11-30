package net.exinho.typstwriter.export

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.project.DumbAware
import net.exinho.typstwriter.settings.TypstSettings

/**
 * Exports the document straight to a PDF next to it, without asking: all pages, with the default
 * PDF standard from the IDE settings. The document is the one the preview renders: the main file if set.
 */
class ExportPdfAction : AnAction(AllIcons.Actions.Download), DumbAware {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.putClientProperty(ActionUtil.SHOW_TEXT_IN_TOOLBAR, true)
        val project = e.project
        val document = project?.let { ExportTargets.documents(it, e).firstOrNull() }
        e.presentation.isEnabledAndVisible = document != null
        if (document == null) return
        val output = TypstExportCommand.defaultOutput(document.toNioPath(), ExportFormat.PDF)
        e.presentation.text = if (e.isFromActionToolbar) "PDF" else "Export Typst Document to PDF"
        e.presentation.description = "Export ${document.name} to ${output.fileName} (all pages, ${TypstSettings.getInstance().state.defaultPdfStandard.label})"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val document = ExportTargets.documents(project, e).firstOrNull()?.toNioPath() ?: return
        val options = ExportOptions(
            format = ExportFormat.PDF,
            pages = "",
            ppi = TypstExportCommand.DEFAULT_PPI,
            pdfStandard = TypstSettings.getInstance().state.defaultPdfStandard,
            output = TypstExportCommand.defaultOutput(document, ExportFormat.PDF),
        )
        TypstExporter.export(project, document, options, openAfterExport = false)
    }
}
