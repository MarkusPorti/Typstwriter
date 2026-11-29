package net.exinho.typstwriter.preview

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import net.exinho.typstwriter.project.TypstProjectSettings

/** Decides which Typst file is compiled to render the preview of an opened file. */
object PreviewTargets {
    /** The project's main file if one is set, otherwise the opened file itself. */
    fun resolve(project: Project, openedFile: VirtualFile): VirtualFile =
        TypstProjectSettings.getInstance(project).mainFile()?.takeIf { it.isInLocalFileSystem } ?: openedFile
}
