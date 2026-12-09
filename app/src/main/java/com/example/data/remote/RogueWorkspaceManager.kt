package com.example.data.remote

import android.content.Context
import com.example.domain.RogueWorkspaceFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Sandboxed Rogue-Core File CRUD manager scoped strictly inside app filesDir/rogue_workspace.
 * Rejects path traversal attempts to guarantee workspace isolation.
 */
class RogueWorkspaceManager(private val workspaceDir: File) {
    constructor(context: Context) : this(File(context.filesDir, "rogue_workspace"))

    init {
        if (!workspaceDir.exists()) workspaceDir.mkdirs()
        val readme = File(workspaceDir, "ROGUE_CORE_NOTES.md")
        if (!readme.exists()) {
            readme.writeText(
                """
                # ROGUE-CORE WORKSPACE (NOVEMBER 2026)
                Sandboxed local workspace for Icynigma.ai [R.I] CRUD automations.
                
                Commands available in Chat or Memory -> Rogue Files:
                - Create, Read, Update, Delete, List files safely inside app storage.
                """.trimIndent()
            )
        }
    }

    private fun resolveSafeFile(relativeName: String): File {
        val cleaned = relativeName.trim().replace('\\', '/')
        require(cleaned.isNotEmpty()) { "Filename cannot be blank." }
        require(!cleaned.contains("..")) { "Path traversal ('..') is blocked." }
        val target = File(workspaceDir, cleaned).canonicalFile
        val root = workspaceDir.canonicalFile
        require(target.path.startsWith(root.path + File.separator) || target == root) {
            "Access outside rogue_workspace is prohibited."
        }
        return target
    }

    suspend fun listFiles(): List<RogueWorkspaceFile> = withContext(Dispatchers.IO) {
        val topFiles = workspaceDir.listFiles()?.filter { it.isFile }.orEmpty()
        val journalFiles = File(workspaceDir, "journal").listFiles()?.filter { it.isFile }.orEmpty()
        (topFiles + journalFiles)
            .sortedByDescending { it.lastModified() }
            .map { file ->
                val relativeName = if (file.parentFile?.name == "journal") {
                    "journal/${file.name}"
                } else {
                    file.name
                }
                val text = runCatching { file.readText() }.getOrDefault("")
                RogueWorkspaceFile(
                    name = relativeName,
                    sizeBytes = file.length(),
                    updatedAt = file.lastModified(),
                    preview = text.take(160)
                )
            }
    }

    suspend fun createOrUpdateFile(name: String, content: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = resolveSafeFile(name)
                file.parentFile?.mkdirs()
                file.writeText(content)
                "Saved '${file.name}' (${file.length()} bytes)"
            }
        }

    suspend fun readFile(name: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile(name)
            require(file.exists() && file.isFile) { "File '$name' does not exist." }
            file.readText()
        }
    }

    suspend fun deleteFile(name: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile(name)
            require(file.exists()) { "File '$name' not found." }
            val ok = file.delete()
            require(ok) { "Unable to delete '$name'." }
            "Deleted '${file.name}'"
        }
    }

    suspend fun appendJournalTurn(
        sessionTitle: String,
        crewCodename: String,
        userPrompt: String,
        assistantReply: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val journalDir = File(workspaceDir, "journal").apply { if (!exists()) mkdirs() }
            val stamp = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .format(java.util.Date())
            val safeSlug = sessionTitle.lowercase(java.util.Locale.US)
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifBlank { "session" }
                .take(28)
            val file = resolveSafeFile("journal/${stamp}_$safeSlug.md")
            val timeLabel = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                .format(java.util.Date())
            val entry = buildString {
                if (!file.exists()) {
                    appendLine("# Icynigma.ai [R.I] Journal — $sessionTitle ($stamp)")
                    appendLine()
                }
                appendLine("### [$timeLabel] You")
                appendLine(userPrompt.trim())
                appendLine()
                appendLine("### [$timeLabel] $crewCodename")
                appendLine(assistantReply.trim())
                appendLine()
                appendLine("---")
                appendLine()
            }
            file.appendText(entry)
            "journal/${file.name}"
        }
    }

    suspend fun exportAnswerToJournal(customName: String?, content: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val journalDir = File(workspaceDir, "journal").apply { if (!exists()) mkdirs() }
                val cleanName = (customName ?: "")
                    .trim()
                    .replace(Regex("[^a-zA-Z0-9._-]+"), "-")
                    .trim('-')
                val base = if (cleanName.isNotBlank()) {
                    cleanName.removeSuffix(".md")
                } else {
                    val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", java.util.Locale.US)
                        .format(java.util.Date())
                    "saved-$stamp"
                }
                val file = resolveSafeFile("journal/$base.md")
                file.writeText(content)
                "Saved answer to rogue_workspace/journal/${file.name}"
            }
        }
}
