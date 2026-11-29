package net.exinho.typstwriter.lang

import com.intellij.lang.Language

object TypstLanguage : Language("Typst") {
    private fun readResolve(): Any = TypstLanguage

    override fun getDisplayName(): String = "Typst"
}
