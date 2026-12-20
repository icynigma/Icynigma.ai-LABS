package com.example.domain

import com.example.data.local.AiSessionMemoryEntity
import com.example.data.local.AppPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.McpConnectorEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.PromptTemplateEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class WorkspaceExportBundle(
    val accountHandle: String,
    val threads: List<ChatThreadEntity>,
    val messagesByThread: Map<Long, List<ChatMessageEntity>>,
    val memoryFacts: List<MemoryFactEntity>,
    val sessionMemories: List<AiSessionMemoryEntity>,
    val promptTemplates: List<PromptTemplateEntity>,
    val mcpConnectors: List<McpConnectorEntity>,
    val customPersonas: List<CustomCrewPersona>,
    val preferences: AppPreferences,
    val appVersion: String = "1.2.3",
    val exportedAtIso: String = currentUtcIsoTimestamp()
)

private fun currentUtcIsoTimestamp(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date())
}

private fun redactSecret(value: String): String =
    if (value.isBlank()) "" else "[REDACTED]"

/**
 * Serializes the full Icynigma workspace into a formatted JSON backup while
 * redacting secret API keys so exported files are safe to share or archive.
 */
object WorkspaceExportSerializer {
    const val SCHEMA_VERSION = 1

    fun suggestedFileName(dateMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return "icynigma-workspace-backup-${fmt.format(Date(dateMs))}.json"
    }

    fun toJsonString(bundle: WorkspaceExportBundle): String {
        val threadsJson = JSONArray()
        var totalMessages = 0
        bundle.threads.forEach { thread ->
            val threadMsgs = bundle.messagesByThread[thread.id].orEmpty()
            totalMessages += threadMsgs.size
            val msgsJson = JSONArray()
            threadMsgs.forEach { msg ->
                msgsJson.put(
                    JSONObject()
                        .put("id", msg.id)
                        .put("role", msg.role)
                        .put("content", msg.content)
                        .put("providerTag", msg.providerTag ?: JSONObject.NULL)
                        .put("toolTrace", msg.toolTrace ?: JSONObject.NULL)
                        .put("attachmentName", msg.attachmentName ?: JSONObject.NULL)
                        .put("createdAt", msg.createdAt)
                )
            }
            threadsJson.put(
                JSONObject()
                    .put("id", thread.id)
                    .put("title", thread.title)
                    .put("updatedAt", thread.updatedAt)
                    .put("messages", msgsJson)
            )
        }

        val factsJson = JSONArray()
        bundle.memoryFacts.forEach { fact ->
            factsJson.put(
                JSONObject()
                    .put("id", fact.id)
                    .put("accountHandle", fact.accountHandle)
                    .put("category", fact.category)
                    .put("title", fact.title)
                    .put("content", fact.content)
                    .put("isPinned", fact.isPinned)
                    .put("updatedAt", fact.updatedAt)
            )
        }

        val sessionsJson = JSONArray()
        bundle.sessionMemories.forEach { mem ->
            sessionsJson.put(
                JSONObject()
                    .put("id", mem.id)
                    .put("accountHandle", mem.accountHandle)
                    .put("threadId", mem.threadId)
                    .put("sessionTitle", mem.sessionTitle)
                    .put("memoryKey", mem.memoryKey)
                    .put("summary", mem.summary)
                    .put("contextTags", mem.contextTags)
                    .put("importanceScore", mem.importanceScore)
                    .put("isPinned", mem.isPinned)
                    .put("updatedAt", mem.updatedAt)
            )
        }

        val promptsJson = JSONArray()
        bundle.promptTemplates.forEach { tpl ->
            promptsJson.put(
                JSONObject()
                    .put("id", tpl.id)
                    .put("title", tpl.title)
                    .put("category", tpl.category)
                    .put("content", tpl.content)
                    .put("isPreset", tpl.isPreset)
                    .put("updatedAt", tpl.updatedAt)
            )
        }

        val connectorsJson = JSONArray()
        bundle.mcpConnectors.forEach { conn ->
            connectorsJson.put(
                JSONObject()
                    .put("id", conn.id)
                    .put("name", conn.name)
                    .put("endpointUrl", conn.endpointUrl)
                    .put("connectorType", conn.connectorType)
                    .put("discoveredTools", conn.discoveredTools)
                    .put("isEnabled", conn.isEnabled)
            )
        }

        val personasJson = JSONArray()
        bundle.customPersonas.forEach { persona ->
            personasJson.put(
                JSONObject()
                    .put("id", persona.id)
                    .put("codename", persona.codename)
                    .put("role", persona.role)
                    .put("systemPrompt", persona.systemPrompt)
                    .put("model", persona.model)
                    .put("colorHex", persona.colorHex)
                    .put("createdAt", persona.createdAt)
            )
        }

        val p = bundle.preferences
        val sanitizedSettings = JSONObject()
            .put("themePresetId", p.themePresetId)
            .put("selectedModelId", p.selectedModelId)
            .put("fallbackOllamaModel", p.fallbackOllamaModel)
            .put("preferredCloudModel", p.preferredCloudModel)
            .put("ollamaAutoConnect", p.ollamaAutoConnect)
            .put("ollamaBaseUrl", p.ollamaBaseUrl)
            .put("geminiFallbackEnabled", p.geminiFallbackEnabled)
            .put("webSearchEnabled", p.webSearchEnabled)
            .put("voiceAutoSpeak", p.voiceAutoSpeak)
            .put("chatAutoSpeak", p.chatAutoSpeak)
            .put("liveSubtitlesEnabled", p.liveSubtitlesEnabled)
            .put("torRoutingEnabled", p.torRoutingEnabled)
            .put("torSocksPort", p.torSocksPort)
            .put("ttsSpeechRate", p.ttsSpeechRate.toDouble())
            .put("ttsPitch", p.ttsPitch.toDouble())
            .put("ttsVolume", p.ttsVolume.toDouble())
            .put("ttsVoiceName", p.ttsVoiceName)
            .put("soundEffectsEnabled", p.soundEffectsEnabled)
            .put("sfxMasterVolume", p.sfxMasterVolume.toDouble())
            .put("sfxSendMessageEnabled", p.sfxSendMessageEnabled)
            .put("sfxToolEventsEnabled", p.sfxToolEventsEnabled)
            .put("sfxRouteSwitchEnabled", p.sfxRouteSwitchEnabled)
            .put("activeCustomPersonaId", p.activeCustomPersonaId)
            .put("activeUniversalProvider", p.activeUniversalProvider)
            .put("customApiBaseUrl", p.customApiBaseUrl)
            .put("customApiModel", p.customApiModel)
            .put("elevenLabsVoiceId", p.elevenLabsVoiceId)
            .put(
                "apiKeysRedacted",
                JSONObject()
                    .put("elevenLabsApiKey", redactSecret(p.elevenLabsApiKey))
                    .put("openRouterApiKey", redactSecret(p.openRouterApiKey))
                    .put("groqApiKey", redactSecret(p.groqApiKey))
                    .put("googleAiStudioApiKey", redactSecret(p.googleAiStudioApiKey))
                    .put("openAiApiKey", redactSecret(p.openAiApiKey))
                    .put("claudeApiKey", redactSecret(p.claudeApiKey))
                    .put("openCodeApiKey", redactSecret(p.openCodeApiKey))
                    .put("mistralApiKey", redactSecret(p.mistralApiKey))
                    .put("deepSeekApiKey", redactSecret(p.deepSeekApiKey))
                    .put("huggingFaceApiKey", redactSecret(p.huggingFaceApiKey))
                    .put("customApiKey", redactSecret(p.customApiKey))
            )

        val root = JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("platform", "android")
            .put("appName", "Icynigma.ai")
            .put("appVersion", bundle.appVersion)
            .put("exportedAt", bundle.exportedAtIso)
            .put("accountHandle", bundle.accountHandle)
            .put("secretsRedacted", true)
            .put(
                "summary",
                JSONObject()
                    .put("threadsCount", bundle.threads.size)
                    .put("messagesCount", totalMessages)
                    .put("memoryFactsCount", bundle.memoryFacts.size)
                    .put("sessionMemoriesCount", bundle.sessionMemories.size)
                    .put("promptTemplatesCount", bundle.promptTemplates.size)
                    .put("customPersonasCount", bundle.customPersonas.size)
                    .put("mcpConnectorsCount", bundle.mcpConnectors.size)
            )
            .put("threads", threadsJson)
            .put("memoryFacts", factsJson)
            .put("sessionMemories", sessionsJson)
            .put("promptTemplates", promptsJson)
            .put("customCrewPersonas", personasJson)
            .put("mcpConnectors", connectorsJson)
            .put("settings", sanitizedSettings)

        return root.toString(2)
    }
}
