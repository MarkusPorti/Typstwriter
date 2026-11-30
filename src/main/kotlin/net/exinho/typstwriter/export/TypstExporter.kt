package net.exinho.typstwriter.export

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.ide.actions.RevealFileAction
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.LocalFileSystem
import net.exinho.typstwriter.tinymist.TinymistLocator
import net.exinho.typstwriter.tinymist.TinymistSetup
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries

/** Runs `tinymist compile` in the background and reports the result as a notification. */
object TypstExporter {
    private const val NOTIFICATION_GROUP = "Typstwriter"
    private const val MAX_ERROR_LINES = 25

    /** Must be called on the EDT (it saves all documents first, so the export sees the editor content). */
    fun export(project: Project, input: Path, options: ExportOptions, openAfterExport: Boolean) {
        FileDocumentManager.getInstance().saveAllDocuments()
        val location = TinymistLocator.locate()
        if (location == null) {
            TinymistSetup.notifyMissing(project)
            notify(project, "Export failed", "Tinymist was not found. Download it or configure its path in the settings.", NotificationType.ERROR)
            return
        }
        val root = rootFor(project, input)
        val command = GeneralCommandLine(location.executable.toString())
            .withParameters(TypstExportCommand.arguments(input, root, options))
            .withWorkDirectory(root.toFile())
            .withCharset(StandardCharsets.UTF_8)

        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Exporting ${input.fileName} to ${options.format.label}", true) {
            override fun run(indicator: ProgressIndicator) {
                Files.createDirectories(options.output.toAbsolutePath().parent)
                val output = CapturingProcessHandler(command).runProcessWithProgressIndicator(indicator)
                when {
                    output.isCancelled -> return
                    output.exitCode != 0 -> notifyFailure(project, output.stderr.ifBlank { output.stdout })
                    else -> onExported(project, options, output.stderr, openAfterExport)
                }
            }

            override fun onThrowable(error: Throwable) {
                notify(project, "Export failed", StringUtil.escapeXmlEntities(error.message ?: error.javaClass.simpleName), NotificationType.ERROR)
            }
        })
    }

    /** The project directory if the input lies inside it (so absolute imports work), else the input's folder. */
    private fun rootFor(project: Project, input: Path): Path {
        val base = project.basePath?.let { Path.of(it).toAbsolutePath().normalize() }
        val absolute = input.toAbsolutePath().normalize()
        return if (base != null && absolute.startsWith(base)) base else absolute.parent
    }

    private fun onExported(project: Project, options: ExportOptions, stderr: String, openAfterExport: Boolean) {
        val files = producedFiles(options.output)
        LocalFileSystem.getInstance().refreshNioFiles(files.ifEmpty { listOf(options.output.parent) })
        val first = files.firstOrNull()
        val summary = when {
            files.size > 1 -> "${files.size} files written to ${options.output.parent}"
            first != null -> "Written to $first"
            else -> "Written to ${options.output.parent}"
        }
        // Typst prints "warning: ..."; Tinymist itself logs "[time WARN  module] ...".
        val warnings = stderr.lines().count { it.trimStart().startsWith("warning:") || it.contains(" WARN ") }
        val content = StringUtil.escapeXmlEntities(summary) +
            if (warnings > 0) "<br>$warnings warning(s):<br>${formatOutput(stderr)}" else ""
        val notification = NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification("Typst export finished", content, if (warnings > 0) NotificationType.WARNING else NotificationType.INFORMATION)
        if (first != null) {
            notification.addAction(NotificationAction.createSimple("Open") { RevealFileAction.openFile(first) })
            notification.addAction(NotificationAction.createSimple(RevealFileAction.getActionName()) { RevealFileAction.openDirectory(first.parent) })
        }
        notification.notify(project)
        if (openAfterExport && first != null) RevealFileAction.openFile(first)
    }

    /** The files the export wrote: the output itself, or all pages matching its page template. */
    private fun producedFiles(output: Path): List<Path> {
        if (!TypstExportCommand.hasPageTemplate(output)) return listOf(output).filter { it.isRegularFile() }
        val pattern = TypstExportCommand.outputFileNamePattern(output)
        val directory = output.toAbsolutePath().parent
        return directory.listDirectoryEntries()
            .filter { it.isRegularFile() && pattern.matches(it.fileName.toString()) }
            .sortedWith(compareBy({ it.fileName.toString().length }, { it.fileName.toString() }))
    }

    private fun notifyFailure(project: Project, output: String) {
        notify(project, "Typst export failed", formatOutput(output.ifBlank { "Tinymist exited without a message." }), NotificationType.ERROR)
    }

    /** Compiler output for a notification: escaped, line breaks kept, long output shortened. */
    private fun formatOutput(text: String): String {
        val lines = text.trimEnd().lines()
        val shown = lines.take(MAX_ERROR_LINES).joinToString("\n") +
            if (lines.size > MAX_ERROR_LINES) "\n… (${lines.size - MAX_ERROR_LINES} more lines)" else ""
        return "<pre>" + StringUtil.escapeXmlEntities(shown) + "</pre>"
    }

    private fun notify(project: Project, title: String, content: String, type: NotificationType) {
        NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(title, content, type)
            .notify(project)
    }
}
