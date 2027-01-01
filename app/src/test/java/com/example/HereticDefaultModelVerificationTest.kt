package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.LociLocalModelManager
import com.example.data.local.UserPreferencesEntity
import com.example.data.remote.FreeCloudLlmClient
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaChatTurn
import com.example.data.remote.OllamaClient
import com.example.data.remote.UniversalLlmClient
import com.example.data.remote.WebSearchAndMcpClient
import com.example.domain.HybridAiRouter
import com.example.domain.IcynigmaDefaults
import com.example.domain.LociModelStatus
import com.example.domain.RouteOrigin
import com.example.domain.StreamRoutingEvent
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HereticDefaultModelVerificationTest {

    private class UnusedGeminiClient : GeminiFallbackClient() {
        override fun streamGenerate(
            systemPrompt: String,
            historyTurns: List<OllamaChatTurn>,
            userPrompt: String,
            bitmaps: List<Bitmap>,
            preferredModelName: String,
            onModelSwitched: (String) -> Unit
        ): Flow<String> = flow {
            error("Cloud Gemini should not be invoked when local HF Heretic model succeeds")
        }
    }

    @Test
    fun appPreferencesRoomSeedAndLociCatalog_defaultToHfHereticQ6K() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences()
        assertFalse(prefs.ollamaAutoConnect)
        assertEquals(IcynigmaDefaults.DEFAULT_HF_HERETIC_OLLAMA_TAG, prefs.selectedModelId)

        val entity = UserPreferencesEntity()
        assertEquals(IcynigmaDefaults.DEFAULT_HF_HERETIC_OLLAMA_TAG, entity.selectedModelId)

        val db = IcynigmaDatabase.createInMemory(context)
        try {
            val repo = IcynigmaRepository(db)
            repo.ensureDefaultSeedData()
            val ggufs = repo.ggufModels.first()
            assertEquals(1, ggufs.size)
            assertEquals(IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_FILENAME, ggufs.first().name)
            assertEquals("Q6_K", ggufs.first().quantization)
            assertTrue(ggufs.first().isConfiguredDefault)
        } finally {
            db.close()
        }

        val loci = LociLocalModelManager(context)
        val firstSpec = LociLocalModelManager.defaultInomokgokoCatalog.first()
        assertEquals(IcynigmaDefaults.DEFAULT_HF_HERETIC_OLLAMA_TAG, firstSpec.id)
        assertEquals(IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_FILENAME, firstSpec.filename)
        assertEquals("Q6_K", firstSpec.quantization)
        assertEquals(IcynigmaDefaults.DEFAULT_PRIMARY_MODEL, loci.runtimeState.value.loadedModelId)
    }

    @Test
    fun lociLocalModelManager_detectsAndLoadsLocalGgufFromLinuxHomeModels() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val linuxModelsDir = File(File(context.filesDir, "linux_home"), "models").apply { mkdirs() }
        val targetGguf = File(linuxModelsDir, IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_FILENAME)
        targetGguf.writeBytes(LociLocalModelManager.createMinimalTestGgufBytes(version = 3, tensorCount = 312L, kvCount = 34L))

        try {
            val loci = LociLocalModelManager(context)
            loci.refreshCatalog()

            val state = loci.runtimeState.value
            val hereticItem = state.models.first {
                it.spec.filename == IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_FILENAME
            }
            assertEquals(LociModelStatus.LOADED, hereticItem.status)
            assertTrue(hereticItem.ggufVerified)
            assertTrue(hereticItem.ggufSummary.orEmpty().contains("GGUF v3"))
            assertTrue(hereticItem.ggufSummary.orEmpty().contains("312 tensors"))
            assertEquals(targetGguf.absolutePath, hereticItem.localFilePath)

            assertTrue(loci.loadModel(IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_FILENAME, contextWindow = 4096))
            assertTrue(loci.runtimeState.value.loadedModelLabel.contains("GGUF Loaded"))
        } finally {
            targetGguf.delete()
        }
    }

    @Test
    fun hybridAiRouter_prefersHfHereticQ6KFirstAgainstLiveLoopbackOllama() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val requestedModels = CopyOnWriteArrayList<String>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/tags") { exchange ->
            val tagsJson = """
                {
                  "models": [
                    {
                      "name": "${IcynigmaDefaults.DEFAULT_HF_HERETIC_OLLAMA_TAG}",
                      "size": 3822520893,
                      "details": { "family": "qwen3" }
                    },
                    {
                      "name": "qwen2.5:latest",
                      "size": 2100000000,
                      "details": { "family": "qwen2" }
                    }
                  ]
                }
            """.trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, tagsJson.size.toLong())
            exchange.responseBody.use { it.write(tagsJson) }
        }
        server.createContext("/api/chat") { exchange ->
            val reqBody = exchange.requestBody.bufferedReader().readText()
            val reqJson = JSONObject(reqBody)
            requestedModels.add(reqJson.optString("model"))
            val ndjson = buildString {
                append("""{"model":"${reqJson.optString("model")}","message":{"role":"assistant","content":"Local Heretic Q6_K "},"done":false}""").append("\n")
                append("""{"model":"${reqJson.optString("model")}","message":{"role":"assistant","content":"online and ready."},"done":true}""").append("\n")
            }.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/x-ndjson")
            exchange.sendResponseHeaders(200, ndjson.size.toLong())
            exchange.responseBody.use { it.write(ndjson) }
        }
        server.start()

        try {
            val router = HybridAiRouter(
                context = context,
                repository = IcynigmaRepository(db),
                ollamaClient = OllamaClient(),
                geminiClient = UnusedGeminiClient(),
                freeCloudLlmClient = FreeCloudLlmClient(),
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { false }
            )

            val prefs = AppPreferences(
                ollamaAutoConnect = true,
                ollamaBaseUrl = "http://127.0.0.1:${server.address.port}",
                webSearchEnabled = false
            )

            val events = router.streamAssistantResponse(
                threadId = 1L,
                userPrompt = "Run a quick diagnostic check.",
                history = emptyList(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = true
            ).toList()

            val route = events.filterIsInstance<StreamRoutingEvent.RouteSelected>().first()
            val reply = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }

            assertEquals(listOf(IcynigmaDefaults.DEFAULT_HF_HERETIC_OLLAMA_TAG), requestedModels.toList())
            assertEquals(RouteOrigin.OLLAMA_PRIMARY, route.origin)
            assertTrue(route.modelLabel.contains("DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic"))
            assertEquals("Local Heretic Q6_K online and ready.", reply)
            assertTrue(events.last() is StreamRoutingEvent.Completed)
        } finally {
            server.stop(0)
            db.close()
        }
    }

    @Test
    fun hybridAiRouter_routesLlamaServerCustomEndpointWithDefaultHereticGgufFilename() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val requestedModels = CopyOnWriteArrayList<String>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1/chat/completions") { exchange ->
            val reqJson = JSONObject(exchange.requestBody.bufferedReader().readText())
            requestedModels.add(reqJson.optString("model"))
            val sse = buildString {
                append("""data: {"choices":[{"delta":{"content":"llama-server Q6_K "}}]}""").append("\n\n")
                append("""data: {"choices":[{"delta":{"content":"inference OK"}}]}""").append("\n\n")
                append("data: [DONE]\n\n")
            }.toByteArray()
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, sse.size.toLong())
            exchange.responseBody.use { it.write(sse) }
        }
        server.start()

        try {
            val router = HybridAiRouter(
                context = context,
                repository = IcynigmaRepository(db),
                ollamaClient = OllamaClient(),
                geminiClient = UnusedGeminiClient(),
                freeCloudLlmClient = FreeCloudLlmClient(),
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { false }
            )

            val prefs = AppPreferences(
                activeUniversalProvider = "custom",
                customApiBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiModel = "",
                ollamaAutoConnect = false,
                webSearchEnabled = false
            )

            val events = router.streamAssistantResponse(
                threadId = 2L,
                userPrompt = "Ping local llama-server",
                history = emptyList(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = false
            ).toList()

            val route = events.filterIsInstance<StreamRoutingEvent.RouteSelected>().first()
            val reply = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }

            assertEquals(listOf(IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_FILENAME), requestedModels.toList())
            assertEquals(RouteOrigin.UNIVERSAL_API, route.origin)
            assertEquals("llama-server Q6_K inference OK", reply)
            assertTrue(events.last() is StreamRoutingEvent.Completed)
        } finally {
            server.stop(0)
            db.close()
        }
    }
}
