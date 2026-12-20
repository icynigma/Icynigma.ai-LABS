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

        return null
    }
}
