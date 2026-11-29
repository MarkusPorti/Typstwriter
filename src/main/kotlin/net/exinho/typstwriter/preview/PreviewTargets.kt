package net.exinho.typstwriter.preview

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile

/** Decides which Typst file is compiled to render the preview of an opened file. */
object PreviewTargets {
    /** For now the opened file itself; a per-project main file setting will plug in here. */
    @Suppress("UNUSED_PARAMETER")
    fun resolve(project: Project, openedFile: VirtualFile): VirtualFile = openedFile
}
