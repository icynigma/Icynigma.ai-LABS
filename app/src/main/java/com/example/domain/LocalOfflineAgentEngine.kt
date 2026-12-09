package com.example.domain

import com.example.data.local.IcynigmaRepository
import com.example.data.local.LociRuntimeState
import com.example.data.local.MemoryFactEntity
import com.example.data.remote.RogueWorkspaceManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.Locale

/**
 * Local Offline AI Agent Engine (derived from Loci's local-first agentic loop):
 * Executes real local tools (Rogue Workspace CRUD, Vault memory read/write,
 * Frostbite Studio BPM/Key maths, attachment snippet & GGUF runtime inspection)
 * when the device is offline or running purely on the loaded `inomokgoko` local model.
 */
class LocalOfflineAgentEngine(
    private val repository: IcynigmaRepository,
    private val rogueWorkspace: RogueWorkspaceManager
) {
    fun streamOfflineAgentResponse(
        crew: CrewMember,
        userPrompt: String,
        lociState: LociRuntimeState,
        vaultMemories: List<String>,
        attachment: PendingAttachment?,
        isImeSignedIn: Boolean,
        isFullDuplexVoiceMode: Boolean
    ): Flow<String> = flow {
        val reply = executeOfflineAgentTurn(
            crew = crew,
            userPrompt = userPrompt,
            lociState = lociState,
            vaultMemories = vaultMemories,
            attachment = attachment,
            isImeSignedIn = isImeSignedIn,
            isFullDuplexVoiceMode = isFullDuplexVoiceMode
        )

        // Emit word-group deltas cleanly for reactive UI & incremental TTS sentence streaming
        val tokens = reply.split(Regex("(?<=\\s)"))
        for (chunk in tokens) {
            if (chunk.isNotEmpty()) {
                emit(chunk)
                if (!isFullDuplexVoiceMode) {
                    delay(6L)
                }
            }
        }
    }

    suspend fun executeOfflineAgentTurn(
        crew: CrewMember,
        userPrompt: String,
        lociState: LociRuntimeState,
        vaultMemories: List<String>,
        attachment: PendingAttachment?,
        isImeSignedIn: Boolean,
        isFullDuplexVoiceMode: Boolean
    ): String {
        val trimmed = userPrompt.trim()
        val lower = trimmed.lowercase(Locale.US)
        val modelLabel = lociState.loadedModelLabel

        // 1. Execute real offline agentic tools first when intent matches
        val toolOutcome = maybeRunOfflineAgentTool(
            trimmed = trimmed,
            lower = lower,
            isImeSignedIn = isImeSignedIn,
            lociState = lociState
        )

        // 2. Spoken Full-Duplex concise format (no markdown clutter)
        if (isFullDuplexVoiceMode) {
            return buildString {
                if (toolOutcome != null) {
                    append(toolOutcome.spokenSummary)
                } else {
                    append(
                        buildCrewOfflineVoiceReply(
                            crew = crew,
                            prompt = trimmed,
                            lower = lower,
                            modelLabel = modelLabel,
                            vaultMemories = vaultMemories,
                            attachment = attachment
                        )
                    )
                }
            }.trim()
        }

        // 3. Full structured Chat response backed by local tools + Vault + Loaded Model
        return buildString {
            appendLine("**${crew.codename} • Local Offline Agent (`$modelLabel`)**")
            appendLine()

            if (toolOutcome != null) {
                appendLine(toolOutcome.markdownBody)
                appendLine()
            }

            if (attachment != null) {
                if (attachment.isImage) {
                    appendLine("**Visible / Payload Check (${attachment.displayName}):**")
                    appendLine("- Attached image frame queued for `THE EYE` (`${lociState.loadedModelId}`).")
                    appendLine("- No cloud or local vision daemon reachable right now; offline mode verified payload availability cleanly.")
                } else if (!attachment.textSnippet.isNullOrBlank()) {
                    val lines = attachment.textSnippet.lines().filter { it.isNotBlank() }
                    appendLine("**Local Document Analysis (${attachment.displayName} — ${lines.size} lines):**")
                    lines.take(4).forEach { line ->
                        appendLine("- ${line.take(140)}")
                    }
                }
                appendLine()
            }

            if (toolOutcome == null) {
                appendLine(
                    buildCrewOfflineMarkdownReply(
                        crew = crew,
                        prompt = trimmed,
                        lower = lower,
                        lociState = lociState,
                        vaultMemories = vaultMemories
                    )
                )
            }
        }.trim()
    }

    private data class OfflineToolOutcome(
        val markdownBody: String,
        val spokenSummary: String
    )

    private suspend fun maybeRunOfflineAgentTool(
        trimmed: String,
        lower: String,
        isImeSignedIn: Boolean,
        lociState: LociRuntimeState
    ): OfflineToolOutcome? {
        // Studio BPM intent inside natural language
        val bpmMatch = Regex("(\\d{2,3}(?:\\.\\d+)?)\\s*bpm", RegexOption.IGNORE_CASE).find(trimmed)
        if (bpmMatch != null || (lower.contains("bpm") && lower.contains("delay"))) {
            val bpm = bpmMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 113.0
            val report = FrostbiteStudio.analyzeBpm(bpm)
            return OfflineToolOutcome(
                markdownBody = report,
                spokenSummary = "Offline Studio calculated timing for ${bpm.toInt()} BPM. One beat is ${String.format(Locale.US, "%.1f", 60000.0 / bpm)} milliseconds."
            )
        }

        // Studio Key / Chord intent inside natural language
        val keyMatch = Regex("\\b([A-Ga-g][#b]?)\\s+(minor|major|min|maj)\\b", RegexOption.IGNORE_CASE).find(trimmed)
        if (keyMatch != null && (lower.contains("key") || lower.contains("chord") || lower.contains("scale") || lower.contains("amapiano") || lower.contains("beat"))) {
            val query = "${keyMatch.groupValues[1]} ${keyMatch.groupValues[2]}"
            val report = FrostbiteStudio.analyzeKey(query)
            return OfflineToolOutcome(
                markdownBody = report,
                spokenSummary = "Offline Studio mapped $query with scale notes and diatonic chord progressions."
            )
        }

        // Vault Remember intent (signed-in IME)
        if (isImeSignedIn && (lower.startsWith("remember that ") || lower.startsWith("remember: ") || lower.startsWith("save memory "))) {
            val content = trimmed
                .replace(Regex("^(remember that|remember:|save memory)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            if (content.isNotBlank()) {
                val id = repository.saveMemoryFact(
                    MemoryFactEntity(
                        category = "Offline Agent",
                        title = content.take(40),
                        content = content,
                        isPinned = true
                    )
                )
                return OfflineToolOutcome(
                    markdownBody = "**Vault Agent Tool:** Saved persistent memory **#$id** offline (`\"$content\"`).",
                    spokenSummary = "Saved that to your Vault memory offline."
                )
            }
        }

        // Rogue Workspace List Files intent (signed-in IME)
        if (isImeSignedIn && ((lower.contains("list") || lower.contains("show")) &&
                (lower.contains("workspace") || lower.contains("rogue file") || lower.contains("journal")))
        ) {
            val files = rogueWorkspace.listFiles()
            val body = if (files.isEmpty()) {
                "Rogue Workspace is empty."
            } else {
                buildString {
                    appendLine("**Rogue Workspace Files (${files.size}):**")
                    files.take(12).forEach { f ->
                        appendLine("- `${f.name}` (${f.sizeBytes} bytes)")
                    }
                }
            }
            return OfflineToolOutcome(
                markdownBody = body,
                spokenSummary = "You have ${files.size} files in your offline Rogue Workspace."
            )
        }

        // Rogue Workspace Create/Write file intent (signed-in IME): e.g. "create file test.md with content hello"
        val createMatch = Regex(
            "(?:create|write|save)\\s+(?:a\\s+)?(?:file|note)\\s+([a-zA-Z0-9._/-]+)\\s*(?:with|containing|:)?\\s*(.+)?",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        if (isImeSignedIn && createMatch != null) {
            val fileName = createMatch.groupValues[1].trim()
            val content = createMatch.groupValues.getOrNull(2)?.trim().orEmpty()
                .ifBlank { "Created offline by Icynigma Local Agent (${lociState.loadedModelId})." }
            val res = rogueWorkspace.createOrUpdateFile(fileName, content)
            val msg = res.getOrElse { "Workspace error: ${it.message}" }
            return OfflineToolOutcome(
                markdownBody = "**Rogue Workspace Agent Tool:** $msg",
                spokenSummary = msg
            )
        }

        // Rogue Workspace Read file intent (signed-in IME)
        val readMatch = Regex("(?:read|open)\\s+(?:file\\s+)?([a-zA-Z0-9._/-]+\\.md|[a-zA-Z0-9._/-]+\\.txt)", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (isImeSignedIn && readMatch != null) {
            val fileName = readMatch.groupValues[1].trim()
            val res = rogueWorkspace.readFile(fileName)
            val msg = res.fold(
                onSuccess = { "**Rogue Workspace Read (`$fileName`):**\n```text\n${it.take(1_200)}\n```" },
                onFailure = { "Could not read `$fileName`: ${it.message}" }
            )
            return OfflineToolOutcome(
                markdownBody = msg,
                spokenSummary = if (res.isSuccess) "Read $fileName from your Rogue Workspace." else "File $fileName was not found."
            )
        }

        // Hardware / Local Model Status inspection intent
        if (lower.contains("local model") || lower.contains("loci") || lower.contains("offline status") || lower.contains("ram")) {
            val hw = lociState.hardware
            val loadedList = lociState.models.filter { it.status == LociModelStatus.LOADED || it.status == LociModelStatus.READY_ON_DISK }
            val body = buildString {
                appendLine("**Loci Local Agent Runtime:**")
                appendLine("- **Active Loaded Model:** `${lociState.loadedModelLabel}`")
                appendLine("- **Hardware Profile:** ${hw.totalRamMb} MB RAM (${hw.availableRamMb} MB free) • ${hw.cpuCores} cores • Quant `${hw.recommendedQuant}`")
                appendLine("- **Default Inomokgoko Catalog:** ${lociState.models.count { it.spec.isInomokgokoDefault }} crew models ready (`${IcynigmaDefaults.DEFAULT_PRIMARY_MODEL}` default)")
                append("- **Downloaded / Active On Disk:** ${loadedList.joinToString { it.spec.id }}")
            }
            return OfflineToolOutcome(
                markdownBody = body,
                spokenSummary = "Loci offline runtime is running ${lociState.loadedModelId} with ${hw.availableRamMb} megabytes of free memory."
            )
        }

        return null
    }

    private fun buildCrewOfflineMarkdownReply(
        crew: CrewMember,
        prompt: String,
        lower: String,
        lociState: LociRuntimeState,
        vaultMemories: List<String>
    ): String = buildString {
        when (crew) {
            CrewMember.ORACLE -> {
                appendLine("Direct perspective (Offline Synthesis via `${lociState.loadedModelId}`):")
                appendLine("- **Core Signal:** Examining \"$prompt\" from first principles and systemic cause-and-effect.")
                appendLine("- **Grounded Context:** ${if (vaultMemories.isNotEmpty()) "Anchored with ${vaultMemories.size} recalled Vault memories." else "Operating purely on local R.I reasoning without unverified network claims."}")
            }
            CrewMember.ROGUE -> {
                appendLine("Tactical Offline Dispatch (`${lociState.loadedModelId}`):")
                appendLine("1. **Immediate Action:** Focus \"$prompt\" into one concrete deliverable you can execute right now.")
                appendLine("2. **Local Workspace:** Say `create file plan.md with <notes>` or use `/save` to store outputs offline.")
                appendLine("3. **Offline Integrity:** Cloud web search is offline; all reasoning and storage remain strictly on-device.")
            }
            CrewMember.FORGE -> {
                appendLine("Engineering Local Analysis (`${lociState.loadedModelId}`):")
                appendLine("- **Target:** `$prompt`")
                appendLine("- **Checklist:** Validate input boundaries, keep storage operations on `Dispatchers.IO`, avoid blocking main thread, and verify behavior with offline Robolectric tests.")
                if (lower.contains("kotlin") || lower.contains("android")) {
                    appendLine("- **Note:** Offline Forge mode ready — run `/doctor` to inspect local Ollama & Loci GGUF bindings.")
                }
            }
            CrewMember.EYE -> {
                appendLine("Visual Specialist Offline Report (`${lociState.loadedModelId}`):")
                appendLine("- **Observation:** Ready to inspect captured CameraX frames or local gallery attachments.")
                appendLine("- **Offline Note:** Pull `inomokgoko/icynigma-ri-vision:2.1` in local Ollama or attach a crisp frame to evaluate contrast, framing, and layout locally.")
            }
            CrewMember.PULSE -> {
                appendLine("Studio Offline Blueprint (`${lociState.loadedModelId}`):")
                appendLine("Genre: Amapiano / Afro-Trap | BPM: 113 | Key: F minor | Drums: Shaker pocket + syncopated rimshot | Bass: Log drum glide on beats 1 & 4 | Melody: Warm Rhodes 7th stabs | Vibe: Midnight frost.")
                appendLine("- Tip: Run `/bpm 113` or `/key F minor` anytime for exact offline timing and chord tables.")
            }
        }
        if (vaultMemories.isNotEmpty()) {
            appendLine()
            appendLine("**Recalled Vault Context (${vaultMemories.size}):**")
            vaultMemories.take(3).forEach { mem -> appendLine("- ${mem.take(120)}") }
        }
    }

    private fun buildCrewOfflineVoiceReply(
        crew: CrewMember,
        prompt: String,
        lower: String,
        modelLabel: String,
        vaultMemories: List<String>,
        attachment: PendingAttachment?
    ): String {
        if (attachment?.isImage == true) {
            return "I received your image ${attachment.displayName} via $modelLabel. Offline vision daemon is standby, so frame capture is saved locally for inspection."
        }
        if (lower.contains("hello") || lower.contains("hi") || lower.contains("hey")) {
            return "Icynigma offline agent is ready on ${crew.codename} using $modelLabel. Everything works locally, including your Vault, Studio timing tools, and workspace files."
        }
        val memoryHint = if (vaultMemories.isNotEmpty()) " Recalled ${vaultMemories.size} local memories for context." else ""
        return when (crew) {
            CrewMember.ORACLE -> "Speaking offline as The Oracle on $modelLabel. Looking at $prompt from first principles, break the problem into proven facts versus assumptions.$memoryHint"
            CrewMember.ROGUE -> "The Rogue online offline. For $prompt, pick the highest-leverage next step first and lock it into your Rogue Workspace.$memoryHint"
            CrewMember.FORGE -> "The Forge here on $modelLabel. Keep the implementation modular, handle offline errors explicitly, and validate edge cases locally.$memoryHint"
            CrewMember.EYE -> "The Eye reporting offline. Framing, contrast, and clean visual hierarchy matter most; connect a local vision model for deep pixel critique."
            CrewMember.PULSE -> "The Pulse locked in offline. Try 113 BPM in F minor with a tight log drum pocket and clean low-end headroom.$memoryHint"
        }
    }
}
