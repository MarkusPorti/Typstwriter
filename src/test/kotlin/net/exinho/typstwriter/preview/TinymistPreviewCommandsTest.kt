package net.exinho.typstwriter.preview

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class TinymistPreviewCommandsTest {
    @Test
    fun `start arguments let the OS choose the port and never open a browser`() {
        val args = TinymistPreviewCommands.startArguments("task-1", "/tmp/a.typ")
        assertEquals(listOf("--task-id", "task-1", "--data-plane-host", "127.0.0.1:0", "--no-open", "/tmp/a.typ"), args)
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
    fun `rejects unexpected results`() {
        for (result in listOf(null, JsonParser.parseString("{}"), JsonParser.parseString("""{"staticServerPort": null}"""))) {
            try {
                TinymistPreviewCommands.parseEndpoint(result)
                assertTrue("expected an IOException for $result", false)
            } catch (expected: IOException) {
                // expected
            }
        }
    }
}
