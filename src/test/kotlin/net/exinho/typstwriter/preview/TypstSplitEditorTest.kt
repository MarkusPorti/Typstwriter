package net.exinho.typstwriter.preview

import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.fileEditor.FileEditorProvider
import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import net.exinho.typstwriter.settings.TypstSettings

class TypstSplitEditorTest : BasePlatformTestCase() {
    private var originalPath = ""

    override fun setUp() {
        super.setUp()
        // Make sure no real Tinymist process is started by this test.
        originalPath = TypstSettings.getInstance().state.customTinymistPath
        TypstSettings.getInstance().state.customTinymistPath = "/nonexistent/tinymist"
    }

    override fun tearDown() {
        try {
            TypstSettings.getInstance().state.customTinymistPath = originalPath
        } finally {
            super.tearDown()
        }
    }

    fun `test provider is registered`() {
        val providers = ExtensionPointName<FileEditorProvider>("com.intellij.fileEditorProvider").extensionList
        assertTrue(providers.any { it is TypstFileEditorProvider })
    }

    fun `test provider accepts only typst files`() {
        val provider = TypstFileEditorProvider()
        assertTrue(provider.accept(project, myFixture.configureByText("main.typ", "= Hello").virtualFile))
        assertFalse(provider.accept(project, myFixture.configureByText("notes.txt", "hello").virtualFile))
    }

    fun `test provider creates a split editor without starting the preview`() {
        val file = myFixture.configureByText("main.typ", "= Hello").virtualFile
        val editor = TypstFileEditorProvider().createEditor(project, file)
        try {
            assertTrue(editor is TypstSplitEditor)
            assertNotNull(editor.component) // like the UI, create the component before disposing
            assertEquals(file, (editor as TypstSplitEditor).preview.file)
        } finally {
            Disposer.dispose(editor)
        }
    }

    fun `test toolbar offers the export actions`() {
        val file = myFixture.configureByText("main.typ", "= Hello").virtualFile
        val editor = TypstFileEditorProvider().createEditor(project, file) as TypstSplitEditor
        try {
            assertNotNull(editor.component) // like the UI, create the component before disposing
            val group = editor.createRightToolbarActionGroup() as com.intellij.openapi.actionSystem.DefaultActionGroup
            val ids = group.getChildActionsOrStubs().map { com.intellij.openapi.actionSystem.ActionManager.getInstance().getId(it) }
            assertEquals(listOf("Typstwriter.ExportPdf", "Typstwriter.Export"), ids)
        } finally {
            Disposer.dispose(editor)
        }
    }
}
