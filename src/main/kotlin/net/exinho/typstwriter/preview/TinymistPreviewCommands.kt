package net.exinho.typstwriter.preview

import com.google.gson.JsonObject
import com.intellij.platform.lsp.api.LspServer
import org.eclipse.lsp4j.ExecuteCommandParams
import java.io.IOException

/** Where a started preview task can be reached. */
data class PreviewEndpoint(val port: Int) {
    val url: String get() = "http://127.0.0.1:$port/"
}

/**
 * Client for Tinymist's preview commands, which are exposed through `workspace/executeCommand`.
 * All functions block and must not be called on the EDT.
 */
object TinymistPreviewCommands {
    private const val START = "tinymist.doStartPreview"
    private const val KILL = "tinymist.doKillPreview"

    /** Command-line arguments for `tinymist.doStartPreview`; the OS picks a free port. */
    fun startArguments(taskId: String, inputPath: String): List<String> =
        listOf("--task-id", taskId, "--data-plane-host", "127.0.0.1:0", "--no-open", inputPath)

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
    fun start(server: LspServer, taskId: String, inputPath: String): PreviewEndpoint {
        val result = server.sendRequestSync {
            it.workspaceService.executeCommand(ExecuteCommandParams(START, listOf(startArguments(taskId, inputPath))))
        }
        return parseEndpoint(result)
    }

    fun kill(server: LspServer, taskId: String) {
        server.sendNotification {
            // A request is required by the protocol; the result is irrelevant, so it is not awaited.
            it.workspaceService.executeCommand(ExecuteCommandParams(KILL, listOf(taskId)))
        }
    }
}
