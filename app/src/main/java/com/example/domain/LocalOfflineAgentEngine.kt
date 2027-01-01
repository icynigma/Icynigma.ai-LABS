package com.example.domain

import com.example.data.local.IcynigmaRepository
import com.example.data.local.LociRuntimeState
import com.example.data.local.MemoryFactEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.Locale

/**
 * Handles deterministic on-device utility actions (Studio BPM/Key math, explicit Vault save)
 * without generating canned fallback essays when AI backends are unreachable.
 */
class LocalOfflineAgentEngine(
    private val repository: IcynigmaRepository
) {
    fun streamOfflineToolOnly(
        userPrompt: String,
        lociState: LociRuntimeState,
        accountHandle: String,
        isFullDuplexVoiceMode: Boolean
    ): Flow<String> = flow {
        val outcome = maybeRunOfflineAgentTool(
            trimmed = userPrompt.trim(),
            lower = userPrompt.trim().lowercase(Locale.US),
            accountHandle = accountHandle,
            lociState = lociState
        ) ?: return@flow

        val reply = if (isFullDuplexVoiceMode) outcome.spokenSummary else outcome.markdownBody
        val tokens = reply.split(Regex("(?<=\\s)"))
        for (chunk in tokens) {
            if (chunk.isNotEmpty()) {
                emit(chunk)
                if (!isFullDuplexVoiceMode) delay(6L)
            }
        }
    }

    suspend fun tryDeterministicToolReply(
        userPrompt: String,
        lociState: LociRuntimeState,
        accountHandle: String,
        isFullDuplexVoiceMode: Boolean
    ): String? {
        val outcome = maybeRunOfflineAgentTool(
            trimmed = userPrompt.trim(),
            lower = userPrompt.trim().lowercase(Locale.US),
            accountHandle = accountHandle,
            lociState = lociState
        ) ?: return null
        return if (isFullDuplexVoiceMode) outcome.spokenSummary else outcome.markdownBody
    }

    private data class OfflineToolOutcome(
        val markdownBody: String,
        val spokenSummary: String
    )

    private suspend fun maybeRunOfflineAgentTool(
        trimmed: String,
        lower: String,
        accountHandle: String,
        lociState: LociRuntimeState
    ): OfflineToolOutcome? {
        if (lower.startsWith("remember that ") || lower.startsWith("remember: ") || lower.startsWith("save memory ")) {
            val content = trimmed
                .replace(Regex("^(remember that|remember:|save memory)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            if (content.isNotBlank()) {
                repository.saveMemoryFact(
                    MemoryFactEntity(
                        accountHandle = accountHandle.trim().lowercase().ifBlank { "guest" },
                        category = "User Memory",
                        title = content.take(40),
                        content = content,
                        isPinned = false
                    )
                )
                return OfflineToolOutcome(
                    markdownBody = "Saved to your personal memory: *\"$content\"*",
                    spokenSummary = "Saved that to your personal memory."
                )
            }
        }

        val bpmMatch = Regex("(\\d{2,3}(?:\\.\\d+)?)\\s*bpm", RegexOption.IGNORE_CASE).find(trimmed)
        if (bpmMatch != null || (lower.contains("bpm") && lower.contains("delay"))) {
            val bpm = bpmMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 113.0
            val report = FrostbiteStudio.analyzeBpm(bpm)
            return OfflineToolOutcome(
                markdownBody = report,
                spokenSummary = "Studio calculated timing for ${bpm.toInt()} BPM. One beat is ${String.format(Locale.US, "%.1f", 60000.0 / bpm)} milliseconds."
            )
        }

        val keyMatch = Regex("\\b([A-Ga-g][#b]?)\\s+(minor|major|min|maj)\\b", RegexOption.IGNORE_CASE).find(trimmed)
        if (keyMatch != null && (lower.contains("key") || lower.contains("chord") || lower.contains("scale"))) {
            val query = "${keyMatch.groupValues[1]} ${keyMatch.groupValues[2]}"
            val report = FrostbiteStudio.analyzeKey(query)
            return OfflineToolOutcome(
                markdownBody = report,
                spokenSummary = "Mapped $query with scale notes and diatonic chord progressions."
            )
        }

        if (lower in setOf("my memories", "show memories", "list memories", "what do you remember", "memories") ||
            lower.contains("recall memories") || lower.contains("show my memory")
        ) {
            val normalizedAccount = accountHandle.trim().lowercase(Locale.US).ifBlank { "guest" }
            val facts = repository.getFactsForAccountSnapshot(normalizedAccount)
            val body = if (facts.isEmpty()) {
                "Your on-device Vault memory is empty right now. Use `remember that <fact>` or `/remember <fact>` to save notes locally."
            } else {
                buildString {
                    appendLine("## LOCAL VAULT MEMORIES (${facts.size})")
                    facts.take(12).forEach { f ->
                        appendLine("- **${f.title}**: ${f.content}")
                    }
                }.trim()
            }
            return OfflineToolOutcome(
                markdownBody = body,
                spokenSummary = if (facts.isEmpty()) {
                    "Your local vault memory is empty right now."
                } else {
                    "You have ${facts.size} saved memories in your local vault."
                }
            )
        }

        if (lower in setOf("time", "date", "what time is it", "what is the time", "what is today's date", "today's date")) {
            val now = java.util.Date()
            val fmt = java.text.SimpleDateFormat("EEE, dd MMM yyyy • HH:mm", Locale.US)
            val formatted = fmt.format(now)
            return OfflineToolOutcome(
                markdownBody = "**Local Device Time:** $formatted",
                spokenSummary = "It is $formatted on this device."
            )
        }

        if (lower.contains("offline status") || lower.contains("ollama status") ||
            lower.contains("termux status") || lower.contains("what can you do offline") ||
            lower == "offline help" || lower == "help offline"
        ) {
            val modelLabel = lociState.loadedModelId.ifBlank { "none loaded" }
            val body = buildString {
                appendLine("## OFFLINE COMPANION STATUS")
                appendLine("- **Active Local Profile:** `$modelLabel`")
                appendLine("- **Works Without Ollama / Termux:** Yes — online turns route automatically through Cloud AI, and local utilities work completely offline.")
                appendLine("- **Available Offline Tools:**")
                appendLine("  - Studio tempo math: e.g. `113 bpm` or `/bpm 128`")
                appendLine("  - Key & chord guide: e.g. `F minor scale` or `/key A minor`")
                appendLine("  - Local Vault memory: `remember that ...`, `my memories`, `/remember`, `/memories`, `/forget <id>`")
                appendLine("  - Device clock & threads: `what time is it`, `/new`, `/tap`")
            }.trim()
            return OfflineToolOutcome(
                markdownBody = body,
                spokenSummary = "Local offline tools are ready. You can run BPM timing, key and chord lookup, memory vault commands, or reconnect online for cloud AI."
            )
        }

        return null
    }
}
