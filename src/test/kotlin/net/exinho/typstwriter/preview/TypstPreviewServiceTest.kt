package net.exinho.typstwriter.preview

import com.intellij.testFramework.fixtures.BasePlatformTestCase

class TypstPreviewServiceTest : BasePlatformTestCase() {
    fun `test editors showing the same document share one session`() {
        val service = TypstPreviewService.getInstance(project)
        val main = myFixture.configureByText("main.typ", "#include \"a.typ\"").virtualFile
        val other = myFixture.configureByText("other.typ", "= Other").virtualFile

        val first = service.acquire(main)
        val second = service.acquire(main)
        val different = service.acquire(other)
        try {
            assertSame(first, second)
            assertNotSame(first, different)
        } finally {
            service.release(first)
            service.release(second)
            service.release(different)
        }
    }

    fun `test a released session is reused within the grace period`() {
        val service = TypstPreviewService.getInstance(project)
        val main = myFixture.configureByText("main.typ", "= Main").virtualFile

        val first = service.acquire(main)
        service.release(first)
        val again = service.acquire(main)
        try {
            assertSame("closing and reopening an editor must not restart the preview", first, again)
        } finally {
            service.release(again)
        }
    }
}
