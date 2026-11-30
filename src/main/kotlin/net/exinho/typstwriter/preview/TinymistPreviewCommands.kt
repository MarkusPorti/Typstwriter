package net.exinho.typstwriter.preview

import com.google.gson.JsonObject
import com.intellij.platform.lsp.api.LspClient
import org.eclipse.lsp4j.ExecuteCommandParams
import java.io.IOException

/** Start options of a preview task; changing one requires restarting the task. */
data class PreviewOptions(
    /** Invert the page colors for a dark theme. */
    val dark: Boolean,
    /** Only render the visible part of the document (much less work in the browser for long documents). */
    val partialRendering: Boolean,
)

/** Where a started preview task can be reached. */
data class PreviewEndpoint(val port: Int) {
    val url: String get() = "http://127.0.0.1:$port/"
}

/**
 * Client for Tinymist's preview commands, which are exposed through `workspace/executeCommand`.
 * All functions block and must not be called on the EDT.
 */
object TinymistPreviewCommands {
    private const val REQUEST_TIMEOUT_MS = 30_000
    private const val START = "tinymist.doStartPreview"
    private const val KILL = "tinymist.doKillPreview"
    private const val SCROLL = "tinymist.scrollPreview"

    /** Inverts the pages for a dark preview, but not images (photos would look wrong inverted). */
    const val DARK_INVERT_COLORS = """{"rest":"always","image":"never"}"""

    /** Command-line arguments for `tinymist.doStartPreview`; the OS picks a free port. */
    fun startArguments(taskId: String, inputPath: String, options: PreviewOptions): List<String> = listOf(
        "--task-id", taskId,
        "--data-plane-host", "127.0.0.1:0",
        "--invert-colors", if (options.dark) DARK_INVERT_COLORS else "never",
        "--partial-rendering", options.partialRendering.toString(),
        "--no-open",
        inputPath,
    )

    /** Arguments for `tinymist.scrollPreview`: scroll the preview to a (0-based) source position. */
    fun scrollArguments(taskId: String, filePath: String, line: Int, character: Int): List<Any> = listOf(
        taskId,
        mapOf("event" to "panelScrollTo", "filepath" to filePath, "line" to line, "character" to character),
    )

    /**
     * Reads the port of the static preview server from the command result.
     *
     * Depending on the IDE's JSON handling the result arrives either as a Gson [JsonObject] or as a
     * plain `Map` whose numbers are `Double`s, so both shapes are accepted.
     */
    fun parseEndpoint(result: Any?): PreviewEndpoint {
        val raw: Any? = when (result) {
            is JsonObject -> result.get("staticServerPort")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asNumber
            is Map<*, *> -> result["staticServerPort"]
            else -> null
        }
        val port = (raw as? Number)?.toInt()
            ?: throw IOException("Tinymist did not report a preview port (result: $result).")
        return PreviewEndpoint(port)
    }

    @Throws(IOException::class)
    fun start(client: LspClient, taskId: String, inputPath: String, options: PreviewOptions): PreviewEndpoint {
        // Always pass the timeout explicitly: the synthetic default-argument bridge does not exist in newer IDEs.
        val result = client.sendRequestSync(REQUEST_TIMEOUT_MS) {
            it.workspaceService.executeCommand(ExecuteCommandParams(START, listOf(startArguments(taskId, inputPath, options))))
        }
        return parseEndpoint(result)
    }

    fun kill(client: LspClient, taskId: String) {
        client.sendNotification {
            // A request is required by the protocol; the result is irrelevant, so it is not awaited.
            it.workspaceService.executeCommand(ExecuteCommandParams(KILL, listOf(taskId)))
        }
    }

    /** Scrolls the preview to the given source position. Fire and forget; safe to call from any thread. */
    fun scroll(client: LspClient, taskId: String, filePath: String, line: Int, character: Int) {
        client.sendNotification {
            it.workspaceService.executeCommand(ExecuteCommandParams(SCROLL, scrollArguments(taskId, filePath, line, character)))
        }
    }
}
