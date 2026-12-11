package com.example.data.remote

import com.example.data.local.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

data class UniversalProviderSpec(
    val id: String,
    val displayName: String,
    val defaultModel: String,
    val endpointHint: String,
    val tagline: String
)

data class RecommendedConnectorSpec(
    val id: String,
    val title: String,
    val category: String, // "API" | "MCP" | "Skill" | "Tool"
    val description: String,
    val providerId: String? = null,
    val mcpName: String? = null,
    val mcpUrl: String? = null,
    val mcpTools: String? = null
)

object UniversalCatalog {
    val providers: List<UniversalProviderSpec> = listOf(
        UniversalProviderSpec("auto", "Auto", "Hybrid Smart Route", "Automatic", "Uses your dropped-in keys, local servers, or cloud fallback automatically"),
        UniversalProviderSpec("google_ai_studio", "Google AI Studio", "gemini-2.5-flash", "generativelanguage.googleapis.com", "Gemini API key from Google AI Studio"),
        UniversalProviderSpec("openai", "ChatGPT / OpenAI", "gpt-4o-mini", "api.openai.com/v1", "Official OpenAI ChatGPT & GPT-4o APIs"),
        UniversalProviderSpec("claude", "Claude", "claude-sonnet-4-20250514", "api.anthropic.com/v1", "Anthropic Claude Messages API"),
        UniversalProviderSpec("claude_code", "Claude Code", "claude-sonnet-4-20250514", "api.anthropic.com/v1", "Anthropic Claude tuned for coding & diffs"),
        UniversalProviderSpec("opencode", "Open Code", "claude-sonnet-4", "opencode.ai/zen/v1", "OpenCode multi-model coding gateway"),
        UniversalProviderSpec("mistral", "Mistral", "mistral-small-latest", "api.mistral.ai/v1", "Mistral AI fast reasoning & chat API"),
        UniversalProviderSpec("deepseek", "DeepSeek", "deepseek-chat", "api.deepseek.com", "DeepSeek V3 / R1 API"),
        UniversalProviderSpec("huggingface", "Hugging Face", "Qwen/Qwen2.5-72B-Instruct", "router.huggingface.co/v1", "Hugging Face Inference Router API"),
        UniversalProviderSpec("openrouter", "OpenRouter", "deepseek/deepseek-r1:free", "openrouter.ai/api/v1", "Unified gateway across 200+ worker models"),
        UniversalProviderSpec("groq", "Groq", "llama-3.3-70b-versatile", "api.groq.com/openai/v1", "Ultra-fast LPU inference API"),
        UniversalProviderSpec("custom", "Custom / llama-server", "local-gguf", "Custom OpenAI Base URL", "Drop in any website API URL or local llama-server endpoint")
    )

    val recommendations: List<RecommendedConnectorSpec> = listOf(
        RecommendedConnectorSpec(
            id = "rec_openrouter",
            title = "OpenRouter Free Workers",
            category = "API",
            description = "Single API key for DeepSeek R1, Llama 3.3 70B, Qwen 2.5, and Claude/GPT workers.",
            providerId = "openrouter"
        ),
        RecommendedConnectorSpec(
            id = "rec_aistudio",
            title = "Google AI Studio",
            category = "API",
            description = "Fast multimodal Gemini models with generous free tier & vision support.",
            providerId = "google_ai_studio"
        ),
        RecommendedConnectorSpec(
            id = "rec_deepseek",
            title = "DeepSeek API",
            category = "API",
            description = "Low-cost coding & reasoning API with strong technical precision.",
            providerId = "deepseek"
        ),
        RecommendedConnectorSpec(
            id = "rec_claude_code",
            title = "Claude Code & Open Code",
            category = "API",
            description = "Dedicated software architecture, debugging, and patch synthesis.",
            providerId = "claude_code"
        ),
        RecommendedConnectorSpec(
            id = "rec_github_mcp",
            title = "GitHub Repo MCP",
            category = "MCP",
            description = "Inspect repositories, issues, and commits directly over Model Context Protocol.",
            mcpName = "GitHub Repo MCP",
            mcpUrl = "http://127.0.0.1:3002/mcp/github",
            mcpTools = "github_search_repos, github_read_file, github_list_prs"
        ),
        RecommendedConnectorSpec(
            id = "rec_filesystem_mcp",
            title = "Linux Shell & Filesystem MCP",
            category = "MCP",
            description = "Expose your local Linux terminal workspace and local scripts to AI tools.",
            mcpName = "Linux Workspace MCP",
            mcpUrl = "http://127.0.0.1:3003/mcp/fs",
            mcpTools = "fs_list_dir, fs_read_file, shell_status"
        ),
        RecommendedConnectorSpec(
            id = "rec_memory_skill",
            title = "Clean-Slate Personal Memory Skill",
            category = "Skill",
            description = "Learns your preferences, writing tone, and workflow organically across chats."
        ),
        RecommendedConnectorSpec(
            id = "rec_linux_llama_tool",
            title = "Local Ollama / llama-server / Tor",
            category = "Tool",
            description = "Run local AI servers or route traffic privately via Tor inside the Linux Terminal."
        )
    )

    private fun resolveGoogleKey(prefs: AppPreferences): String =
        prefs.googleAiStudioApiKey.ifBlank {
            runCatching { com.example.BuildConfig.GOOGLE_AI_STUDIO_API_KEY }.getOrDefault("")
        }

    private fun resolveOpenAiKey(prefs: AppPreferences): String =
        prefs.openAiApiKey.ifBlank { runCatching { com.example.BuildConfig.OPENAI_API_KEY }.getOrDefault("") }

    private fun resolveClaudeKey(prefs: AppPreferences): String =
        prefs.claudeApiKey.ifBlank { runCatching { com.example.BuildConfig.CLAUDE_API_KEY }.getOrDefault("") }

    private fun resolveOpenCodeKey(prefs: AppPreferences): String =
        prefs.openCodeApiKey.ifBlank { runCatching { com.example.BuildConfig.OPENCODE_API_KEY }.getOrDefault("") }

    private fun resolveMistralKey(prefs: AppPreferences): String =
        prefs.mistralApiKey.ifBlank { runCatching { com.example.BuildConfig.MISTRAL_API_KEY }.getOrDefault("") }

    private fun resolveDeepSeekKey(prefs: AppPreferences): String =
        prefs.deepSeekApiKey.ifBlank { runCatching { com.example.BuildConfig.DEEPSEEK_API_KEY }.getOrDefault("") }

    private fun resolveHuggingFaceKey(prefs: AppPreferences): String =
        prefs.huggingFaceApiKey.ifBlank { runCatching { com.example.BuildConfig.HUGGINGFACE_API_KEY }.getOrDefault("") }

    private fun resolveOpenRouterKey(prefs: AppPreferences): String =
        prefs.openRouterApiKey.ifBlank { runCatching { com.example.BuildConfig.OPENROUTER_API_KEY }.getOrDefault("") }

    private fun resolveGroqKey(prefs: AppPreferences): String =
        prefs.groqApiKey.ifBlank { runCatching { com.example.BuildConfig.GROQ_API_KEY }.getOrDefault("") }

    private fun resolveCustomKey(prefs: AppPreferences): String =
        prefs.customApiKey.ifBlank { runCatching { com.example.BuildConfig.CUSTOM_API_KEY }.getOrDefault("") }

    private fun resolveCustomBaseUrl(prefs: AppPreferences): String =
        prefs.customApiBaseUrl.ifBlank { runCatching { com.example.BuildConfig.CUSTOM_API_BASE_URL }.getOrDefault("") }

    fun hasAnyDropInCredentials(prefs: AppPreferences): Boolean {
        return resolveGoogleKey(prefs).isNotBlank() ||
            resolveOpenAiKey(prefs).isNotBlank() ||
            resolveClaudeKey(prefs).isNotBlank() ||
            resolveOpenCodeKey(prefs).isNotBlank() ||
            resolveMistralKey(prefs).isNotBlank() ||
            resolveDeepSeekKey(prefs).isNotBlank() ||
            resolveHuggingFaceKey(prefs).isNotBlank() ||
            resolveOpenRouterKey(prefs).isNotBlank() ||
            resolveGroqKey(prefs).isNotBlank() ||
            resolveCustomBaseUrl(prefs).isNotBlank()
    }
}

/**
 * Streams chat completions from user-supplied drop-in APIs:
 * Google AI Studio (Gemini), ChatGPT (OpenAI), Claude / Claude Code (Anthropic),
 * Open Code, Mistral, DeepSeek, Hugging Face, OpenRouter, Groq, or any custom
 * OpenAI-compatible URL (including local llama-server).
 */
class UniversalLlmClient {
    private val httpClient = AppNetworkProxy.buildClient(
        connectTimeoutMs = 12_000L,
        readTimeoutMs = 45_000L,
        writeTimeoutMs = 20_000L
    )

    data class ResolvedTarget(
        val providerId: String,
        val displayLabel: String
    )

    private fun resolveGoogleKey(prefs: AppPreferences): String =
        prefs.googleAiStudioApiKey.ifBlank {
            runCatching { com.example.BuildConfig.GOOGLE_AI_STUDIO_API_KEY }.getOrDefault("")
        }

    private fun resolveOpenAiKey(prefs: AppPreferences): String =
        prefs.openAiApiKey.ifBlank { runCatching { com.example.BuildConfig.OPENAI_API_KEY }.getOrDefault("") }

    private fun resolveClaudeKey(prefs: AppPreferences): String =
        prefs.claudeApiKey.ifBlank { runCatching { com.example.BuildConfig.CLAUDE_API_KEY }.getOrDefault("") }

    private fun resolveOpenCodeKey(prefs: AppPreferences): String =
        prefs.openCodeApiKey.ifBlank { runCatching { com.example.BuildConfig.OPENCODE_API_KEY }.getOrDefault("") }

    private fun resolveMistralKey(prefs: AppPreferences): String =
        prefs.mistralApiKey.ifBlank { runCatching { com.example.BuildConfig.MISTRAL_API_KEY }.getOrDefault("") }

    private fun resolveDeepSeekKey(prefs: AppPreferences): String =
        prefs.deepSeekApiKey.ifBlank { runCatching { com.example.BuildConfig.DEEPSEEK_API_KEY }.getOrDefault("") }

    private fun resolveHuggingFaceKey(prefs: AppPreferences): String =
        prefs.huggingFaceApiKey.ifBlank { runCatching { com.example.BuildConfig.HUGGINGFACE_API_KEY }.getOrDefault("") }

    private fun resolveOpenRouterKey(prefs: AppPreferences): String =
        prefs.openRouterApiKey.ifBlank { runCatching { com.example.BuildConfig.OPENROUTER_API_KEY }.getOrDefault("") }

    private fun resolveGroqKey(prefs: AppPreferences): String =
        prefs.groqApiKey.ifBlank { runCatching { com.example.BuildConfig.GROQ_API_KEY }.getOrDefault("") }

    private fun resolveCustomKey(prefs: AppPreferences): String =
        prefs.customApiKey.ifBlank { runCatching { com.example.BuildConfig.CUSTOM_API_KEY }.getOrDefault("") }

    private fun resolveCustomBaseUrl(prefs: AppPreferences): String =
        prefs.customApiBaseUrl.ifBlank { runCatching { com.example.BuildConfig.CUSTOM_API_BASE_URL }.getOrDefault("") }

    fun resolveActiveTarget(prefs: AppPreferences): ResolvedTarget? {
        val selected = prefs.activeUniversalProvider.trim().lowercase(Locale.US)
        if (selected != "auto" && selected.isNotBlank()) {
            return if (hasCredentialsForProvider(selected, prefs)) {
                val label = UniversalCatalog.providers.firstOrNull { it.id == selected }?.displayName ?: selected
                ResolvedTarget(selected, label)
            } else {
                null
            }
        }

        val priorityOrder = listOf(
            "custom",
            "google_ai_studio",
            "openai",
            "claude",
            "claude_code",
            "opencode",
            "deepseek",
            "mistral",
            "huggingface"
        )
        for (pid in priorityOrder) {
            if (hasCredentialsForProvider(pid, prefs)) {
                val label = UniversalCatalog.providers.firstOrNull { it.id == pid }?.displayName ?: pid
                return ResolvedTarget(pid, label)
            }
        }
        return null
    }

    fun hasCredentialsForProvider(providerId: String, prefs: AppPreferences): Boolean {
        return when (providerId.lowercase(Locale.US)) {
            "google_ai_studio" -> resolveGoogleKey(prefs).isNotBlank()
            "openai" -> resolveOpenAiKey(prefs).isNotBlank()
            "claude", "claude_code" -> resolveClaudeKey(prefs).isNotBlank()
            "opencode" -> resolveOpenCodeKey(prefs).isNotBlank()
            "mistral" -> resolveMistralKey(prefs).isNotBlank()
            "deepseek" -> resolveDeepSeekKey(prefs).isNotBlank()
            "huggingface" -> resolveHuggingFaceKey(prefs).isNotBlank()
            "openrouter" -> resolveOpenRouterKey(prefs).isNotBlank()
            "groq" -> resolveGroqKey(prefs).isNotBlank()
            "custom" -> resolveCustomBaseUrl(prefs).isNotBlank()
            else -> false
        }
    }

    fun streamChat(
        providerId: String,
        prefs: AppPreferences,
        systemPrompt: String,
        turns: List<OllamaChatTurn>,
        preferredModelOverride: String = ""
    ): Flow<String> = flow {
        when (providerId.lowercase(Locale.US)) {
            "google_ai_studio" -> {
                val model = preferredModelOverride.ifBlank { "gemini-2.5-flash" }
                streamGoogleAiStudio(resolveGoogleKey(prefs), model, systemPrompt, turns).collect { emit(it) }
            }
            "claude", "claude_code" -> {
                val model = preferredModelOverride.ifBlank { "claude-sonnet-4-20250514" }
                val effectiveSys = if (providerId == "claude_code") {
                    "$systemPrompt\nFocus cleanly on practical code, patches, and shell verification."
                } else {
                    systemPrompt
                }
                streamAnthropicClaude(resolveClaudeKey(prefs), model, effectiveSys, turns).collect { emit(it) }
            }
            "openai" -> streamOpenAiCompatible(
                endpointUrl = "https://api.openai.com/v1/chat/completions",
                apiKey = resolveOpenAiKey(prefs),
                modelId = preferredModelOverride.ifBlank { "gpt-4o-mini" },
                turns = turns
            ).collect { emit(it) }
            "opencode" -> streamOpenAiCompatible(
                endpointUrl = "https://opencode.ai/zen/v1/chat/completions",
                apiKey = resolveOpenCodeKey(prefs),
                modelId = preferredModelOverride.ifBlank { "claude-sonnet-4" },
                turns = turns
            ).collect { emit(it) }
            "mistral" -> streamOpenAiCompatible(
                endpointUrl = "https://api.mistral.ai/v1/chat/completions",
                apiKey = resolveMistralKey(prefs),
                modelId = preferredModelOverride.ifBlank { "mistral-small-latest" },
                turns = turns
            ).collect { emit(it) }
            "deepseek" -> streamOpenAiCompatible(
                endpointUrl = "https://api.deepseek.com/chat/completions",
                apiKey = resolveDeepSeekKey(prefs),
                modelId = preferredModelOverride.ifBlank { "deepseek-chat" },
                turns = turns
            ).collect { emit(it) }
            "huggingface" -> streamOpenAiCompatible(
                endpointUrl = "https://router.huggingface.co/v1/chat/completions",
                apiKey = resolveHuggingFaceKey(prefs),
                modelId = preferredModelOverride.ifBlank { "Qwen/Qwen2.5-72B-Instruct" },
                turns = turns
            ).collect { emit(it) }
            "openrouter" -> streamOpenAiCompatible(
                endpointUrl = "https://openrouter.ai/api/v1/chat/completions",
                apiKey = resolveOpenRouterKey(prefs),
                modelId = preferredModelOverride.ifBlank { "deepseek/deepseek-r1:free" },
                turns = turns,
                extraHeaders = mapOf(
                    "HTTP-Referer" to "https://icynigma.ai",
                    "X-Title" to "Icynigma.ai"
                )
            ).collect { emit(it) }
            "groq" -> streamOpenAiCompatible(
                endpointUrl = "https://api.groq.com/openai/v1/chat/completions",
                apiKey = resolveGroqKey(prefs),
                modelId = preferredModelOverride.ifBlank { "llama-3.3-70b-versatile" },
                turns = turns
            ).collect { emit(it) }
            "custom" -> {
                val base = normalizeOpenAiEndpoint(resolveCustomBaseUrl(prefs))
                val model = prefs.customApiModel.ifBlank { "local-gguf" }
                streamOpenAiCompatible(
                    endpointUrl = base,
                    apiKey = resolveCustomKey(prefs),
                    modelId = model,
                    turns = turns
                ).collect { emit(it) }
            }
            else -> throw IllegalStateException("Unsupported provider: $providerId")
        }
    }.flowOn(Dispatchers.IO)

    private fun streamOpenAiCompatible(
        endpointUrl: String,
        apiKey: String,
        modelId: String,
        turns: List<OllamaChatTurn>,
        extraHeaders: Map<String, String> = emptyMap()
    ): Flow<String> = flow {
        val messagesJson = JSONArray()
        turns.forEach { t ->
            messagesJson.put(JSONObject().put("role", t.role).put("content", t.content))
        }
        val payload = JSONObject()
            .put("model", modelId)
            .put("messages", messagesJson)
            .put("stream", true)
            .put("temperature", 0.7)

        val builder = Request.Builder()
            .url(endpointUrl)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))

        if (apiKey.isNotBlank()) {
            builder.header("Authorization", "Bearer $apiKey")
        }
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }

        httpClient.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Empty response")
            val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.US)
            if (!contentType.contains("event-stream")) {
                val text = body.string()
                val content = extractOpenAiText(text)
                if (content.isNotEmpty()) emit(content)
                return@use
            }

            BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || !trimmed.startsWith("data:")) continue
                    val data = trimmed.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val delta = FreeCloudLlmClient.extractDeltaText(data)
                    if (delta.isNotEmpty()) emit(delta)
                }
            }
        }
    }

    private fun streamAnthropicClaude(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        turns: List<OllamaChatTurn>
    ): Flow<String> = flow {
        val msgArray = JSONArray()
        turns.filter { it.role != "system" }.forEach { turn ->
            val mappedRole = if (turn.role == "assistant") "assistant" else "user"
            msgArray.put(JSONObject().put("role", mappedRole).put("content", turn.content))
        }
        val payload = JSONObject()
            .put("model", modelId)
            .put("max_tokens", 2048)
            .put("system", systemPrompt)
            .put("messages", msgArray)

        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            val raw = response.body?.string().orEmpty()
            val text = extractAnthropicText(raw)
            if (text.isNotEmpty()) emit(text)
        }
    }

    private fun streamGoogleAiStudio(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        turns: List<OllamaChatTurn>
    ): Flow<String> = flow {
        val contents = JSONArray()
        turns.filter { it.role != "system" }.forEach { turn ->
            val role = if (turn.role == "assistant") "model" else "user"
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.content)))
            )
        }
        val payload = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", contents)

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            val raw = response.body?.string().orEmpty()
            val text = extractGeminiRestText(raw)
            if (text.isNotEmpty()) emit(text)
        }
    }

    companion object {
        internal fun normalizeOpenAiEndpoint(rawUrl: String): String {
            val clean = rawUrl.trim().trimEnd('/')
            return when {
                clean.endsWith("/chat/completions") -> clean
                clean.endsWith("/v1") -> "$clean/chat/completions"
                else -> "$clean/v1/chat/completions"
            }
        }

        internal fun extractOpenAiText(raw: String): String = runCatching {
            val obj = JSONObject(raw)
            obj.optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optString("content").orEmpty()
        }.getOrDefault("")

        internal fun extractAnthropicText(raw: String): String = runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("content") ?: return@runCatching ""
            buildString {
                for (i in 0 until arr.length()) {
                    val part = arr.optJSONObject(i) ?: continue
                    if (part.optString("type") == "text") {
                        append(part.optString("text"))
                    }
                }
            }
        }.getOrDefault("")

        internal fun extractGeminiRestText(raw: String): String = runCatching {
            val obj = JSONObject(raw)
            val parts = obj.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return@runCatching ""
            buildString {
                for (i in 0 until parts.length()) {
                    append(parts.optJSONObject(i)?.optString("text").orEmpty())
                }
            }
        }.getOrDefault("")
    }
}
