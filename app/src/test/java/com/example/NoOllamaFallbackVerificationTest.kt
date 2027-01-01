package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.LociLocalModelManager
import com.example.data.remote.FreeCloudLlmClient
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaChatTurn
import com.example.data.remote.OllamaClient
import com.example.data.remote.UniversalLlmClient
import com.example.data.remote.WebSearchAndMcpClient
import com.example.domain.CloudLlmProvider
import com.example.domain.HybridAiRouter
import com.example.domain.IcynigmaDefaults
import com.example.domain.OllamaDiscoveryResult
import com.example.domain.RouteOrigin
import com.example.domain.StreamRoutingEvent
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoOllamaFallbackVerificationTest {

    private fun closedLocalPortUrl(): String {
        val port = ServerSocket(0).use { it.localPort }
        return "http://127.0.0.1:$port"
    }

    private class CountingOllamaClient(
        private val returnNullEndpoint: Boolean = true
    ) : OllamaClient() {
        val probeCalls = AtomicInteger(0)

        override suspend fun resolveEndpointAndFetchTags(
            context: Context,
            customOverrideUrl: String,
            autoConnectEnabled: Boolean,
            allowCloudEndpoints: Boolean,
            includeSlowDiscovery: Boolean
        ): OllamaDiscoveryResult {
            probeCalls.incrementAndGet()
            assertFalse("Chat hot-path must pass includeSlowDiscovery=false", includeSlowDiscovery)
            return if (returnNullEndpoint) {
                OllamaDiscoveryResult(null, emptyList(), "Ollama/Termux offline")
            } else {
                super.resolveEndpointAndFetchTags(
                    context,
                    customOverrideUrl,
                    autoConnectEnabled,
                    allowCloudEndpoints,
                    includeSlowDiscovery
                )
            }
        }
    }

    private class FakeGeminiClient(
        private val errorToThrow: Throwable? = null,
        private val reply: String = "Cloud AI answered seamlessly without Termux."
    ) : GeminiFallbackClient() {
        val calls = AtomicInteger(0)

        override fun streamGenerate(
            systemPrompt: String,
            historyTurns: List<OllamaChatTurn>,
            userPrompt: String,
            bitmaps: List<Bitmap>,
            preferredModelName: String,
            onModelSwitched: (String) -> Unit
        ): Flow<String> = flow {
            calls.incrementAndGet()
            if (errorToThrow != null) throw errorToThrow
            emit(reply)
        }
    }

    private class FakeFreeCloudClient(
        private val failingModels: Set<String> = emptySet(),
        private val replyPrefix: String = "FreeCloud OK: "
    ) : FreeCloudLlmClient() {
        val attemptedModels = mutableListOf<String>()

        override fun streamChatCompletion(
            provider: CloudLlmProvider,
            modelId: String,
            turns: List<OllamaChatTurn>,
            apiKey: String
        ): Flow<String> = flow {
            attemptedModels.add(modelId)
            if (modelId in failingModels) {
                throw IllegalStateException("Simulated outage on $modelId")
            }
            emit("$replyPrefix$modelId")
        }
    }

    @Test
    fun buildCandidateTargets_fastChatModeSkipsSlowHosts() {
        val fastTargets = OllamaClient.buildCandidateTargets(
            ollamaApiKey = null,
            sharedHostUrl = null,
            customOverrideUrl = "",
            autoConnectEnabled = true,
            allowCloudEndpoints = false,
            includeSlowLocalHosts = false
        )
        assertEquals(listOf("http://127.0.0.1:11434"), fastTargets.map { it.baseUrl })

        val fullTargets = OllamaClient.buildCandidateTargets(
            ollamaApiKey = null,
            sharedHostUrl = null,
            customOverrideUrl = "",
            autoConnectEnabled = true,
            allowCloudEndpoints = false,
            includeSlowLocalHosts = true
        )
        assertTrue(fullTargets.any { it.baseUrl.contains("ollama.local") })
        assertTrue(fullTargets.any { it.baseUrl.contains("10.0.2.2") })
    }

    @Test
    fun ollamaDown_failsFastUnderTwoSecondsAndAnswersViaCloud() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val deadUrl = closedLocalPortUrl()
        val realOllama = OllamaClient()
        val fakeGemini = FakeGeminiClient()
        val fakeFreeCloud = FakeFreeCloudClient()

        try {
            val router = HybridAiRouter(
                context = context,
                repository = IcynigmaRepository(db),
                ollamaClient = realOllama,
                geminiClient = fakeGemini,
                freeCloudLlmClient = fakeFreeCloud,
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { true }
            )

            val prefs = AppPreferences(
                selectedModelId = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL,
                ollamaAutoConnect = true,
                ollamaBaseUrl = deadUrl,
                geminiFallbackEnabled = true,
                webSearchEnabled = false
            )

            val startMs = System.currentTimeMillis()
            val events = router.streamAssistantResponse(
                threadId = 1L,
                userPrompt = "Give me a quick beat breakdown",
                history = emptyList(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = false,
                forceOfflineMode = false
            ).toList()
            val elapsedMs = System.currentTimeMillis() - startMs

            val text = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }
            assertEquals("Cloud AI answered seamlessly without Termux.", text)
            assertFalse(text.contains(HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE))
            assertTrue("Expected fast failover (<2000ms) but took ${elapsedMs}ms", elapsedMs < 2000L)
            assertTrue(
                "Expected negative cache to be set after unreachable probe",
                realOllama.isNegativeCached(deadUrl, autoConnectEnabled = true, allowCloudEndpoints = true)
            )
            assertEquals(1, fakeGemini.calls.get())
            assertTrue(
                events.filterIsInstance<StreamRoutingEvent.RouteSelected>()
                    .any { it.origin == RouteOrigin.GEMINI_CLOUD_FALLBACK }
            )

            // Reset cache clears negative entry so newly started Termux Ollama is detected immediately
            realOllama.resetProbeCache()
            assertFalse(realOllama.isNegativeCached(deadUrl, autoConnectEnabled = true, allowCloudEndpoints = true))
        } finally {
            db.close()
        }
    }

    @Test
    fun geminiAuthFailure_andSelectedPollinationsFailure_rescuesViaAlternatePollinationsModel() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val countingOllama = CountingOllamaClient()
        val failingGemini = FakeGeminiClient(errorToThrow = IllegalStateException("HTTP 403 App Check token rejected"))
        val fakeFreeCloud = FakeFreeCloudClient(failingModels = setOf("pollinations/openai"))

        try {
            val router = HybridAiRouter(
                context = context,
                repository = IcynigmaRepository(db),
                ollamaClient = countingOllama,
                geminiClient = failingGemini,
                freeCloudLlmClient = fakeFreeCloud,
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { true }
            )

            val prefs = AppPreferences(
                selectedModelId = "pollinations/openai",
                ollamaAutoConnect = true,
                geminiFallbackEnabled = true,
                webSearchEnabled = false
            )

            val events = router.streamAssistantResponse(
                threadId = 2L,
                userPrompt = "Help me write a hook",
                history = emptyList(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = false
            ).toList()

            val text = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }
            assertEquals("FreeCloud OK: pollinations/mistral", text)
            assertEquals(listOf("pollinations/openai", "pollinations/mistral"), fakeFreeCloud.attemptedModels)
            assertEquals(0, countingOllama.probeCalls.get())
        } finally {
            db.close()
        }
    }

    @Test
    fun freeCloudLlmClient_retriesNonStreamingAndAlternateModelWhenStreamFails() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val seenRequests = mutableListOf<String>()

        server.createContext("/openai") { exchange ->
            val body = exchange.requestBody.bufferedReader().use { it.readText() }
            synchronized(seenRequests) { seenRequests.add(body) }
            if (body.contains("\"stream\":true")) {
                val err = """{"error":"stream unavailable"}""".toByteArray()
                exchange.sendResponseHeaders(502, err.size.toLong())
                exchange.responseBody.use { it.write(err) }
            } else if (body.contains("\"model\":\"openai\"")) {
                val empty = """{"choices":[{"message":{"content":""}}]}""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, empty.size.toLong())
                exchange.responseBody.use { it.write(empty) }
            } else {
                val ok = """{"choices":[{"message":{"content":"Rescued via mistral non-stream JSON"}}]}""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, ok.size.toLong())
                exchange.responseBody.use { it.write(ok) }
            }
        }
        server.start()

        try {
            val port = server.address.port
            val client = FreeCloudLlmClient(pollinationsEndpointOverride = "http://127.0.0.1:$port/openai")
            val chunks = client.streamChatCompletion(
                provider = CloudLlmProvider.POLLINATIONS_FREE,
                modelId = "pollinations/openai",
                turns = listOf(OllamaChatTurn("user", "ping"))
            ).toList()

            assertEquals("Rescued via mistral non-stream JSON", chunks.joinToString(""))
            assertEquals(3, seenRequests.size)
            assertTrue(seenRequests[0].contains("\"stream\":true"))
            assertTrue(seenRequests[1].contains("\"stream\":false"))
            assertTrue(seenRequests[2].contains("\"model\":\"mistral\""))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun offlineMode_servesMemoryRecallTimeAndStatusWithoutTermuxOrInternet() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val repo = IcynigmaRepository(db)
        val countingOllama = CountingOllamaClient()

        try {
            val router = HybridAiRouter(
                context = context,
                repository = repo,
                ollamaClient = countingOllama,
                geminiClient = FakeGeminiClient(errorToThrow = IllegalStateException("offline")),
                freeCloudLlmClient = FakeFreeCloudClient(failingModels = setOf("pollinations/openai")),
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { false }
            )
            val prefs = AppPreferences(ollamaAutoConnect = true, webSearchEnabled = false)

            val saveEvents = router.streamAssistantResponse(
                threadId = 3L,
                userPrompt = "remember that I produce at 113 BPM",
                history = emptyList(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = false,
                forceOfflineMode = true
            ).toList()
            assertTrue(saveEvents.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }.contains("Saved to your personal memory"))

            val recallEvents = router.streamAssistantResponse(
                threadId = 3L,
                userPrompt = "my memories",
                history = emptyList(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = false,
                forceOfflineMode = true
            ).toList()
            assertTrue(recallEvents.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }.contains("113 BPM"))

            val statusEvents = router.streamAssistantResponse(
                threadId = 3L,
                userPrompt = "offline status",
                history = emptyList(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = false,
                forceOfflineMode = true
            ).toList()
            assertTrue(statusEvents.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }.contains("Works Without Ollama / Termux"))

            val timeEvents = router.streamAssistantResponse(
                threadId = 3L,
                userPrompt = "what time is it",
                history = emptyList(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = false,
                forceOfflineMode = true
            ).toList()
            assertTrue(timeEvents.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }.contains("Local Device Time"))
        } finally {
            db.close()
        }
    }

    @Test
    fun councilResponse_withoutOllama_cascadesCleanlyToCloud() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val countingOllama = CountingOllamaClient()
        val fakeGemini = FakeGeminiClient(reply = "Council cloud perspective.")

        try {
            val router = HybridAiRouter(
                context = context,
                repository = IcynigmaRepository(db),
                ollamaClient = countingOllama,
                geminiClient = fakeGemini,
                freeCloudLlmClient = FakeFreeCloudClient(),
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { true }
            )

            val events = router.streamCouncilResponse(
                threadId = 4L,
                question = "How should I launch my next release?",
                attachment = null,
                prefs = AppPreferences(ollamaAutoConnect = true, geminiFallbackEnabled = true),
                isImeSignedIn = false
            ).toList()

            val body = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }
            assertTrue(body.contains("Council cloud perspective."))
            assertTrue(body.contains("### Synthesis"))
            assertFalse(body.contains(HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE))
        } finally {
            db.close()
        }
    }

    @Test
    fun geminiNonRetryableErrorDetector_classifiesAuthAndTransientCorrectly() {
        assertTrue(GeminiFallbackClient.isNonRetryableCloudError(IllegalStateException("HTTP 403 App Check token missing")))
        assertTrue(GeminiFallbackClient.isNonRetryableCloudError(IllegalStateException("PERMISSION_DENIED: invalid API key")))
        assertTrue(GeminiFallbackClient.isNonRetryableCloudError(IllegalStateException("RESOURCE_EXHAUSTED quota exceeded")))
        assertFalse(GeminiFallbackClient.isNonRetryableCloudError(java.net.SocketTimeoutException("read timed out")))
        assertFalse(GeminiFallbackClient.isNonRetryableCloudError(IllegalStateException("temporary 503 backend hiccup")))
    }
}
