package net.exinho.typstwriter.settings

/** How the editor drives the position of the preview. */
enum class ScrollSyncMode(val displayName: String) {
    OFF("Off"),
    CURSOR("Follow cursor"),
    SCROLL_AND_CURSOR("Follow cursor and scrolling");

    /** Whether moving the caret scrolls the preview. */
    val followsCursor: Boolean get() = this != OFF

    /** Whether scrolling the editor scrolls the preview. */
    val followsScrolling: Boolean get() = this == SCROLL_AND_CURSOR

    // Shown by the settings combo box.
    override fun toString(): String = displayName
}
