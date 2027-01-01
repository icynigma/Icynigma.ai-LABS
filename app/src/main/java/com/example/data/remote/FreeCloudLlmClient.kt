package com.example.data.remote

import android.util.Log
import com.example.domain.CloudLlmProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

private const val TAG = "FreeCloudLlmClient"

/**
 * Streams chat completions from top-rated Free Cloud Open-Weight LLMs:
 * - Pollinations.ai zero-key OpenAI-compatible gateway
 * - OpenRouter (:free tier: DeepSeek R1, Llama 3.3 70B, Qwen 2.5 72B, Gemma 3 27B)
 * - Groq Free Tier (Llama 3.3 70B Versatile, Qwen QwQ 32B)
 */
open class FreeCloudLlmClient(
    private val pollinationsEndpointOverride: String? = null
) {
    private val httpClient = AppNetworkProxy.buildClient(
        connectTimeoutMs = 6_000L,
        readTimeoutMs = 20_000L,
        writeTimeoutMs = 10_000L
    )

    open fun streamChatCompletion(
        provider: CloudLlmProvider,
        modelId: String,
        turns: List<OllamaChatTurn>,
        apiKey: String = ""
    ): Flow<String> = flow {
        val (endpoint, resolvedModel, headers) = when (provider) {
            CloudLlmProvider.OPENROUTER_FREE -> {
                if (apiKey.isBlank()) {
                    throw IllegalStateException("OpenRouter API key not configured.")
                }
                Triple(
                    "https://openrouter.ai/api/v1/chat/completions",
                    modelId,
                    mapOf(
                        "Authorization" to "Bearer ${apiKey.trim()}",
                        "HTTP-Referer" to "https://icynigma.ai",
                        "X-Title" to "Icynigma.ai Android"
                    )
                )
            }
            CloudLlmProvider.GROQ_FREE -> {
                if (apiKey.isBlank()) {
                    throw IllegalStateException("Groq API key not configured.")
                }
                Triple(
                    "https://api.groq.com/openai/v1/chat/completions",
                    modelId.removePrefix("groq/"),
                    mapOf("Authorization" to "Bearer ${apiKey.trim()}")
                )
            }
            CloudLlmProvider.POLLINATIONS_FREE -> {
                Triple(
                    pollinationsEndpointOverride ?: "https://text.pollinations.ai/openai",
                    modelId.removePrefix("pollinations/").ifBlank { "openai" },
                    emptyMap()
                )
            }
            CloudLlmProvider.FIREBASE_GEMINI -> {
                throw IllegalArgumentException("Firebase Gemini uses GeminiFallbackClient.")
            }
        }

        val messagesJson = JSONArray()
        turns.forEach { turn ->
            messagesJson.put(
                JSONObject()
                    .put("role", turn.role)
                    .put("content", turn.content)
            )
        }

        val attempts: List<Pair<String, Boolean>> = if (provider == CloudLlmProvider.POLLINATIONS_FREE) {
            val altModel = if (resolvedModel.equals("mistral", ignoreCase = true)) "openai" else "mistral"
            listOf(
                resolvedModel to true,
                resolvedModel to false,
                altModel to false
            )
        } else {
            listOf(resolvedModel to true)
        }

        var lastError: Exception? = null
        var emittedAny = false

        for ((attemptModel, useStream) in attempts) {
            try {
                val payload = JSONObject()
                    .put("model", attemptModel)
                    .put("messages", messagesJson)
                    .put("stream", useStream)
                    .toString()

                val reqBuilder = Request.Builder()
                    .url(endpoint)
                    .header("Accept", if (useStream) "text/event-stream, application/json" else "application/json")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty().take(300)
                        throw IllegalStateException("${provider.displayName} HTTP ${response.code}: $errBody")
                    }

                    val contentType = response.header("Content-Type").orEmpty()
                    val bodyStream = response.body?.byteStream()
                        ?: throw IllegalStateException("Empty response body from ${provider.displayName}")

                    if (!useStream || contentType.contains("application/json", ignoreCase = true)) {
                        val full = bodyStream.bufferedReader().use { it.readText() }
                        val text = extractMessageText(full)
                            .ifEmpty { extractDeltaText(full) }
                        if (text.isNotBlank()) {
                            emittedAny = true
                            emit(text)
                            return@flow
                        }
                    } else {
                        val rawFallback = StringBuilder()
                        BufferedReader(InputStreamReader(bodyStream)).use { reader ->
                            var line: String? = reader.readLine()
                            while (line != null) {
                                currentCoroutineContext().ensureActive()
                                val trimmed = line.trim()
                                if (trimmed.startsWith("data:")) {
                                    val data = trimmed.removePrefix("data:").trim()
                                    if (data == "[DONE]") break
                                    if (data.startsWith("{")) {
                                        val delta = extractDeltaText(data)
                                        if (delta.isNotEmpty()) {
                                            emittedAny = true
                                            emit(delta)
                                        }
                                    }
                                } else if (trimmed.isNotEmpty()) {
                                    rawFallback.appendLine(trimmed)
                                }
                                line = reader.readLine()
                            }
                        }
                        if (!emittedAny && rawFallback.isNotBlank()) {
                            val text = extractMessageText(rawFallback.toString())
                                .ifEmpty { extractDeltaText(rawFallback.toString()) }
                            if (text.isNotBlank()) {
                                emittedAny = true
                                emit(text)
                                return@flow
                            }
                        }
                    }
                }
                if (emittedAny) return@flow
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "${provider.displayName} attempt ($attemptModel, stream=$useStream) failed: ${e.message}")
                lastError = e
                if (emittedAny) return@flow
            }
        }

        if (!emittedAny) {
            throw lastError ?: IllegalStateException("${provider.displayName} returned no content.")
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        internal fun extractDeltaText(jsonString: String): String {
            return extractNestedString(jsonString, "delta", "content")
                .ifEmpty { extractNestedString(jsonString, "message", "content") }
        }

        internal fun extractMessageText(jsonString: String): String {
            return extractNestedString(jsonString, "message", "content")
        }

        private fun extractNestedString(json: String, parentKey: String, childKey: String): String {
            val parentToken = "\"$parentKey\""
            val parentIdx = json.indexOf(parentToken)
            if (parentIdx < 0) return ""
            val braceStart = json.indexOf('{', parentIdx + parentToken.length)
            if (braceStart < 0) return ""

            // Find matching closing brace of parent object
            var depth = 0
            var inString = false
            var escaped = false
            var braceEnd = -1
            for (i in braceStart until json.length) {
                val ch = json[i]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\' && inString) {
                    escaped = true
                    continue
                }
                if (ch == '"') {
                    inString = !inString
                    continue
                }
                if (!inString) {
                    if (ch == '{') depth++
                    else if (ch == '}') {
                        depth--
                        if (depth == 0) {
                            braceEnd = i
                            break
                        }
                    }
                }
            }
            if (braceEnd <= braceStart) return ""
            val scope = json.substring(braceStart, braceEnd + 1)

            val childRegex = Regex("\"$childKey\"\\s*:\\s*\"")
            val match = childRegex.find(scope) ?: return ""
            val start = match.range.last + 1
            val sb = StringBuilder()
            var i = start
            while (i < scope.length) {
                val c = scope[i]
                if (c == '\\' && i + 1 < scope.length) {
                    val next = scope[i + 1]
                    when (next) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            if (i + 5 < scope.length) {
                                val hex = scope.substring(i + 2, i + 6)
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                i += 4
                            }
                        }
                        else -> sb.append(next)
                    }
                    i += 2
                } else if (c == '"') {
                    break
                } else {
                    sb.append(c)
                    i++
                }
            }
            return sb.toString()
        }
    }
}
