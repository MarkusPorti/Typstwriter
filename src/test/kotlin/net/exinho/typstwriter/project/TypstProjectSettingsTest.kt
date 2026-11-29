package net.exinho.typstwriter.project

import com.intellij.testFramework.fixtures.BasePlatformTestCase

class TypstProjectSettingsTest : BasePlatformTestCase() {
    fun `test setting the main file stores it and notifies listeners once`() {
        val settings = TypstProjectSettings.getInstance(project)
        var notifications = 0
        project.messageBus.connect(testRootDisposable).subscribe(TypstMainFileListener.TOPIC, TypstMainFileListener { notifications++ })

        val file = myFixture.configureByText("main.typ", "= Hello").virtualFile
        settings.setMainFile(file)
        assertTrue(settings.state.mainFile.endsWith("main.typ"))
        assertEquals(1, notifications)

        settings.setMainFile(file) // unchanged: no notification
        assertEquals(1, notifications)

        settings.setMainFile(null)
        assertEquals("", settings.state.mainFile)
        assertEquals(2, notifications)
    }
}
