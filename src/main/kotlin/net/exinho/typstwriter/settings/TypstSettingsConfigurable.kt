package net.exinho.typstwriter.settings

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.BoundSearchableConfigurable
import com.intellij.openapi.ui.DialogPanel
import javax.swing.JEditorPane
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.bindItem
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.builder.toNullableProperty
import net.exinho.typstwriter.export.PdfStandard
import net.exinho.typstwriter.preview.TypstPreviewService
import net.exinho.typstwriter.tinymist.TinymistLocator
import net.exinho.typstwriter.tinymist.TinymistPlatform
import net.exinho.typstwriter.tinymist.TinymistSetup

/** Settings | Tools | Typstwriter */
class TypstSettingsConfigurable : BoundSearchableConfigurable("Typstwriter", "net.exinho.typstwriter.settings") {
    override fun createPanel(): DialogPanel {
        val state = TypstSettings.getInstance().state
        return panel {
            group("Tinymist Language Server") {
                row("Executable:") {
                    textFieldWithBrowseButton(
                        FileChooserDescriptorFactory.singleFile().withTitle("Select Tinymist Executable"),
                    )
                        .bindText(state::customTinymistPath)
                        .align(AlignX.FILL)
                        .comment("Leave empty to use the copy downloaded by Typstwriter, or <code>tinymist</code> from the PATH.")
                }
                lateinit var currentlyUsed: JEditorPane
                val status = TinymistStatusPanel(onInstalled = { currentlyUsed.text = currentlyUsedText() })
                row {
                    button("Download Tinymist ${TinymistPlatform.VERSION}") { status.install(TinymistPlatform.TESTED_VERSION) }
                    currentlyUsed = comment(currentlyUsedText()).component
                }.rowComment("${TinymistPlatform.VERSION} is the version Typstwriter is tested with; downloading it also goes back from a newer one.")
                row {
                    checkBox("Check for Tinymist updates")
                        .bindSelected(state::checkTinymistUpdates)
                        .comment("Once a day. Typstwriter's own copy is updated with one click; for a Tinymist installed on your system you get a hint how to update it.")
                }
                row {
                    button("Check Now") { status.check() }
                    cell(status)
                }
            }
            group("Preview") {
                row("Theme:") {
                    comboBox(PreviewTheme.entries).bindItem(state::previewTheme.toNullableProperty())
                        .comment("Dark inverts the colors of the pages (images keep theirs) and uses the editor background around them.")
                }
                row {
                    checkBox("Render only the visible part of the document")
                        .bindSelected(state::partialRendering)
                        .comment("Much faster loading and scrolling for long documents. Experimental in Tinymist; turn it off if pages are missing.")
                }
                row("Scroll synchronization:") {
                    comboBox(ScrollSyncMode.entries).bindItem(state::scrollSyncMode.toNullableProperty())
                        .comment("Controls whether the preview follows the cursor and the scroll position of the editor.")
                }
            }
            group("Export") {
                row("Default PDF standard:") {
                    comboBox(PdfStandard.entries).bindItem(state::defaultPdfStandard.toNullableProperty())
                        .comment("Used by the <b>PDF</b> button and preselected in the export dialog, unless a project chose another one there.")
                }
            }
        }
    }

    private fun currentlyUsedText(): String {
        val location = TinymistLocator.locate() ?: return "No usable Tinymist executable found."
        val version = location.version?.let { " $it" } ?: ""
        return "Currently used:$version ${location.executable} (${location.source.description})"
    }

    override fun apply() {
        val state = TypstSettings.getInstance().state
        val tinymistBefore = state.customTinymistPath
        val previewBefore = state.previewTheme to state.partialRendering
        super.apply()
        // Restarting the server also restarts every preview, so only do it when needed.
        if (state.customTinymistPath != tinymistBefore) TinymistSetup.restartServers()
        if (state.previewTheme to state.partialRendering != previewBefore) TypstPreviewService.applyOptionsEverywhere()
    }
}
