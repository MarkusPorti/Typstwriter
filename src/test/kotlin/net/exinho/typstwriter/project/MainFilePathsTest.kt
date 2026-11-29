package net.exinho.typstwriter.project

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Paths

class MainFilePathsTest {
    private val base = Paths.get("/home/user/thesis")

    @Test
    fun `files inside the project are stored relative with slashes`() {
        assertEquals("main.typ", MainFilePaths.encode(base, Paths.get("/home/user/thesis/main.typ")))
        assertEquals("chapters/intro.typ", MainFilePaths.encode(base, Paths.get("/home/user/thesis/chapters/intro.typ")))
    }

    @Test
    fun `files outside the project are stored absolute`() {
        assertEquals("/home/user/other/doc.typ", MainFilePaths.encode(base, Paths.get("/home/user/other/doc.typ")))
        // A sibling that merely shares the name prefix is not inside the project.
        assertEquals("/home/user/thesis-old/a.typ", MainFilePaths.encode(base, Paths.get("/home/user/thesis-old/a.typ")))
    }

    @Test
    fun `without a project base everything is absolute`() {
        assertEquals("/a/b.typ", MainFilePaths.encode(null, Paths.get("/a/b.typ")))
    }

    @Test
    fun `decodes relative and absolute values`() {
        assertEquals(Paths.get("/home/user/thesis/chapters/intro.typ"), MainFilePaths.decode(base, "chapters/intro.typ"))
        assertEquals(Paths.get("/home/user/other/doc.typ"), MainFilePaths.decode(base, "/home/user/other/doc.typ"))
    }

    @Test
    fun `decoding empty or unusable values yields nothing`() {
        assertNull(MainFilePaths.decode(base, ""))
        assertNull(MainFilePaths.decode(base, "   "))
        assertNull(MainFilePaths.decode(null, "relative/path.typ"))
    }

    @Test
    fun `encode and decode round trip`() {
        val file = Paths.get("/home/user/thesis/a/b/c.typ")
        assertEquals(file, MainFilePaths.decode(base, MainFilePaths.encode(base, file)))
    }
}
