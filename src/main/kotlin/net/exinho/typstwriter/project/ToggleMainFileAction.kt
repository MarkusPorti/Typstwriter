package net.exinho.typstwriter.project

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.project.DumbAware
import net.exinho.typstwriter.lang.TypstFileType

/** Context-menu action that marks the selected Typst file as the project's main file, or unmarks it. */
class ToggleMainFileAction : AnAction(), DumbAware {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val project = e.project
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        val applicable = project != null && file != null && !file.isDirectory && file.isInLocalFileSystem &&
            file.fileType == TypstFileType.INSTANCE
        e.presentation.isEnabledAndVisible = applicable
        if (applicable) {
            val isMain = TypstProjectSettings.getInstance(project!!).isMainFile(file!!)
            e.presentation.text = if (isMain) "Unset as Typst Main File" else "Set as Typst Main File"
        }
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return
        val settings = TypstProjectSettings.getInstance(project)
        settings.setMainFile(if (settings.isMainFile(file)) null else file)
    }
}
