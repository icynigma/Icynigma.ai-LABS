package com.icynigma.clone.agents

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Standalone Android Kotlin Blueprint mirroring the exact Dual-Agent architecture:
 *  - Mistral AI Agents (`POST /v1/agents` & `/v1/conversations`) using `BuildConfig.MISTRAL_API_KEY`
 *    (injected from AI Studio Secrets / `.env`, never hardcoded!).
 *  - Firebase Agentic Agents via Firebase AI Logic (`Firebase.ai`) + App Check
 *    (`gemini-4-hydrogen` with `ThinkingLevel.LOW` and `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL`).
 *    Zero `GEMINI_API_KEY` required on Android!
 *
 * Prerequisite:
 *  Call `configureAppCheck(this, intent)` in `MainActivity.onCreate()` before `setContent`.
 */
class StandaloneDualAgentRouter(
    private val mistralApiKey: String,
    private val mistralModel: String = "mistral-small-latest",
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val executeTool: suspend (name: String, argsJson: String) -> Pair<Boolean, String>
) {
    private val maxToolHops = 6

    private fun buildFirebaseTools(): List<Tool> = listOf(
        Tool.functionDeclarations(
            listOf(
                FunctionDeclaration(
                    name = "memory_search",
                    description = "Search personal Vault memories by keyword.",
                    parameters = mapOf("query" to Schema.string("Search keyword"))
                ),
                FunctionDeclaration(
                    name = "memory_remember",
                    description = "Save a fact or preference to Vault memory.",
                    parameters = mapOf(
                        "title" to Schema.string("Short label"),
                        "content" to Schema.string("Memory fact body"),
                        "category" to Schema.string("Preference, Profile, Knowledge, or Vault")
                    )
                ),
                FunctionDeclaration(
                    name = "memory_forget",
                    description = "Delete a Vault memory fact by ID or title.",
                    parameters = mapOf("idOrTitle" to Schema.string("Memory ID or title"))
                ),
                FunctionDeclaration(
                    name = "template_list",
                    description = "List saved prompt templates.",
                    parameters = mapOf("category" to Schema.string("Optional category filter"))
                ),
                FunctionDeclaration(
                    name = "template_save",
                    description = "Save a reusable prompt template.",
                    parameters = mapOf(
                        "title" to Schema.string("Template title"),
                        "category" to Schema.string("Coding, Writing, Strategy, Creative, or Custom"),
                        "content" to Schema.string("Prompt body")
                    )
                ),
                FunctionDeclaration(
                    name = "web_search",
                    description = "Search the live web for up-to-date facts.",
                    parameters = mapOf("query" to Schema.string("Search query"))
                ),
                FunctionDeclaration(
                    name = "mcp_invoke",
                    description = "Invoke an enabled MCP/REST connector.",
                    parameters = mapOf(
                        "connectorName" to Schema.string("Connector name"),
                        "toolName" to Schema.string("Tool name"),
                        "query" to Schema.string("Query input")
                    )
                ),
                FunctionDeclaration(
                    name = "voice_speak_aloud",
                    description = "Speak text aloud via Android TextToSpeech.",
                    parameters = mapOf("text" to Schema.string("Text to speak"))
                )
            )
        )
    )

    private fun buildMistralToolsJson(): JSONArray {
        fun fnTool(name: String, desc: String, props: JSONObject, required: List<String> = emptyList()) =
            JSONObject()
                .put("type", "function")
                .put(
                    "function",
                    JSONObject()
                        .put("name", name)
                        .put("description", desc)
                        .put(
                            "parameters",
                            JSONObject()
                                .put("type", "object")
                                .put("properties", props)
                                .put("required", JSONArray(required))
                        )
                )

        return JSONArray()
            .put(fnTool("memory_search", "Search personal Vault memories", JSONObject().put("query", JSONObject().put("type", "string"))))
            .put(
                fnTool(
                    "memory_remember",
                    "Save a fact to Vault memory",
                    JSONObject()
                        .put("title", JSONObject().put("type", "string"))
                        .put("content", JSONObject().put("type", "string")),
                    listOf("title", "content")
                )
            )
            .put(fnTool("web_search", "Search the live web", JSONObject().put("query", JSONObject().put("type", "string")), listOf("query")))
            .put(fnTool("mcp_invoke", "Invoke an enabled MCP connector", JSONObject().put("query", JSONObject().put("type", "string")), listOf("query")))
            .put(fnTool("voice_speak_aloud", "Speak text aloud", JSONObject().put("text", JSONObject().put("type", "string")), listOf("text")))
    }

    suspend fun runWithFirebaseAgent(
        systemPersona: String,
        userPrompt: String,
        modelName: String = "gemini-4-hydrogen"
    ): String = withContext(Dispatchers.IO) {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            tools = buildFirebaseTools(),
            generationConfig = generationConfig {
                temperature = 0.6f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = if (modelName == "gemini-3.5-flash-lite") {
                        ThinkingLevel.MINIMAL
                    } else {
                        ThinkingLevel.LOW
                    }
                }
            },
            systemInstruction = content { text(systemPersona) }
        )

        val chat = model.startChat()
        var response = chat.sendMessage(userPrompt)
        repeat(maxToolHops) {
            val calls = response.functionCalls
            if (calls.isEmpty()) {
                return@withContext response.text.orEmpty().ifBlank { "No response text returned." }
            }
            val toolResponses = calls.map { call ->
                val (_, result) = executeTool(call.name, call.args.toString())
                call.name to result
            }
            response = chat.sendMessage(
                content("function") {
                    toolResponses.forEach { (name, out) ->
                        part(FunctionResponsePart(name, org.json.JSONObject().put("result", out).toKotlinJsonObject()))
                    }
                }
            )
        }
        response.text.orEmpty().ifBlank { "Reached max agent tool steps." }
    }

    suspend fun runWithMistralAgent(
        systemPersona: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        require(mistralApiKey.isNotBlank() && mistralApiKey != "placeholder") {
            "Set MISTRAL_API_KEY in AI Studio Secrets or .env before calling Mistral."
        }
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPersona))
            .put(JSONObject().put("role", "user").put("content", userPrompt))
        val tools = buildMistralToolsJson()

        repeat(maxToolHops) {
            val body = JSONObject()
                .put("model", mistralModel)
                .put("messages", messages)
                .put("tools", tools)
                .put("tool_choice", "auto")
                .toString()

            val req = Request.Builder()
                .url("https://api.mistral.ai/v1/chat/completions")
                .header("Authorization", "Bearer $mistralApiKey")
                .header("Content-Type", "application/json")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()

            val raw = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Mistral HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val message = JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
            val calls = message.optJSONArray("tool_calls")
            if (calls == null || calls.length() == 0) {
                return@withContext message.optString("content")
            }
            messages.put(message)
            for (i in 0 until calls.length()) {
                val c = calls.getJSONObject(i)
                val fn = c.getJSONObject("function")
                val name = fn.getString("name")
                val args = fn.optString("arguments", "{}")
                val (_, out) = executeTool(name, args)
                messages.put(
                    JSONObject()
                        .put("role", "tool")
                        .put("tool_call_id", c.getString("id"))
                        .put("name", name)
                        .put("content", out)
                )
            }
        }
        "Reached max Mistral agent tool steps."
    }

    suspend fun runAutoDual(systemPersona: String, userPrompt: String): String {
        if (mistralApiKey.isNotBlank() && mistralApiKey != "placeholder") {
            runCatching { return runWithMistralAgent(systemPersona, userPrompt) }
        }
        return runCatching { runWithFirebaseAgent(systemPersona, userPrompt, "gemini-4-hydrogen") }
            .getOrElse { runWithFirebaseAgent(systemPersona, userPrompt, "gemini-3.5-flash-lite") }
    }
}

private fun JSONObject.toKotlinJsonObject(): JsonObject =
    kotlinx.serialization.json.Json.decodeFromString(JsonObject.serializer(), toString())
