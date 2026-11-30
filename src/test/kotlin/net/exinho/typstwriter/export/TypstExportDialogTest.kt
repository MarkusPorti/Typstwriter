package net.exinho.typstwriter.export

import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.components.JBRadioButton
import net.exinho.typstwriter.settings.TypstSettings
import java.nio.file.Path

class TypstExportDialogTest : BasePlatformTestCase() {
    private fun createDialog(): TypstExportDialog {
        val document = Path.of(project.basePath!!, "thesis.typ")
        val dialog = TypstExportDialog(project, listOf(document))
        Disposer.register(testRootDisposable, dialog.disposable)
        return dialog
    }

    private fun radioButton(dialog: TypstExportDialog, label: String): JBRadioButton =
        dialog.formatButton(ExportFormat.entries.single { it.label == label })

    fun `test dialog builds with the remembered format preselected`() {
        TypstExportSettings.getInstance(project).state.format = ExportFormat.PDF
        val dialog = createDialog()
        assertTrue(radioButton(dialog, "PDF").isSelected)
        assertEquals(ExportFormat.PDF, dialog.options().format)
        assertTrue(dialog.options().output.toString().endsWith("thesis.pdf"))
    }

    fun `test switching the format adapts the output path`() {
        TypstExportSettings.getInstance(project).state.format = ExportFormat.PDF
        val dialog = createDialog()
        radioButton(dialog, "PNG").doClick()
        assertEquals(ExportFormat.PNG, dialog.options().format)
        assertTrue(dialog.options().output.toString().endsWith("thesis-{0p}.png"))
        radioButton(dialog, "PDF").doClick()
        assertTrue(dialog.options().output.toString().endsWith("thesis.pdf"))
    }

    fun `test pdf standard follows the ide default unless the project chose one`() {
        val appState = TypstSettings.getInstance().state
        val original = appState.defaultPdfStandard
        try {
            appState.defaultPdfStandard = PdfStandard.PDF_2_0
            TypstExportSettings.getInstance(project).state.pdfStandard = null
            assertEquals(PdfStandard.PDF_2_0, createDialog().options().pdfStandard)

            appState.defaultPdfStandard = PdfStandard.A_2B
            assertEquals(PdfStandard.A_2B, createDialog().options().pdfStandard)

            TypstExportSettings.getInstance(project).state.pdfStandard = PdfStandard.UA_1
            assertEquals(PdfStandard.UA_1, createDialog().options().pdfStandard)
        } finally {
            appState.defaultPdfStandard = original
            TypstExportSettings.getInstance(project).state.pdfStandard = null
        }
    }

    fun `test pdf 2_0 is the shipped default`() {
        assertEquals(PdfStandard.PDF_2_0, TypstSettings.SettingsState().defaultPdfStandard)
    }
}
