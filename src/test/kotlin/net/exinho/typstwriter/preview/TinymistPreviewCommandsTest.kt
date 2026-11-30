package net.exinho.typstwriter.preview

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class TinymistPreviewCommandsTest {
    @Test
    fun `start arguments let the OS choose the port and never open a browser`() {
        val args = TinymistPreviewCommands.startArguments("task-1", "/tmp/a.typ", PreviewOptions(dark = false, partialRendering = true))
        assertEquals(
            listOf(
                "--task-id", "task-1", "--data-plane-host", "127.0.0.1:0", "--invert-colors", "never",
                "--partial-rendering", "true", "--no-open", "/tmp/a.typ",
            ),
            args,
        )
    }

    @Test
    fun `a dark preview inverts the pages but not images`() {
        val args = TinymistPreviewCommands.startArguments("task-1", "/tmp/a.typ", PreviewOptions(dark = true, partialRendering = false))
        assertEquals("false", args[args.indexOf("--partial-rendering") + 1])
        val strategy = JsonParser.parseString(args[args.indexOf("--invert-colors") + 1]).asJsonObject
        assertEquals("always", strategy["rest"].asString)
        assertEquals("never", strategy["image"].asString)
    }

    @Test
    fun `parses the command result`() {
        val json = JsonParser.parseString(
            """{"dataPlanePort": 35529, "isPrimary": true, "staticServerAddr": "127.0.0.1:35529", "staticServerPort": 35529}""",
        )
        val endpoint = TinymistPreviewCommands.parseEndpoint(json)
        assertEquals(35529, endpoint.port)
        assertEquals("http://127.0.0.1:35529/", endpoint.url)
    }

    @Test
    fun `parses the map shape delivered by the IDE`() {
        // This is what the platform LSP client really returns: a Map with Double numbers.
        val result = mapOf(
            "dataPlanePort" to 33185.0,
            "isPrimary" to true,
            "staticServerAddr" to "127.0.0.1:33185",
            "staticServerPort" to 33185.0,
        )
        assertEquals(33185, TinymistPreviewCommands.parseEndpoint(result).port)
    }

    @Test
    fun `rejects unexpected results`() {
        val unexpected = listOf(
            null,
            "text",
            emptyMap<String, Any>(),
            mapOf("staticServerPort" to "33185"),
            JsonParser.parseString("{}"),
            JsonParser.parseString("""{"staticServerPort": null}"""),
            JsonParser.parseString("""{"staticServerPort": "33185"}"""),
        )
        for (result in unexpected) {
            try {
                TinymistPreviewCommands.parseEndpoint(result)
                assertTrue("expected an IOException for $result", false)
            } catch (expected: IOException) {
                // expected
            }
        }
    }

    @Test
    fun `scroll arguments follow the tinymist protocol`() {
        val args = TinymistPreviewCommands.scrollArguments("task-1", "/tmp/a.typ", 12, 3)
        assertEquals(
            listOf<Any>(
                "task-1",
                mapOf("event" to "panelScrollTo", "filepath" to "/tmp/a.typ", "line" to 12, "character" to 3),
            ),
            args,
        )
    }
}
