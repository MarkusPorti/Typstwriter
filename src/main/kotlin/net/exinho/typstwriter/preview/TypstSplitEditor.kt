package net.exinho.typstwriter.preview

import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.fileEditor.TextEditorWithPreview

/** Source editor and rendered preview side by side, switchable like the Markdown editor. */
class TypstSplitEditor(editor: TextEditor, val preview: TypstPreviewEditor) :
    TextEditorWithPreview(editor, preview, "Typst Editor", Layout.SHOW_EDITOR_AND_PREVIEW) {

    init {
        preview.bindSourceEditor(editor.editor)
    }
}
