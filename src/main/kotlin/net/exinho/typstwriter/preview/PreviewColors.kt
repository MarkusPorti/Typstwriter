package net.exinho.typstwriter.preview

import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.ui.ColorUtil
import java.awt.Color

/** Colors and styles that make Tinymist's preview page look like part of the IDE. */
object PreviewColors {
    /**
     * The editor background, so the preview blends into the IDE. A dark preview in a light IDE (or
     * the other way round) gets a neutral background of its own instead.
     */
    fun background(dark: Boolean): Color {
        val editor = EditorColorsManager.getInstance().globalScheme.defaultBackground
        return when {
            // Light pages need some contrast to the background, so darken a light editor background a bit.
            !dark && !ColorUtil.isDark(editor) -> ColorUtil.darker(editor, 2)
            dark && ColorUtil.isDark(editor) -> editor
            dark -> DARK_FALLBACK
            else -> LIGHT_FALLBACK
        }
    }

    /**
     * JavaScript that styles the page: the background around the pages (a variable Tinymist's page
     * reads), the color scheme of native controls, and scrollbars like the IDE's ([scrollbarCss]).
     * Safe to run repeatedly; the style element is replaced, not added again.
     */
    fun pageStyleScript(background: Color, dark: Boolean, scrollbarCss: String): String = """
        (function() {
          var root = document.documentElement;
          root.style.setProperty('--typst-preview-background-color', ${jsString(cssColor(background))});
          root.style.colorScheme = ${jsString(if (dark) "dark" else "light")};
          var style = document.getElementById('$STYLE_ELEMENT_ID');
          if (!style) {
            style = document.createElement('style');
            style.id = '$STYLE_ELEMENT_ID';
            (document.head || root).appendChild(style);
          }
          style.textContent = ${jsString(scrollbarCss)};
        })();
    """.trimIndent()

    /** Script that makes the page follow scroll sync smoothly (see `follow-patch.js`). */
    val followPatchScript: String by lazy {
        PreviewColors::class.java.getResource("follow-patch.js")?.readText()
            ?: error("follow-patch.js is missing from the plugin")
    }

    /** A JavaScript string literal for [value]. */
    fun jsString(value: String): String = buildString {
        append('\'')
        for (c in value) {
            when (c) {
                '\\' -> append("\\\\")
                '\'' -> append("\\'")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\u2028' -> append("\\u2028")
                '\u2029' -> append("\\u2029")
                '<' -> append("\\x3c") // never close a surrounding <script> by accident
                else -> append(c)
            }
        }
        append('\'')
    }

    private const val STYLE_ELEMENT_ID = "typstwriter-ide-style"

    fun cssColor(color: Color): String = "#" + ColorUtil.toHex(color, false)

    private val DARK_FALLBACK = Color(0x2B, 0x2D, 0x30)
    private val LIGHT_FALLBACK = Color(0xDF, 0xE1, 0xE5)
}
