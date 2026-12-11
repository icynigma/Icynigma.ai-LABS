package com.example.data.remote

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "WebSearchAndMcpClient"

class WebSearchAndMcpClient {
    private val httpClient = AppNetworkProxy.buildClient(
        connectTimeoutMs = 8_000L,
        readTimeoutMs = 20_000L,
        writeTimeoutMs = 10_000L
    )

    suspend fun searchWeb(query: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            // Primary zero-key DuckDuckGo HTML endpoint
            val ddgRequest = Request.Builder()
                .url("https://html.duckduckgo.com/html/?q=$encoded")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/128.0 Mobile Safari/537.36"
                )
                .get()
                .build()

            val ddgResults = runCatching {
                httpClient.newCall(ddgRequest).execute().use { resp ->
                    if (!resp.isSuccessful) return@use ""
                    val html = resp.body?.string().orEmpty()
                    parseDdgResults(html)
                }
            }.getOrDefault("")

            if (ddgResults.isNotBlank()) {
                return@withContext Result.success(ddgResults)
            }

            // Secondary Jina Reader search fallback
            val jinaRequest = Request.Builder()
                .url("https://s.jina.ai/$encoded")
                .header("Accept", "text/plain")
                .get()
                .build()

            httpClient.newCall(jinaRequest).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Web search returned HTTP ${resp.code}")
                    )
                }
                val text = resp.body?.string().orEmpty().take(3_600)
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("No search results found"))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Web search failed", e)
            Result.failure(e)
        }
    }

    suspend fun readWebpage(url: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) {
                url
            } else {
                "https://$url"
            }
            val request = Request.Builder()
                .url("https://r.jina.ai/$normalized")
                .header("Accept", "text/plain")
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Page reader HTTP ${resp.code}")
                    )
                }
                val content = resp.body?.string().orEmpty().take(4_500)
                Result.success(content)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Read webpage failed", e)
            Result.failure(e)
        }
    }

    suspend fun discoverMcpTools(endpointUrl: String, connectorType: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            try {
                val cleanUrl = endpointUrl.trim()
                if (connectorType == "REST_WEBHOOK") {
                    val req = Request.Builder().url(cleanUrl).get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            return@withContext Result.failure(
                                IllegalStateException("REST endpoint HTTP ${resp.code}")
                            )
                        }
                        return@withContext Result.success(listOf("webhook_post", "webhook_get"))
                    }
                }

                // Standard JSON-RPC 2.0 MCP tools/list call over HTTP
                val rpcPayload = JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", 1)
                    .put("method", "tools/list")
                    .put("params", JSONObject())
                    .toString()

                val request = Request.Builder()
                    .url(cleanUrl)
                    .header("Accept", "application/json, text/event-stream")
                    .post(rpcPayload.toRequestBody("application/json".toMediaType()))
                    .build()

                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("MCP HTTP ${resp.code}")
                        )
                    }
                    val raw = resp.body?.string().orEmpty()
                    val jsonText = extractJsonFromSseOrBody(raw)
                    val json = JSONObject(jsonText)
                    val toolsArray = json.optJSONObject("result")?.optJSONArray("tools")
                        ?: json.optJSONArray("tools")
                        ?: JSONArray()
                    val names = mutableListOf<String>()
                    for (i in 0 until toolsArray.length()) {
                        val toolObj = toolsArray.optJSONObject(i) ?: continue
                        val name = toolObj.optString("name")
                        if (name.isNotBlank()) names.add(name)
                    }
                    Result.success(names)
                }
            } catch (e: Exception) {
                Log.w(TAG, "MCP discovery failed for $endpointUrl: ${e.message}")
                Result.failure(e)
            }
        }

    suspend fun invokeMcpOrRest(
        endpointUrl: String,
        connectorType: String,
        toolName: String,
        queryInput: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = endpointUrl.trim()
            val bodyString = if (connectorType == "REST_WEBHOOK") {
                JSONObject()
                    .put("query", queryInput)
                    .put("source", "icynigma-android")
                    .toString()
            } else {
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", 2)
                    .put("method", "tools/call")
                    .put(
                        "params",
                        JSONObject()
                            .put("name", toolName)
                            .put("arguments", JSONObject().put("query", queryInput))
                    )
                    .toString()
            }

            val req = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "application/json, text/event-stream")
                .post(bodyString.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Connector HTTP ${resp.code}")
                    )
                }
                val raw = resp.body?.string().orEmpty().take(3_000)
                Result.success(raw)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractJsonFromSseOrBody(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) return trimmed
        val dataLine = trimmed.lines().firstOrNull { it.startsWith("data:") }
        return dataLine?.removePrefix("data:")?.trim() ?: trimmed
    }

    private fun parseDdgResults(html: String): String {
        val snippetRegex = Regex(
            "<a[^>]*class=\"result__a\"[^>]*>(.*?)</a>.*?<a[^>]*class=\"result__snippet\"[^>]*>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        val tagStrip = Regex("<[^>]+>")
        val matches = snippetRegex.findAll(html).take(5).toList()
        if (matches.isEmpty()) return ""
        return matches.mapIndexed { idx, m ->
            val title = tagStrip.replace(m.groupValues[1], "").replace("&amp;", "&").trim()
            val snippet = tagStrip.replace(m.groupValues[2], "").replace("&amp;", "&").trim()
            "${idx + 1}. $title — $snippet"
        }.joinToString("\n")
    }
}
