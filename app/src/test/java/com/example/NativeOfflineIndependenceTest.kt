package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.LlamaCppNativeEngine
import com.example.data.local.LocalInferenceEngine
import com.example.data.local.LociLocalModelManager
import com.example.data.local.NativeEngineStatus
import com.example.data.remote.FreeCloudLlmClient
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaChatTurn
import com.example.data.remote.OllamaClient
import com.example.data.remote.WebSearchAndMcpClient
import com.example.domain.DeviceResourceSnapshot
import com.example.domain.HybridAiRouter
import com.example.domain.LayerReadiness
import com.example.domain.ModelIdentityRole
import com.example.domain.RouteOrigin
import com.example.domain.StreamRoutingEvent
import com.example.domain.SystemReadinessState
import com.example.ui.AppUiState
import com.example.ui.screens.ModelsScreen
import com.example.ui.theme.IcynigmaTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.nehuatl.llamacpp.LlamaHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class NativeOfflineIndependenceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeNativeEngine(
        private val loaded: Boolean = true,
        private val responseTokens: List<String> = listOf("Rogue ", "offline ", "reply."),
        private val shouldFailStream: Boolean = false
    ) : LocalInferenceEngine {
        var streamCalls = 0
        private val _status = MutableStateFlow(
            NativeEngineStatus(
                isRuntimeAvailable = true,
                isModelLoaded = loaded,
                loadedModelId = if (loaded) "test-heretic-q4.gguf" else null,
                loadedModelUri = if (loaded) "file:///tmp/test-heretic-q4.gguf" else null,
                loadedContextLength = 4096,
                activeThreads = 4,
                detailMessage = if (loaded) "Loaded fake native engine" else "No model loaded"
            )
        )
        override val status: StateFlow<NativeEngineStatus> = _status.asStateFlow()

        override fun isRuntimeAvailable(): Boolean = true

        override suspend fun loadModel(
            modelId: String,
            modelUriString: String,
            contextLength: Int,
            useMmap: Boolean,
            chatTemplate: String
        ): Result<String> = Result.success("loaded:$modelId")

        override fun unloadModel() {
            _status.value = _status.value.copy(isModelLoaded = false, loadedModelId = null)
        }

        override fun stopGeneration() = Unit

        override fun streamChat(turns: List<OllamaChatTurn>, maxPredictTokens: Int): Flow<String> = flow {
            streamCalls += 1
            if (shouldFailStream) {
                throw IllegalStateException("Simulated native inference crash")
            }
            responseTokens.forEach { emit(it) }
        }
    }

    @Test
    fun nativeEngine_formatChatMlPrompt_encodesTurnsAndTrailingAssistantHeader() {
        val formatted = LlamaCppNativeEngine.formatChatMlPrompt(
            listOf(
                OllamaChatTurn(role = "system", content = "You are ICYNIGMA."),
                OllamaChatTurn(role = "user", content = "Say hi"),
                OllamaChatTurn(role = "assistant", content = "Yo.")
            )
        )
        assertTrue(formatted.contains("<|im_start|>system\nYou are ICYNIGMA.<|im_end|>"))
        assertTrue(formatted.contains("<|im_start|>user\nSay hi<|im_end|>"))
        assertTrue(formatted.contains("<|im_start|>assistant\nYo.<|im_end|>"))
        assertTrue(formatted.endsWith("<|im_start|>assistant\n"))
    }

    @Test
    fun nativeEngine_computeSha256_matchesStandardVector() {
        val digest = LlamaCppNativeEngine.computeSha256(ByteArrayInputStream("abc".toByteArray(Charsets.UTF_8)))
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            digest
        )
    }

    @Test
    fun nativeEngine_normalizeModelUri_handlesContentFileAndAbsolutePaths() {
        assertEquals(
            "content://com.android.externalstorage/model.gguf",
            LlamaCppNativeEngine.normalizeModelUri("content://com.android.externalstorage/model.gguf")
        )
        assertEquals(
            "file:///data/user/0/app/model.gguf",
            LlamaCppNativeEngine.normalizeModelUri("file:///data/user/0/app/model.gguf")
        )
        assertEquals(
            "file:///data/local/tmp/model.gguf",
            LlamaCppNativeEngine.normalizeModelUri("/data/local/tmp/model.gguf")
        )
    }

    @Test
    fun nativeEngine_jvmProbe_neverCrashesAndReportsResources() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = LlamaCppNativeEngine(context)
        // Must not throw UnsatisfiedLinkError on JVM/Robolectric
        val available = engine.isRuntimeAvailable()
        assertFalse(available && engine.status.value.isModelLoaded)
        val resources = LlamaCppNativeEngine.inspectDeviceResources(context)
        assertTrue(resources.cpuCores >= 2)
        assertTrue(resources.totalRamMb > 0L)
        assertTrue(resources.recommendedQuant.isNotBlank())
    }

    @Test
    fun collectLlamaStreamEvents_subscribesFirstAndTerminatesOnDone() = runBlocking {
        val events = MutableSharedFlow<LlamaHelper.LLMEvent>(extraBufferCapacity = 16)
        var doneCount = 0
        var doneDuration = 0L
        var triggered = false

        val tokens = withTimeout(1_000L) {
            LlamaCppNativeEngine.collectLlamaStreamEvents(
                events = events,
                maxPredictTokens = 64,
                onTriggerPredict = {
                    triggered = true
                    // Emit synchronously inside trigger to prove subscription happened BEFORE predict()
                    events.tryEmit(LlamaHelper.LLMEvent.Started("hi"))
                    events.tryEmit(LlamaHelper.LLMEvent.Ongoing("Hello ", 1))
                    events.tryEmit(LlamaHelper.LLMEvent.Ongoing("Ice.", 2))
                    events.tryEmit(LlamaHelper.LLMEvent.Done("Hello Ice.", 2, 250L))
                },
                onDone = { count, dur ->
                    doneCount = count
                    doneDuration = dur
                }
            ).toList()
        }

        assertTrue(triggered)
        assertEquals(listOf("Hello ", "Ice."), tokens)
        assertEquals(2, doneCount)
        assertEquals(250L, doneDuration)
    }

    @Test
    fun collectLlamaStreamEvents_stopsAndTerminatesAtMaxPredictTokens() = runBlocking {
        val events = MutableSharedFlow<LlamaHelper.LLMEvent>(extraBufferCapacity = 16)
        var stopCalled = false
        var doneCount = 0

        val tokens = withTimeout(1_000L) {
            LlamaCppNativeEngine.collectLlamaStreamEvents(
                events = events,
                maxPredictTokens = 2,
                onTriggerPredict = {
                    events.tryEmit(LlamaHelper.LLMEvent.Ongoing("one ", 1))
                    events.tryEmit(LlamaHelper.LLMEvent.Ongoing("two ", 2))
                    events.tryEmit(LlamaHelper.LLMEvent.Ongoing("three ", 3))
                    events.tryEmit(LlamaHelper.LLMEvent.Done("one two three ", 3, 100L))
                },
                onStopRequested = { stopCalled = true },
                onDone = { count, _ -> doneCount = count }
            ).toList()
        }

        assertEquals(listOf("one ", "two "), tokens)
        assertTrue(stopCalled)
        assertEquals(2, doneCount)
    }

    @Test
    fun collectLlamaStreamEvents_propagatesErrorWithoutHanging() = runBlocking {
        val events = MutableSharedFlow<LlamaHelper.LLMEvent>(extraBufferCapacity = 16)
        var capturedError: String? = null
        var threw = false

        try {
            withTimeout(1_000L) {
                LlamaCppNativeEngine.collectLlamaStreamEvents(
                    events = events,
                    maxPredictTokens = 64,
                    onTriggerPredict = {
                        events.tryEmit(LlamaHelper.LLMEvent.Error("Native OOM allocating KV cache"))
                    },
                    onError = { capturedError = it }
                ).toList()
            }
        } catch (e: IllegalStateException) {
            threw = true
            assertEquals("Native OOM allocating KV cache", e.message)
        }

        assertTrue(threw)
        assertEquals("Native OOM allocating KV cache", capturedError)
    }

    @Test
    fun modelIdentityRole_preservesThreeExactRogueIdentities() {
        assertEquals("Icynigma.ai [R.I]", ModelIdentityRole.GENERAL.displayTitle)
        assertEquals("Icynigma.ai [R.I]: Coder", ModelIdentityRole.CODER.displayTitle)
        assertEquals("Icynigma.ai [R.I]: Vision", ModelIdentityRole.VISION.displayTitle)
        assertEquals(ModelIdentityRole.CODER, ModelIdentityRole.fromId("coder"))
        assertEquals(ModelIdentityRole.VISION, ModelIdentityRole.fromId("VISION"))
        assertEquals(ModelIdentityRole.GENERAL, ModelIdentityRole.fromId("unknown"))
    }

    @Test
    fun lociParser_acceptsValidGgufHeaderAndRejectsCorruptBytes() {
        val corrupt = LociLocalModelManager.parseGgufHeader(
            ByteArrayInputStream("NOT_A_GGUF_FILE_1234567890".toByteArray(Charsets.UTF_8))
        )
        assertFalse(corrupt.isValidGguf)

        val validBytes = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('G'.code.toByte())
            put('G'.code.toByte())
            put('U'.code.toByte())
            put('F'.code.toByte())
            putInt(3)
            putLong(42L)
            putLong(12L)
        }.array()
        val valid = LociLocalModelManager.parseGgufHeader(ByteArrayInputStream(validBytes))
        assertTrue(valid.isValidGguf)
        assertEquals(3, valid.version)
        assertEquals(42L, valid.tensorCount)
        assertEquals(12L, valid.kvCount)
    }

    @Test
    fun roomMigration5To6_preservesLegacyGgufRowsWithSafeDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_5_6_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `gguf_models` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `name` TEXT NOT NULL,
                                `fileUri` TEXT NOT NULL,
                                `sizeLabel` TEXT NOT NULL,
                                `quantization` TEXT NOT NULL,
                                `isConfiguredDefault` INTEGER NOT NULL,
                                `addedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO `gguf_models` (`name`, `fileUri`, `sizeLabel`, `quantization`, `isConfiguredDefault`, `addedAt`) " +
                                "VALUES ('legacy-model.gguf', 'file:///legacy.gguf', '2.0 GB', 'Q4_K_M', 1, 123456)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val supportDb = helper.writableDatabase

        IcynigmaDatabase.MIGRATION_5_6.migrate(supportDb)

        supportDb.query(
            "SELECT name, identityRole, sha256, ggufVersion, isVerified, contextLength FROM gguf_models"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("legacy-model.gguf", cursor.getString(0))
            assertEquals("GENERAL", cursor.getString(1))
            assertEquals("", cursor.getString(2))
            assertEquals(0, cursor.getInt(3))
            assertEquals(0, cursor.getInt(4))
            assertEquals(4096, cursor.getInt(5))
        }
        helper.close()
        dbFile.delete()
    }

    @Test
    fun router_prefersLayerBNativeEngineWhenOfflineWithoutOllama() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val repo = IcynigmaRepository(db)
        val fakeEngine = FakeNativeEngine(loaded = true, responseTokens = listOf("Local ", "ARM64 ", "works!"))

        val router = HybridAiRouter(
            context = context,
            repository = repo,
            ollamaClient = OllamaClient(),
            geminiClient = GeminiFallbackClient(),
            freeCloudLlmClient = FreeCloudLlmClient(),
            webAndMcpClient = WebSearchAndMcpClient(),
            lociModelManager = LociLocalModelManager(context),
            isOnlineProvider = { false },
            nativeEngine = fakeEngine
        )

        val events = router.streamAssistantResponse(
            threadId = 1L,
            userPrompt = "Ping offline engine",
            history = emptyList(),
            attachment = null,
            prefs = AppPreferences(
                ollamaAutoConnect = false,
                ollamaBaseUrl = "",
                geminiFallbackEnabled = false
            ),
            isImeSignedIn = false,
            forceOfflineMode = true
        ).toList()

        val routeEvent = events.filterIsInstance<StreamRoutingEvent.RouteSelected>().first()
        val combinedText = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }

        assertEquals(RouteOrigin.NATIVE_LOCAL_LLAMA, routeEvent.origin)
        assertTrue(routeEvent.modelLabel.contains("test-heretic-q4.gguf"))
        assertEquals("Local ARM64 works!", combinedText)
        assertEquals(1, fakeEngine.streamCalls)
        db.close()
    }

    @Test
    fun router_isolatesLayerBFailureAndFallsBackCleanlyOffline() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        val repo = IcynigmaRepository(db)
        val failingEngine = FakeNativeEngine(loaded = true, shouldFailStream = true)

        val router = HybridAiRouter(
            context = context,
            repository = repo,
            ollamaClient = OllamaClient(),
            geminiClient = GeminiFallbackClient(),
            freeCloudLlmClient = FreeCloudLlmClient(),
            webAndMcpClient = WebSearchAndMcpClient(),
            lociModelManager = LociLocalModelManager(context),
            isOnlineProvider = { false },
            nativeEngine = failingEngine
        )

        val events = router.streamAssistantResponse(
            threadId = 1L,
            userPrompt = "Still reply offline if native stream throws",
            history = emptyList(),
            attachment = null,
            prefs = AppPreferences(
                ollamaAutoConnect = false,
                ollamaBaseUrl = "",
                geminiFallbackEnabled = false
            ),
            isImeSignedIn = false,
            forceOfflineMode = true
        ).toList()

        assertTrue(events.any { it is StreamRoutingEvent.Completed })
        val tokens = events.filterIsInstance<StreamRoutingEvent.Token>().joinToString("") { it.delta }
        assertTrue(tokens.isNotBlank())
        assertEquals(1, failingEngine.streamCalls)
        db.close()
    }

    @Test
    fun modelsScreen_rendersThreeLayerReadinessDashboardAndIdentityCards() {
        var refreshClicked = false
        var unloadClicked = false

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian") {
                ModelsScreen(
                    state = AppUiState(
                        nativeEngineStatus = NativeEngineStatus(
                            isRuntimeAvailable = true,
                            isModelLoaded = true,
                            loadedModelId = "DeepSeek-Heretic-Q4_K_M.gguf",
                            lastTokensPerSecond = 8.4f,
                            detailMessage = "Loaded locally"
                        ),
                        systemReadiness = SystemReadinessState(
                            coreAppStatus = LayerReadiness.READY,
                            nativeEngineStatus = LayerReadiness.READY,
                            nativeEngineDetail = "ARM64 llama.cpp ready",
                            localModelStatus = LayerReadiness.READY,
                            localModelDetail = "DeepSeek-Heretic-Q4_K_M.gguf loaded",
                            onlineServicesStatus = LayerReadiness.UNAVAILABLE,
                            onlineServicesDetail = "Offline mode active",
                            optionalOllamaStatus = LayerReadiness.UNAVAILABLE,
                            resources = DeviceResourceSnapshot(
                                totalRamMb = 8192L,
                                availableRamMb = 4200L,
                                freeStorageMb = 32768L,
                                totalStorageMb = 131072L,
                                cpuCores = 8,
                                primaryAbi = "arm64-v8a",
                                isArm64 = true,
                                thermalStatusLabel = "Nominal",
                                recommendedThreads = 4,
                                recommendedQuant = "Q4_K_M / Q6_K"
                            )
                        )
                    ),
                    onScanOllama = {},
                    onSelectModel = {},
                    onPullOllamaModel = {},
                    onSelectPreferredCloudModel = {},
                    onSelectCrewLock = {},
                    onToggleGeminiFallback = {},
                    onImportGguf = {},
                    onSetDefaultGguf = {},
                    onDeleteGguf = {},
                    onRefreshReadiness = { refreshClicked = true },
                    onUnloadNativeModel = { unloadClicked = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("readiness_dashboard_card").assertIsDisplayed()
        composeRule.onNodeWithTag("refresh_readiness_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("unload_native_model_button").assertIsDisplayed().performClick()
        assertTrue(refreshClicked)
        assertTrue(unloadClicked)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("identity_role_card_general"))
        composeRule.onNodeWithTag("identity_role_card_general").assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("identity_role_card_coder"))
        composeRule.onNodeWithTag("identity_role_card_coder").assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("identity_role_card_vision"))
        composeRule.onNodeWithTag("identity_role_card_vision").assertIsDisplayed()
    }
}
