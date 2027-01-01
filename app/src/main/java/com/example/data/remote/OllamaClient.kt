package com.example.data.remote

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.domain.IcynigmaDefaults
import com.example.domain.OllamaDiscoveryResult
import com.example.domain.OllamaEndpointTarget
import com.example.domain.OllamaModelInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "OllamaClient"

data class OllamaChatTurn(
    val role: String,
    val content: String
)

open class OllamaClient {
    private val probeClient = AppNetworkProxy.buildClient(
        connectTimeoutMs = 900L,
        readTimeoutMs = 2500L,
        writeTimeoutMs = 2500L
    )

    private val streamHttpClient = AppNetworkProxy.buildClient(
        connectTimeoutMs = 3000L,
        readTimeoutMs = 45000L,
        writeTimeoutMs = 15000L
    )

    private val negativeCache = ConcurrentHashMap<String, Long>()

    open fun resetProbeCache() {
        negativeCache.clear()
    }

    open fun markUnreachable(
        customOverrideUrl: String = "",
        autoConnectEnabled: Boolean = true,
        allowCloudEndpoints: Boolean = true,
        ttlMs: Long = NEGATIVE_CACHE_TTL_MS
    ) {
        val key = buildCacheKey(customOverrideUrl, autoConnectEnabled, allowCloudEndpoints)
        negativeCache[key] = System.currentTimeMillis() + ttlMs
    }

    internal fun isNegativeCached(
        customOverrideUrl: String = "",
        autoConnectEnabled: Boolean = true,
        allowCloudEndpoints: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val key = buildCacheKey(customOverrideUrl, autoConnectEnabled, allowCloudEndpoints)
        val expiresAt = negativeCache[key] ?: return false
        if (nowMs >= expiresAt) {
            negativeCache.remove(key)
            return false
        }
        return true
    }

    suspend fun fetchTags(
        baseUrl: String,
        bearerToken: String? = null,
        fastProbe: Boolean = false
    ): Result<List<OllamaModelInfo>> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = normalizeBaseUrl(baseUrl)
            if (cleanBase.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Blank Ollama URL"))
            }
            if (fastProbe && isLocalLoopbackIpUrl(cleanBase) && !isTcpEndpointReachable(cleanBase, LOCAL_TCP_PROBE_TIMEOUT_MS)) {
                return@withContext Result.failure(java.net.ConnectException("Local Ollama port closed at $cleanBase"))
            }
            val requestBuilder = Request.Builder()
                .url("$cleanBase/api/tags")
                .get()
            if (!bearerToken.isNullOrBlank()) {
                requestBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
            }
            val client = if (fastProbe) probeClient else streamHttpClient
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Ollama /api/tags HTTP ${response.code}")
                    )
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val modelsArray = json.optJSONArray("models") ?: JSONArray()
                val discovered = mutableListOf<OllamaModelInfo>()
                for (i in 0 until modelsArray.length()) {
                    val obj = modelsArray.optJSONObject(i) ?: continue
                    val name = obj.optString("name").ifBlank { obj.optString("model") }
                    if (name.isBlank()) continue
                    val size = obj.optLong("size", 0L)
                    val details = obj.optJSONObject("details")
                    val family = details?.optString("family").orEmpty().ifBlank { "ollama" }
                    discovered.add(
                        OllamaModelInfo(
                            name = name,
                            sizeBytes = size,
                            family = family
                        )
                    )
                }
                val sorted = sortModels(discovered)
                Result.success(sorted)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Ollama unreachable at $baseUrl: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Zero-URL Auto-Discovery & Cloud Routing:
     * Checks in priority order without requiring the user to type any URL:
     * 1. Ollama Cloud (`https://ollama.com`) when `BuildConfig.OLLAMA_API_KEY` secret is set
     * 2. Shared Creator Host (`BuildConfig.OLLAMA_SHARED_HOST` secret) if set
     * 3. Optional user custom host override (if non-blank)
     * 4. Local/loopback/mDNS auto-connect hosts (`127.0.0.1`, `localhost`, `10.0.2.2`, `ollama.local`)
     * 5. Android NsdManager LAN mDNS discovery (`_ollama._tcp.` / `_http._tcp.`)
     */
    open suspend fun resolveEndpointAndFetchTags(
        context: Context,
        customOverrideUrl: String = "",
        autoConnectEnabled: Boolean = true,
        allowCloudEndpoints: Boolean = true,
        includeSlowDiscovery: Boolean = false
    ): OllamaDiscoveryResult = withContext(Dispatchers.IO) {
        val cloudKey = if (allowCloudEndpoints) activeSecretOrNull(BuildConfig.OLLAMA_API_KEY) else null
        val sharedHost = if (allowCloudEndpoints) activeSecretOrNull(BuildConfig.OLLAMA_SHARED_HOST) else null
        val cacheKey = buildCacheKey(customOverrideUrl, autoConnectEnabled, allowCloudEndpoints)

        if (includeSlowDiscovery) {
            negativeCache.remove(cacheKey)
        } else if (isNegativeCached(customOverrideUrl, autoConnectEnabled, allowCloudEndpoints)) {
            return@withContext OllamaDiscoveryResult(
                endpoint = null,
                models = emptyList(),
                summaryMessage = "Ollama/Termux offline • Always-on Cloud AI active"
            )
        }

        val primaryCandidates = buildCandidateTargets(
            ollamaApiKey = cloudKey,
            sharedHostUrl = sharedHost,
            customOverrideUrl = customOverrideUrl,
            autoConnectEnabled = autoConnectEnabled,
            lanDiscoveredUrls = emptyList(),
            allowCloudEndpoints = allowCloudEndpoints,
            includeSlowLocalHosts = includeSlowDiscovery
        )

        var lastError: Throwable? = null
        for (target in primaryCandidates) {
            val res = fetchTags(
                baseUrl = target.baseUrl,
                bearerToken = target.bearerToken,
                fastProbe = true
            )
            if (res.isSuccess) {
                negativeCache.remove(cacheKey)
                val models = res.getOrDefault(emptyList())
                return@withContext OllamaDiscoveryResult(
                    endpoint = target,
                    models = models,
                    summaryMessage = buildOnlineSummary(target, models.size)
                )
            } else {
                lastError = res.exceptionOrNull()
            }
        }

        if (autoConnectEnabled && includeSlowDiscovery) {
            val lanUrls = discoverLanOllamaUrls(context, timeoutMs = 900L)
            val alreadyChecked = primaryCandidates.map { it.baseUrl.lowercase(Locale.US) }.toSet()
            val lanTargets = lanUrls
                .map { normalizeBaseUrl(it) }
                .filter { it.isNotBlank() && it.lowercase(Locale.US) !in alreadyChecked }
                .map { url ->
                    OllamaEndpointTarget(
                        baseUrl = url,
                        bearerToken = null,
                        sourceLabel = "LAN Auto-Discovered",
                        isCloud = false
                    )
                }

            for (target in lanTargets) {
                val res = fetchTags(baseUrl = target.baseUrl, fastProbe = true)
                if (res.isSuccess) {
                    negativeCache.remove(cacheKey)
                    val models = res.getOrDefault(emptyList())
                    return@withContext OllamaDiscoveryResult(
                        endpoint = target,
                        models = models,
                        summaryMessage = buildOnlineSummary(target, models.size)
                    )
                } else {
                    lastError = res.exceptionOrNull()
                }
            }
        }

        negativeCache[cacheKey] = System.currentTimeMillis() + NEGATIVE_CACHE_TTL_MS

        val reason = if (!autoConnectEnabled && cloudKey == null && sharedHost == null && customOverrideUrl.isBlank()) {
            "Auto-connect disabled and no cloud secret set"
        } else {
            lastError?.message ?: "No cloud secret or local/LAN Ollama node active"
        }

        OllamaDiscoveryResult(
            endpoint = null,
            models = emptyList(),
            summaryMessage = "Ollama/Termux offline ($reason) • Cloud AI ready"
        )
    }

    suspend fun pullModel(
        target: OllamaEndpointTarget,
        modelName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = normalizeBaseUrl(target.baseUrl)
            val payload = JSONObject()
                .put("name", modelName)
                .put("stream", true)
                .toString()

            val requestBuilder = Request.Builder()
                .url("$cleanBase/api/pull")
                .post(payload.toRequestBody("application/json".toMediaType()))
            if (!target.bearerToken.isNullOrBlank()) {
                requestBuilder.header("Authorization", "Bearer ${target.bearerToken.trim()}")
            }

            streamHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    return@withContext Result.failure(
                        IllegalStateException("Pull HTTP ${response.code}: $errBody")
                    )
                }
                val stream = response.body?.byteStream()
                    ?: return@withContext Result.failure(IllegalStateException("Empty pull stream"))
                var lastStatus = "Pulled $modelName"
                BufferedReader(InputStreamReader(stream)).use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        currentCoroutineContext().ensureActive()
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty()) {
                            val json = JSONObject(trimmed)
                            if (json.has("error")) {
                                return@withContext Result.failure(
                                    IllegalStateException(json.optString("error"))
                                )
                            }
                            val status = json.optString("status")
                            if (status.isNotBlank()) {
                                lastStatus = status
                            }
                        }
                        line = reader.readLine()
                    }
                }
                Result.success("$modelName ready on ${target.sourceLabel} ($lastStatus)")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    open fun streamChat(
        baseUrl: String,
        model: String,
        turns: List<OllamaChatTurn>,
        imageBase64List: List<String> = emptyList(),
        temperature: Float? = null,
        numCtx: Int? = null,
        repeatPenalty: Float? = null,
        bearerToken: String? = null
    ): Flow<String> = flow {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val messagesJson = JSONArray()
        turns.forEachIndexed { index, turn ->
            val msgObj = JSONObject()
                .put("role", turn.role)
                .put("content", turn.content)
            val isLastUser = index == turns.lastIndex && turn.role == "user"
            if (isLastUser && imageBase64List.isNotEmpty()) {
                val imgs = JSONArray()
                imageBase64List.forEach { imgs.put(it) }
                msgObj.put("images", imgs)
            }
            messagesJson.put(msgObj)
        }

        val payloadObj = JSONObject()
            .put("model", model)
            .put("messages", messagesJson)
            .put("stream", true)

        if (temperature != null || numCtx != null || repeatPenalty != null) {
            val options = JSONObject()
            if (temperature != null) options.put("temperature", temperature.toDouble())
            if (numCtx != null) options.put("num_ctx", numCtx)
            if (repeatPenalty != null) options.put("repeat_penalty", repeatPenalty.toDouble())
            payloadObj.put("options", options)
        }

        val payload = payloadObj.toString()

        val requestBuilder = Request.Builder()
            .url("$cleanBase/api/chat")
            .post(payload.toRequestBody("application/json".toMediaType()))
        if (!bearerToken.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
        }

        streamHttpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw IllegalStateException("Ollama HTTP ${response.code}: $errBody")
            }
            val bodyStream = response.body?.byteStream()
                ?: throw IllegalStateException("Empty response stream from Ollama")

            BufferedReader(InputStreamReader(bodyStream)).use { reader ->
                var line: String? = reader.readLine()
                while (line != null) {
                    currentCoroutineContext().ensureActive()
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        val json = JSONObject(trimmed)
                        if (json.has("error")) {
                            throw IllegalStateException(json.optString("error"))
                        }
                        val chunk = json.optJSONObject("message")?.optString("content").orEmpty()
                        if (chunk.isNotEmpty()) {
                            emit(chunk)
                        }
                        if (json.optBoolean("done", false)) {
                            break
                        }
                    }
                    line = reader.readLine()
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    @Suppress("DEPRECATION")
    private suspend fun discoverLanOllamaUrls(
        context: Context,
        timeoutMs: Long = 900L
    ): List<String> = withContext(Dispatchers.IO) {
        val discoveredUrls = ConcurrentHashMap.newKeySet<String>()
        val nsdManager = runCatching {
            context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        }.getOrNull() ?: return@withContext emptyList()

        val foundOne = CompletableDeferred<Unit>()
        val listeners = mutableListOf<NsdManager.DiscoveryListener>()

        val resolveService: (NsdServiceInfo) -> Unit = { serviceInfo ->
            runCatching {
                nsdManager.resolveService(
                    serviceInfo,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
                        override fun onServiceResolved(resolved: NsdServiceInfo?) {
                            if (resolved == null) return
                            val port = if (resolved.port > 0) resolved.port else 11434
                            val hostAddr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                resolved.hostAddresses.firstOrNull()?.hostAddress
                            } else {
                                resolved.host?.hostAddress
                            }
                            if (!hostAddr.isNullOrBlank()) {
                                val url = "http://$hostAddr:$port"
                                discoveredUrls.add(url)
                                foundOne.complete(Unit)
                            }
                        }
                    }
                )
            }
        }

        val serviceTypes = listOf("_ollama._tcp.", "_http._tcp.")
        serviceTypes.forEach { serviceType ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String?) = Unit
                override fun onServiceFound(service: NsdServiceInfo?) {
                    if (service == null) return
                    val nameLower = service.serviceName.lowercase(Locale.US)
                    val typeLower = service.serviceType.lowercase(Locale.US)
                    if (typeLower.contains("ollama") || nameLower.contains("ollama")) {
                        resolveService(service)
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo?) = Unit
                override fun onDiscoveryStopped(serviceType: String?) = Unit
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            }
            val started = runCatching {
                nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
            }.isSuccess
            if (started) {
                listeners.add(listener)
            }
        }

        if (listeners.isNotEmpty()) {
            withTimeoutOrNull(timeoutMs) {
                foundOne.await()
            }
            listeners.forEach { listener ->
                runCatching { nsdManager.stopServiceDiscovery(listener) }
            }
        }

        discoveredUrls.toList()
    }

    private fun sortModels(discovered: List<OllamaModelInfo>): List<OllamaModelInfo> {
        return discovered.sortedWith(
            compareByDescending<OllamaModelInfo> {
                it.name.equals(IcynigmaDefaults.DEFAULT_PRIMARY_MODEL, true) ||
                    it.name.contains("DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic", true)
            }
                .thenByDescending { it.isFreeHfUncensored || it.name.startsWith("gone-rogue", true) }
                .thenByDescending { it.name.equals("inomokgoko/icynigma.ai", true) }
                .thenByDescending { it.isInomokgokoSeries }
                .thenByDescending { it.name.startsWith("qwen2.5", true) }
                .thenByDescending {
                    it.name.startsWith("deepseek-r1", true) ||
                        it.name.startsWith("llama3", true) ||
                        it.name.startsWith("gemma3", true)
                }
                .thenBy { it.name }
        )
    }

    private fun buildOnlineSummary(target: OllamaEndpointTarget, modelCount: Int): String {
        return if (modelCount == 0) {
            "${target.sourceLabel} online — pull DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic (Q6_K) or inomokgoko/*"
        } else {
            "${target.sourceLabel} online — $modelCount model(s) ready"
        }
    }

    companion object {
        const val NEGATIVE_CACHE_TTL_MS = 20_000L
        const val LOCAL_TCP_PROBE_TIMEOUT_MS = 250

        internal fun buildCacheKey(
            customOverrideUrl: String,
            autoConnectEnabled: Boolean,
            allowCloudEndpoints: Boolean
        ): String = "${normalizeBaseUrl(customOverrideUrl).lowercase(Locale.US)}|$autoConnectEnabled|$allowCloudEndpoints"

        internal fun isLocalLoopbackIpUrl(url: String): Boolean {
            val lower = url.lowercase(Locale.US)
            return lower.contains("://127.0.0.1") ||
                lower.contains("://localhost") ||
                lower.contains("://10.0.2.2")
        }

        fun isTcpEndpointReachable(url: String, timeoutMs: Int = LOCAL_TCP_PROBE_TIMEOUT_MS): Boolean {
            return runCatching {
                val uri = URI(normalizeBaseUrl(url))
                val host = uri.host ?: return@runCatching false
                val port = if (uri.port > 0) uri.port else if (uri.scheme.equals("https", true)) 443 else 80
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                    true
                }
            }.getOrDefault(false)
        }

        internal fun activeSecretOrNull(raw: String?): String? {
            val cleaned = UniversalCatalog.sanitizeSecret(raw)
            return cleaned.ifEmpty { null }
        }

        internal fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return trimmed
            }
            val lower = trimmed.lowercase(Locale.US)
            val isLocalOrLan = lower.startsWith("127.") ||
                lower.startsWith("localhost") ||
                lower.startsWith("10.") ||
                lower.startsWith("192.168.") ||
                lower.startsWith("172.") ||
                lower.contains(".local") ||
                TailscaleHelper.isTailscaleCgnatIpv4(lower.substringBefore(':').substringBefore('/'))
            return if (isLocalOrLan) "http://$trimmed" else "https://$trimmed"
        }

        fun buildCandidateTargets(
            ollamaApiKey: String?,
            sharedHostUrl: String?,
            customOverrideUrl: String?,
            autoConnectEnabled: Boolean,
            lanDiscoveredUrls: List<String> = emptyList(),
            allowCloudEndpoints: Boolean = true,
            includeSlowLocalHosts: Boolean = true
        ): List<OllamaEndpointTarget> {
            val targets = mutableListOf<OllamaEndpointTarget>()
            val seenKeys = mutableSetOf<String>()

            fun addUnique(target: OllamaEndpointTarget) {
                val normalized = normalizeBaseUrl(target.baseUrl)
                if (normalized.isBlank()) return
                val dedupKey = "${normalized.lowercase(Locale.US)}|${!target.bearerToken.isNullOrBlank()}"
                if (seenKeys.add(dedupKey)) {
                    targets.add(target.copy(baseUrl = normalized))
                }
            }

            if (allowCloudEndpoints) {
                activeSecretOrNull(ollamaApiKey)?.let { key ->
                    addUnique(
                        OllamaEndpointTarget(
                            baseUrl = IcynigmaDefaults.OLLAMA_CLOUD_BASE_URL,
                            bearerToken = key,
                            sourceLabel = "Ollama Cloud (ollama.com)",
                            isCloud = true
                        )
                    )
                }

                activeSecretOrNull(sharedHostUrl)?.let { shared ->
                    addUnique(
                        OllamaEndpointTarget(
                            baseUrl = shared,
                            bearerToken = null,
                            sourceLabel = "Shared Ollama Host",
                            isCloud = true
                        )
                    )
                }
            }

            if (!customOverrideUrl.isNullOrBlank()) {
                val isTailscale = TailscaleHelper.isTailscaleHost(customOverrideUrl)
                val isCustomLocal = isTailscale ||
                    customOverrideUrl.contains("127.0.0.1") ||
                    customOverrideUrl.contains("localhost", ignoreCase = true) ||
                    customOverrideUrl.contains("10.0.2.2") ||
                    customOverrideUrl.contains(".local", ignoreCase = true) ||
                    customOverrideUrl.contains("192.168.")
                if (allowCloudEndpoints || isCustomLocal) {
                    addUnique(
                        OllamaEndpointTarget(
                            baseUrl = customOverrideUrl,
                            bearerToken = null,
                            sourceLabel = if (isTailscale) "Tailscale Mesh" else "Custom Ollama Host",
                            isCloud = false
                        )
                    )
                }
            }

            if (autoConnectEnabled) {
                lanDiscoveredUrls.forEach { lan ->
                    addUnique(
                        OllamaEndpointTarget(
                            baseUrl = lan,
                            bearerToken = null,
                            sourceLabel = "LAN Auto-Discovered",
                            isCloud = false
                        )
                    )
                }
                val localHosts = if (includeSlowLocalHosts) {
                    listOf(
                        "http://127.0.0.1:11434" to "Localhost (127.0.0.1)",
                        "http://localhost:11434" to "Localhost",
                        "http://10.0.2.2:11434" to "Host Loopback (10.0.2.2)",
                        "http://ollama.local:11434" to "mDNS (ollama.local)"
                    )
                } else {
                    listOf(
                        "http://127.0.0.1:11434" to "Localhost (127.0.0.1)"
                    )
                }
                localHosts.forEach { (url, label) ->
                    addUnique(
                        OllamaEndpointTarget(
                            baseUrl = url,
                            bearerToken = null,
                            sourceLabel = label,
                            isCloud = false
                        )
                    )
                }
            }

            return targets
        }
    }
}
