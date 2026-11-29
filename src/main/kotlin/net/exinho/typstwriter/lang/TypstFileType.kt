package net.exinho.typstwriter.lang

import com.intellij.openapi.fileTypes.LanguageFileType
import net.exinho.typstwriter.icons.TypstIcons
import javax.swing.Icon

class TypstFileType private constructor() : LanguageFileType(TypstLanguage) {
    override fun getName(): String = "Typst"

    override fun getDescription(): String = "Typst document"

    override fun getDefaultExtension(): String = "typ"

    override fun getIcon(): Icon = TypstIcons.FILE

    companion object {
        @JvmField
        val INSTANCE = TypstFileType()
    }
}
