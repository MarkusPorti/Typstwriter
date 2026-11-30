package net.exinho.typstwriter.lang

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import net.exinho.typstwriter.icons.TypstIcons
import javax.swing.Icon

/** Lets users adjust the Typst colors under *Settings | Editor | Color Scheme | Typst*. */
class TypstColorSettingsPage : ColorSettingsPage {
    override fun getDisplayName(): String = "Typst"

    override fun getIcon(): Icon = TypstIcons.FILE

    override fun getHighlighter(): SyntaxHighlighter = TypstSyntaxHighlighter()

    override fun getAdditionalHighlightingTagToDescriptorMap(): Map<String, TextAttributesKey>? = null

    override fun getAttributeDescriptors(): Array<AttributesDescriptor> = DESCRIPTORS

    override fun getColorDescriptors(): Array<ColorDescriptor> = ColorDescriptor.EMPTY_ARRAY

    override fun getDemoText(): String = DEMO

    private companion object {
        val DESCRIPTORS = arrayOf(
            AttributesDescriptor("Markup//Heading", TypstSyntaxHighlighter.HEADING),
            AttributesDescriptor("Markup//Heading marker", TypstSyntaxHighlighter.HEADING_MARKER),
            AttributesDescriptor("Markup//Strong text", TypstSyntaxHighlighter.STRONG),
            AttributesDescriptor("Markup//Emphasized text", TypstSyntaxHighlighter.EMPH),
            AttributesDescriptor("Markup//Strong and emphasized text", TypstSyntaxHighlighter.STRONG_EMPH),
            AttributesDescriptor("Markup//Delimiter and list marker", TypstSyntaxHighlighter.MARKER),
            AttributesDescriptor("Markup//Term", TypstSyntaxHighlighter.TERM),
            AttributesDescriptor("Markup//Raw text", TypstSyntaxHighlighter.RAW),
            AttributesDescriptor("Markup//Label", TypstSyntaxHighlighter.LABEL),
            AttributesDescriptor("Markup//Reference", TypstSyntaxHighlighter.REFERENCE),
            AttributesDescriptor("Markup//Escape sequence", TypstSyntaxHighlighter.ESCAPE),
            AttributesDescriptor("Markup//Shorthand", TypstSyntaxHighlighter.SHORTHAND),
            AttributesDescriptor("Markup//Link", TypstSyntaxHighlighter.LINK),
            AttributesDescriptor("Comments//Line comment", TypstSyntaxHighlighter.LINE_COMMENT),
            AttributesDescriptor("Comments//Block comment", TypstSyntaxHighlighter.BLOCK_COMMENT),
            AttributesDescriptor("Code//Keyword", TypstSyntaxHighlighter.KEYWORD),
            AttributesDescriptor("Code//Literal (none, auto, true, false)", TypstSyntaxHighlighter.LITERAL),
            AttributesDescriptor("Code//Function call", TypstSyntaxHighlighter.FUNCTION_CALL),
            AttributesDescriptor("Code//Function declaration", TypstSyntaxHighlighter.FUNCTION_DECLARATION),
            AttributesDescriptor("Code//Parameter and named argument", TypstSyntaxHighlighter.PARAMETER),
            AttributesDescriptor("Code//Field", TypstSyntaxHighlighter.PROPERTY),
            AttributesDescriptor("Code//Identifier", TypstSyntaxHighlighter.IDENTIFIER),
            AttributesDescriptor("Code//String", TypstSyntaxHighlighter.STRING),
            AttributesDescriptor("Code//Number", TypstSyntaxHighlighter.NUMBER),
            AttributesDescriptor("Code//Operator", TypstSyntaxHighlighter.OPERATOR),
            AttributesDescriptor("Code//Comma and colon", TypstSyntaxHighlighter.PUNCTUATION),
            AttributesDescriptor("Code//Brackets", TypstSyntaxHighlighter.BRACKET),
            AttributesDescriptor("Math//Delimiter", TypstSyntaxHighlighter.MATH_DELIMITER),
            AttributesDescriptor("Math//Variable", TypstSyntaxHighlighter.MATH_VARIABLE),
            AttributesDescriptor("Math//Symbol", TypstSyntaxHighlighter.MATH_SYMBOL),
            AttributesDescriptor("Math//Attachment, fraction and alignment (^ _ / &)", TypstSyntaxHighlighter.MATH_OPERATOR),
        )

        val DEMO = """
            #import "@preview/cetz:0.3.0": canvas, draw
            #set text(font: "Libertinus Serif", size: 11pt, lang: "en")
            #set heading(numbering: "1.1")
            #show heading.where(level: 1): it => block(below: 1em, it)
            #let accent = rgb("#1f6feb")
            #let note(body, kind: "info", ..rest) = block(inset: 8pt, fill: luma(240))[*#kind:* #body]

            = Introduction <intro>
            This is *strong*, _emphasized_ and *_both_* text -- see @intro and https://typst.app.
            Escapes like \# and \u{1F600} and `raw text` work too. // a line comment
            /* a block comment */

            - A list item
            + A numbered item
            / Term: Its description

            #figure(
              image("plot.png", width: 80%),
              caption: [A *nice* plot],
            ) <fig:plot>

            #if accent != none [Yes] else [No]
            #for (i, x) in (1, 2, 3).enumerate() { i * x }
            #let squares = range(5).map(n => n * n)

            The formula ${'$'} sum_(i=1)^n i = (n(n+1))/2 ${'$'} holds, as does ${'$'} x in RR, alpha arrow.r.long beta ${'$'}.
            ${'$'} A = mat(delim: "[", 1, 2; 3, 4) ${'$'}
        """.trimIndent()
    }
}
