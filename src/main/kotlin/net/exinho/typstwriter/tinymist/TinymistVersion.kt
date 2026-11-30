package net.exinho.typstwriter.tinymist

/** A Tinymist release version like `0.15.12` (pre-releases such as `0.15.12-rc1` are not supported). */
data class TinymistVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<TinymistVersion> {
    override fun compareTo(other: TinymistVersion): Int =
        compareValuesBy(this, other, TinymistVersion::major, TinymistVersion::minor, TinymistVersion::patch)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val PATTERN = Regex("""v?(\d+)\.(\d+)\.(\d+)""")

        /** Parses `0.15.12` or a release tag like `v0.15.12`; `null` for anything else (pre-releases included). */
        fun parse(text: String): TinymistVersion? {
            val match = PATTERN.matchEntire(text.trim()) ?: return null
            val (major, minor, patch) = match.destructured
            return TinymistVersion(major.toIntOrNull() ?: return null, minor.toIntOrNull() ?: return null, patch.toIntOrNull() ?: return null)
        }
    }
}
