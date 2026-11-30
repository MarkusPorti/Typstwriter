package net.exinho.typstwriter.export

import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.JBIntSpinner
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBRadioButton
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.listCellRenderer.textListCellRenderer
import com.intellij.ui.dsl.builder.MutableProperty
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.layout.selected
import net.exinho.typstwriter.settings.TypstSettings
import org.jetbrains.annotations.TestOnly
import java.nio.file.InvalidPathException
import java.nio.file.Path
import javax.swing.JComponent

/**
 * Asks for the export settings. [documents] are the files that can be exported (the main file
 * and/or the current file); the first one is preselected.
 */
class TypstExportDialog(private val project: Project, private val documents: List<Path>) : DialogWrapper(project) {
    private val settings = TypstExportSettings.getInstance(project).state

    private val documentBox = ComboBox(documents.toTypedArray()).apply {
        renderer = textListCellRenderer<Path> { displayPath(it) }
    }
    /** Filled while the panel is built (radio buttons must be created inside a `buttonsGroup`). */
    private val formatButtons = linkedMapOf<ExportFormat, JBRadioButton>()
    private val pagesField = JBTextField(settings.pages)
    private val ppiSpinner = JBIntSpinner(
        settings.ppi.coerceIn(TypstExportCommand.MIN_PPI, TypstExportCommand.MAX_PPI),
        TypstExportCommand.MIN_PPI,
        TypstExportCommand.MAX_PPI,
        12,
    )
    private val defaultStandard = TypstSettings.getInstance().state.defaultPdfStandard
    private val standardBox = ComboBox(PdfStandard.entries.toTypedArray()).apply {
        selectedItem = settings.pdfStandard ?: defaultStandard
    }
    private val outputField = TextFieldWithBrowseButton()
    private val openCheckBox = JBCheckBox("Open after export", settings.openAfterExport)

    private var format: ExportFormat = settings.format

    init {
        title = "Export Typst Document"
        setOKButtonText("Export")
        documentBox.addActionListener { outputField.text = initialOutput(selectedDocument).toString() }
        outputField.addActionListener { chooseOutput() }
        outputField.text = initialOutput(selectedDocument).toString()
        init()
        initValidation()
    }

    override fun createCenterPanel(): JComponent = panel {
        row("Document:") {
            if (documents.size > 1) cell(documentBox).align(AlignX.FILL)
            else label(displayPath(documents.first()))
        }
        buttonsGroup {
            row("Format:") {
                for (buttonFormat in ExportFormat.entries) {
                    radioButton(buttonFormat.label, buttonFormat).applyToComponent {
                        isSelected = buttonFormat == format
                        addItemListener { if (isSelected) formatChanged(buttonFormat) }
                        formatButtons[buttonFormat] = this
                    }
                }
            }
        }.bind(MutableProperty({ format }, ::formatChanged), ExportFormat::class.java)
        row("Pages:") {
            cell(pagesField).align(AlignX.FILL)
                .comment("For example <code>1,3-5,8-</code>. Leave empty to export all pages.")
        }
        row("Resolution:") {
            cell(ppiSpinner)
            label("pixels per inch")
        }.visibleIf(formatButtons.getValue(ExportFormat.PNG).selected)
        row("PDF standard:") {
            cell(standardBox)
                .comment("PDF/A and PDF/UA make the export fail if the document violates the standard.")
        }.visibleIf(formatButtons.getValue(ExportFormat.PDF).selected)
        row("Output:") {
            cell(outputField).align(AlignX.FILL).comment(
                "PNG and SVG write one file per page: <code>{p}</code> is the page number, " +
                    "<code>{0p}</code> the zero-padded page number and <code>{t}</code> the page count.",
            )
        }
        row {
            cell(openCheckBox)
        }
    }

    override fun getPreferredFocusedComponent(): JComponent = pagesField

    override fun doValidateAll(): List<ValidationInfo> = buildList {
        TypstExportCommand.validatePages(pagesField.text)?.let { add(ValidationInfo(it, pagesField)) }
        val output = parsedOutput()
        when {
            outputField.text.isBlank() -> add(ValidationInfo("Choose an output file.", outputField.textField))
            output == null || output.fileName == null -> add(ValidationInfo("Not a valid file path.", outputField.textField))
            output.toAbsolutePath().normalize() == selectedDocument.toAbsolutePath().normalize() ->
                add(ValidationInfo("The output would overwrite the document.", outputField.textField))
            format.isPaged && !TypstExportCommand.hasPageTemplate(output) -> add(
                ValidationInfo("Documents with more than one page need {p} or {0p} in the file name.", outputField.textField)
                    .asWarning().withOKEnabled(),
            )
        }
    }

    override fun doOKAction() {
        settings.format = format
        settings.pages = pagesField.text.trim()
        settings.ppi = ppiSpinner.number
        // Only remember a deviation from the IDE-wide default, so changing that default takes effect.
        settings.pdfStandard = standardBox.item?.takeIf { it != defaultStandard }
        settings.openAfterExport = openCheckBox.isSelected
        settings.lastInput = selectedDocument.toString()
        settings.lastOutput = outputField.text.trim()
        super.doOKAction()
    }

    @TestOnly
    internal fun formatButton(format: ExportFormat): JBRadioButton = formatButtons.getValue(format)

    val selectedDocument: Path get() = documentBox.item ?: documents.first()

    val openAfterExport: Boolean get() = openCheckBox.isSelected

    /** Only valid after the dialog was closed with OK. */
    fun options(): ExportOptions = ExportOptions(
        format = format,
        pages = pagesField.text,
        ppi = ppiSpinner.number,
        pdfStandard = standardBox.item ?: defaultStandard,
        output = parsedOutput() ?: TypstExportCommand.defaultOutput(selectedDocument, format),
    )

    private fun formatChanged(newFormat: ExportFormat) {
        if (newFormat == format) return
        format = newFormat
        parsedOutput()?.let { outputField.text = TypstExportCommand.retarget(it, newFormat).toString() }
    }

    /** The output used last time for this document (adapted to the format), else the default next to it. */
    private fun initialOutput(document: Path): Path {
        if (settings.lastInput == document.toString() && settings.lastOutput.isNotBlank()) {
            runCatching { Path.of(settings.lastOutput) }.getOrNull()?.let { return TypstExportCommand.retarget(it, format) }
        }
        return TypstExportCommand.defaultOutput(document, format)
    }

    private fun parsedOutput(): Path? = try {
        outputField.text.trim().takeIf { it.isNotEmpty() }?.let { Path.of(it) }
    } catch (_: InvalidPathException) {
        null
    }

    private fun chooseOutput() {
        val current = parsedOutput() ?: TypstExportCommand.defaultOutput(selectedDocument, format)
        val descriptor = FileSaverDescriptor("Export Typst Document", "Choose the output file", format.extension)
        val directory = current.toAbsolutePath().parent?.let { LocalFileSystem.getInstance().refreshAndFindFileByNioFile(it) }
        val chosen = FileChooserFactory.getInstance().createSaveFileDialog(descriptor, project)
            .save(directory, current.fileName?.toString()) ?: return
        // The save dialog may drop the page template; add it back for formats that need one.
        outputField.text = TypstExportCommand.retarget(chosen.file.toPath(), format).toString()
    }

    /** Path relative to the project, if inside it. */
    private fun displayPath(path: Path): String {
        val base = project.basePath?.let { Path.of(it).toAbsolutePath().normalize() } ?: return path.toString()
        val absolute = path.toAbsolutePath().normalize()
        return if (absolute.startsWith(base)) base.relativize(absolute).joinToString("/") else absolute.toString()
    }
}
