package net.exinho.typstwriter.settings

/** Whether the preview shows the document light (as printed) or dark (colors inverted). */
enum class PreviewTheme(val displayName: String) {
    FOLLOW_IDE("Follow IDE theme"),
    LIGHT("Light"),
    DARK("Dark"),
    ;

    /** Whether the preview is dark, given whether the IDE currently uses a dark theme. */
    fun isDark(ideIsDark: Boolean): Boolean = when (this) {
        FOLLOW_IDE -> ideIsDark
        LIGHT -> false
        DARK -> true
    }

    // Shown by the settings combo box.
    override fun toString(): String = displayName
}
