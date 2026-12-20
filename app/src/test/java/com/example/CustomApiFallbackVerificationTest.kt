package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.LociLocalModelManager
import com.example.data.remote.FreeCloudLlmClient
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaChatTurn
import com.example.data.remote.OllamaClient
import com.example.data.remote.UniversalCatalog
import com.example.data.remote.UniversalLlmClient
import com.example.data.remote.WebSearchAndMcpClient
import com.example.domain.CloudLlmProvider
import com.example.domain.HybridAiRouter
import com.example.domain.IcynigmaDefaults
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
class CustomApiFallbackVerificationTest {

    private class RecordingGeminiFallbackClient(
        private val shouldFail: Boolean = false,
        private val replyChunks: List<String> = listOf("Hey! ", "I'm iEnigma AI — ", "picking right up from your last message.")
    ) : GeminiFallbackClient() {
        var callCount: Int = 0
        var lastSystemPrompt: String = ""
        var lastHistory: List<OllamaChatTurn> = emptyList()
        var lastUserPrompt: String = ""

        override fun streamGenerate(
            systemPrompt: String,
            historyTurns: List<OllamaChatTurn>,
            userPrompt: String,
            bitmaps: List<Bitmap>,
            preferredModelName: String,
            onModelSwitched: (String) -> Unit
        ): Flow<String> = flow {
            callCount++
            lastSystemPrompt = systemPrompt
            lastHistory = historyTurns
            lastUserPrompt = userPrompt
            if (shouldFail) {
                throw IllegalStateException("Simulated Firebase AI Logic outage")
            }
            replyChunks.forEach { emit(it) }
        }
    }

    private class RecordingFreeCloudClient(
        private val replyChunks: List<String> = listOf("iEnigma AI free cloud safety net active. ", "Continuing seamlessly!")
    ) : FreeCloudLlmClient() {
        var callCount: Int = 0
        var lastProvider: CloudLlmProvider? = null
        var lastTurns: List<OllamaChatTurn> = emptyList()

        override fun streamChatCompletion(
            provider: CloudLlmProvider,
            modelId: String,
            turns: List<OllamaChatTurn>,
            apiKey: String
        ): Flow<String> = flow {
            callCount++
            lastProvider = provider
            lastTurns = turns
            replyChunks.forEach { emit(it) }
        }
    }

    private fun sampleConversationHistory(): List<ChatMessageEntity> = listOf(
        ChatMessageEntity(
            id = 1L,
            threadId = 10L,
            role = "user",
            content = "Remember my project codename is Aurora.",
            providerTag = "USER"
        ),
        ChatMessageEntity(
            id = 2L,
            threadId = 10L,
            role = "assistant",
            content = "Got it — Aurora is locked in. What are we building next?",
            providerTag = "Custom / llama-server"
        )
    )

    @Test
    fun customApiHttp503_instantlyFallsBackToDefaultIEnigmaCloudWithFullContext() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val customHits = AtomicInteger(0)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1/chat/completions") { exchange ->
            customHits.incrementAndGet()
            val body = """{"error":{"message":"Simulated custom endpoint outage"}}""".toByteArray()
            exchange.sendResponseHeaders(503, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()

        try {
            val port = server.address.port
            val fakeGemini = RecordingGeminiFallbackClient()
            val fakeFreeCloud = RecordingFreeCloudClient()

            val router = HybridAiRouter(
                context = context,
                repository = IcynigmaRepository(db),
                ollamaClient = OllamaClient(),
                geminiClient = fakeGemini,
                freeCloudLlmClient = fakeFreeCloud,
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { true }
            )

            val prefs = AppPreferences(
                selectedModelId = IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID,
                activeUniversalProvider = "custom",
                customApiBaseUrl = "http://127.0.0.1:$port/v1",
                customApiKey = "sk-simulated-custom-key",
                ollamaAutoConnect = false,
                ollamaBaseUrl = "",
                webSearchEnabled = false,
                geminiFallbackEnabled = true
            )

            val events = router.streamAssistantResponse(
                threadId = 10L,
                userPrompt = "What was my project codename?",
                history = sampleConversationHistory(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = true,
                accountHandle = "guest"
            ).toList()

            val routes = events.filterIsInstance<StreamRoutingEvent.RouteSelected>()
            val reply = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }

            // 1. Custom API endpoint was genuinely attempted and failed with HTTP 503
            assertEquals("Custom API should have been hit once before failing over", 1, customHits.get())
            assertEquals(RouteOrigin.UNIVERSAL_API, routes.first().origin)

            // 2. Default iEnigma AI cloud model stepped in immediately
            assertEquals(1, fakeGemini.callCount)
            assertEquals(RouteOrigin.GEMINI_CLOUD_FALLBACK, routes.last().origin)
            assertEquals(IcynigmaDefaults.IENIGMA_DISPLAY_NAME, routes.last().modelLabel)

            // 3. Unified iEnigma AI system prompt & full conversation history survived intact
            assertTrue(fakeGemini.lastSystemPrompt.contains("iEnigma AI"))
            assertTrue(fakeGemini.lastSystemPrompt.contains(IcynigmaDefaults.IENIGMA_SYSTEM_PROMPT.lines().first()))
            assertTrue(fakeGemini.lastHistory.any { it.role == "user" && it.content.contains("Aurora") })
            assertTrue(fakeGemini.lastHistory.any { it.role == "assistant" && it.content.contains("Aurora") })

            // 4. Seamless reply streamed cleanly with zero error leakage
            assertTrue(reply.contains("iEnigma AI"))
            assertFalse(reply.contains("503"))
            assertFalse(reply.contains(HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE))
            assertTrue(events.last() is StreamRoutingEvent.Completed)
        } finally {
            server.stop(0)
            db.close()
        }
    }

    @Test
    fun customApiConnectionRefusedAndGeminiOutage_cascadesToZeroKeyPollinationsIEnigmaFallback() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)

        // Grab an ephemeral port and close it immediately to guarantee ConnectException
        val closedPort = ServerSocket(0).use { it.localPort }

        try {
            val failingGemini = RecordingGeminiFallbackClient(shouldFail = true)
            val fakeFreeCloud = RecordingFreeCloudClient()

            val router = HybridAiRouter(
                context = context,
                repository = IcynigmaRepository(db),
                ollamaClient = OllamaClient(),
                geminiClient = failingGemini,
                freeCloudLlmClient = fakeFreeCloud,
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { true }
            )

            val prefs = AppPreferences(
                selectedModelId = IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID,
                activeUniversalProvider = "custom",
                customApiBaseUrl = "http://127.0.0.1:$closedPort/v1",
                customApiKey = "sk-dead-port",
                ollamaAutoConnect = false,
                ollamaBaseUrl = "",
                webSearchEnabled = false,
                geminiFallbackEnabled = false // Even if user toggled fallback off, safety net rescues chat
            )

            val events = router.streamAssistantResponse(
                threadId = 10L,
                userPrompt = "Continue our Aurora plan.",
                history = sampleConversationHistory(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = true,
                accountHandle = "guest"
            ).toList()

            val routes = events.filterIsInstance<StreamRoutingEvent.RouteSelected>()
            val reply = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }

            // Primary cloud fallback attempted and failed, zero-key safety net stepped in seamlessly
            assertEquals(1, failingGemini.callCount)
            assertEquals(1, fakeFreeCloud.callCount)
            assertEquals(CloudLlmProvider.POLLINATIONS_FREE, fakeFreeCloud.lastProvider)
            assertEquals(RouteOrigin.FREE_CLOUD_OPEN, routes.last().origin)
            assertEquals(IcynigmaDefaults.IENIGMA_DISPLAY_NAME, routes.last().modelLabel)

            // System prompt + conversation history preserved across every tier
            val systemTurn = fakeFreeCloud.lastTurns.first { it.role == "system" }
            assertTrue(systemTurn.content.contains("iEnigma AI"))
            assertTrue(fakeFreeCloud.lastTurns.any { it.role == "user" && it.content.contains("Aurora") })
            assertTrue(reply.contains("Continuing seamlessly!"))
            assertTrue(events.last() is StreamRoutingEvent.Completed)
        } finally {
            db.close()
        }
    }

    @Test
    fun autoModeCustomApiHttp502AndPlaceholderKeys_failFastToIEnigmaDefault() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val hits = AtomicInteger(0)
        server.createContext("/v1/chat/completions") { exchange ->
            hits.incrementAndGet()
            exchange.sendResponseHeaders(502, -1)
            exchange.close()
        }
        server.start()

        try {
            // Confirm placeholder keys/URLs are ignored cleanly
            assertEquals("", UniversalCatalog.sanitizeSecret("YOUR_API_KEY"))
            assertEquals("", UniversalCatalog.sanitizeSecret("PLACEHOLDER"))
            assertEquals("", UniversalCatalog.sanitizeSecret("MY_KEY_DEFAULT_VALUE"))

            val fakeGemini = RecordingGeminiFallbackClient()
            val router = HybridAiRouter(
                context = context,
                repository = IcynigmaRepository(db),
                ollamaClient = OllamaClient(),
                geminiClient = fakeGemini,
                freeCloudLlmClient = RecordingFreeCloudClient(),
                webAndMcpClient = WebSearchAndMcpClient(),
                lociModelManager = LociLocalModelManager(context),
                universalLlmClient = UniversalLlmClient(),
                isOnlineProvider = { true }
            )

            val prefs = AppPreferences(
                selectedModelId = IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID,
                activeUniversalProvider = "auto",
                customApiBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-auto-fail",
                openRouterApiKey = "PLACEHOLDER",
                ollamaAutoConnect = false,
                ollamaBaseUrl = "",
                webSearchEnabled = false,
                geminiFallbackEnabled = false
            )

            val events = router.streamAssistantResponse(
                threadId = 10L,
                userPrompt = "Quick check after outage",
                history = sampleConversationHistory(),
                attachment = null,
                prefs = prefs,
                isImeSignedIn = false
            ).toList()

            assertEquals(1, hits.get())
            assertEquals(1, fakeGemini.callCount)
            assertTrue(events.any { it is StreamRoutingEvent.RouteSelected && it.modelLabel == IcynigmaDefaults.IENIGMA_DISPLAY_NAME })
            assertTrue(events.last() is StreamRoutingEvent.Completed)
        } finally {
            server.stop(0)
            db.close()
        }
    }
}
