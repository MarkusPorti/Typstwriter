package net.exinho.typstwriter.preview

import com.intellij.openapi.actionSystem.ActionGroup
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.fileEditor.TextEditorWithPreview

/** Source editor and rendered preview side by side, switchable like the Markdown editor. */
class TypstSplitEditor(editor: TextEditor, val preview: TypstPreviewEditor) :
    TextEditorWithPreview(editor, preview, "Typst Editor", Layout.SHOW_EDITOR_AND_PREVIEW) {

    init {
        preview.bindSourceEditor(editor.editor)
    }

    /**
     * Our actions (PDF, Export…) next to the layout switches. With the new UI they appear in the
     * floating toolbar in the top right corner of the editor, otherwise in the toolbar above it.
     */
    public override fun createRightToolbarActionGroup(): ActionGroup? =
        ActionManager.getInstance().getAction(TOOLBAR_GROUP_ID) as? ActionGroup

    companion object {
        /** Action group with the editor toolbar actions, defined in plugin.xml. */
        const val TOOLBAR_GROUP_ID = "Typstwriter.EditorToolbar"
    }
}
