package net.exinho.typstwriter.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import net.exinho.typstwriter.export.PdfStandard

/** Application-wide Typstwriter settings. */
@Service(Service.Level.APP)
@State(name = "TypstwriterSettings", storages = [Storage("typstwriter.xml")])
class TypstSettings : PersistentStateComponent<TypstSettings.SettingsState> {
    class SettingsState {
        /** Path to a user-provided Tinymist executable. Empty means "use the managed or PATH installation". */
        var customTinymistPath: String = ""

        /** Look for newer Tinymist releases than the one in use. */
        var checkTinymistUpdates: Boolean = true

        /** Time of the last automatic update check (epoch millis, 0 = never). */
        var lastTinymistUpdateCheck: Long = 0

        /** A Tinymist version the user does not want to be told about again. */
        var ignoredTinymistVersion: String = ""

        /** How the editor position is mirrored in the preview. */
        var scrollSyncMode: ScrollSyncMode = ScrollSyncMode.SCROLL_AND_CURSOR

        /** Light or dark preview. */
        var previewTheme: PreviewTheme = PreviewTheme.FOLLOW_IDE

        /** Let Tinymist render only the visible part of the document. */
        var partialRendering: Boolean = true

        /** PDF standard of the quick PDF export and the preselection of the export dialog. */
        var defaultPdfStandard: PdfStandard = PdfStandard.PDF_2_0
    }

    private var state = SettingsState()

    override fun getState(): SettingsState = state

    override fun loadState(state: SettingsState) {
        this.state = state
    }

    companion object {
        fun getInstance(): TypstSettings = ApplicationManager.getApplication().getService(TypstSettings::class.java)
    }
}
