package net.exinho.typstwriter.export

import java.nio.file.Path

enum class ExportFormat(val extension: String, val label: String) {
    PDF("pdf", "PDF"),
    PNG("png", "PNG"),
    SVG("svg", "SVG"),
    ;

    /** PNG and SVG write one file per page, so their output path needs a page number template. */
    val isPaged: Boolean get() = this != PDF
}

/** PDF standards Typst can enforce (`--pdf-standard`); [DEFAULT] passes nothing, so Typst writes PDF 1.7. */
enum class PdfStandard(val cliValue: String?, val label: String) {
    DEFAULT(null, "Typst default (PDF 1.7)"),
    PDF_1_4("1.4", "PDF 1.4"),
    PDF_1_5("1.5", "PDF 1.5"),
    PDF_1_6("1.6", "PDF 1.6"),
    PDF_1_7("1.7", "PDF 1.7"),
    PDF_2_0("2.0", "PDF 2.0"),
    A_1B("a-1b", "PDF/A-1b"),
    A_1A("a-1a", "PDF/A-1a"),
    A_2B("a-2b", "PDF/A-2b"),
    A_2U("a-2u", "PDF/A-2u"),
    A_2A("a-2a", "PDF/A-2a"),
    A_3B("a-3b", "PDF/A-3b"),
    A_3U("a-3u", "PDF/A-3u"),
    A_3A("a-3a", "PDF/A-3a"),
    A_4("a-4", "PDF/A-4"),
    A_4F("a-4f", "PDF/A-4f"),
    A_4E("a-4e", "PDF/A-4e"),
    UA_1("ua-1", "PDF/UA-1"),
    ;

    override fun toString(): String = label
}

/** Everything the export dialog asks for. */
data class ExportOptions(
    val format: ExportFormat,
    /** Page selection like `1,3-5,8-`; blank exports all pages. */
    val pages: String,
    val ppi: Int,
    val pdfStandard: PdfStandard,
    val output: Path,
)

/** Builds and checks the `tinymist compile` invocation. Free of IDE dependencies for testing. */
object TypstExportCommand {
    const val DEFAULT_PPI = 144
    const val MIN_PPI = 1
    const val MAX_PPI = 2400

    private val PAGE_TEMPLATES = listOf("{p}", "{0p}", "{t}")
    private const val DEFAULT_PAGE_SUFFIX = "-{0p}"

    /** Arguments after the executable. [root] is the project root used to resolve absolute paths. */
    fun arguments(input: Path, root: Path, options: ExportOptions): List<String> = buildList {
        add("compile")
        add("--root")
        add(root.toString())
        add("--format")
        add(options.format.extension)
        normalizePages(options.pages)?.let {
            add("--pages")
            add(it)
        }
        when (options.format) {
            ExportFormat.PNG -> {
                add("--ppi")
                add(options.ppi.toString())
            }
            ExportFormat.PDF -> options.pdfStandard.cliValue?.let {
                add("--pdf-standard")
                add(it)
            }
            ExportFormat.SVG -> Unit
        }
        add(input.toString())
        add(options.output.toString())
    }

    /** The page selection without whitespace, or `null` for "all pages". */
    fun normalizePages(pages: String): String? = pages.filterNot { it.isWhitespace() }.takeIf { it.isNotEmpty() }

    /** An error message for an invalid page selection, or `null` if it is valid (blank is valid). */
    fun validatePages(pages: String): String? {
        val normalized = normalizePages(pages) ?: return null
        for (part in normalized.split(',')) {
            if (part.isEmpty()) return "Empty entry in page selection."
            val bounds = part.split('-')
            val error = when (bounds.size) {
                1 -> pageNumberError(bounds[0])
                2 -> {
                    val (start, end) = bounds
                    when {
                        start.isEmpty() && end.isEmpty() -> "\"$part\" is not a page range."
                        start.isNotEmpty() && pageNumberError(start) != null -> pageNumberError(start)
                        end.isNotEmpty() && pageNumberError(end) != null -> pageNumberError(end)
                        start.isNotEmpty() && end.isNotEmpty() && start.toInt() > end.toInt() ->
                            "Range \"$part\" ends before it starts."
                        else -> null
                    }
                }
                else -> "\"$part\" is not a page range."
            }
            if (error != null) return error
        }
        return null
    }

    private fun pageNumberError(text: String): String? {
        val number = text.toIntOrNull()
        return when {
            text.isEmpty() || text.any { !it.isDigit() } || number == null -> "\"$text\" is not a page number."
            number < 1 -> "Page numbers start at 1."
            else -> null
        }
    }

    /** Whether [output] contains a page number template (`{p}`, `{0p}` or `{t}`). */
    fun hasPageTemplate(output: Path): Boolean = PAGE_TEMPLATES.any { output.fileName.toString().contains(it) }

    /** `doc.typ` → `doc.pdf`, or `doc-{0p}.png` for formats with one file per page. */
    fun defaultOutput(input: Path, format: ExportFormat): Path = retarget(input, format)

    /**
     * Adapts an output path to another format: replaces a known extension, and adds or removes the
     * default page template. A custom template chosen by the user is kept.
     */
    fun retarget(output: Path, format: ExportFormat): Path {
        var name = output.fileName.toString()
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension in KNOWN_EXTENSIONS) name = name.substringBeforeLast('.')
        if (format.isPaged) {
            if (PAGE_TEMPLATES.none { name.contains(it) }) name += DEFAULT_PAGE_SUFFIX
        } else {
            name = name.removeSuffix(DEFAULT_PAGE_SUFFIX).removeSuffix("-{p}")
        }
        return output.resolveSibling("$name.${format.extension}")
    }

    /** Matches the file names an export to [output] produces (page templates match any number). */
    fun outputFileNamePattern(output: Path): Regex {
        val name = output.fileName.toString()
        val pattern = StringBuilder()
        var i = 0
        while (i < name.length) {
            val template = PAGE_TEMPLATES.firstOrNull { name.startsWith(it, i) }
            if (template != null) {
                pattern.append("\\d+")
                i += template.length
            } else {
                pattern.append(Regex.escape(name[i].toString()))
                i++
            }
        }
        return Regex(pattern.toString())
    }

    private val KNOWN_EXTENSIONS = ExportFormat.entries.map { it.extension }.toSet() + "typ"
}
