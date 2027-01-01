package com.example

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AiSessionMemoryEntity
import com.example.data.local.AppPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.ImeAccountEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.remote.AppNetworkProxy
import com.example.data.remote.UniversalCatalog
import com.example.domain.CrewMember
import com.example.domain.DuplexExpression
import com.example.domain.DuplexTelemetry
import com.example.domain.FaceGenUiState
import com.example.domain.HybridAiRouter
import com.example.domain.IcynigmaDefaults
import com.example.domain.InteractionPersonaDigest
import com.example.domain.LivePersonaMode
import com.example.domain.NigmaLiveState
import com.example.domain.OllamaModelInfo
import com.example.domain.RouteOrigin
import com.example.terminal.DaemonKind
import com.example.terminal.DaemonStatus
import com.example.terminal.LinuxTerminalEngine
import com.example.terminal.TerminalLine
import com.example.terminal.TerminalUiState
import com.example.ui.AppUiState
import com.example.ui.base.ObsidianNavDestination
import com.example.ui.base.ObsidianShellScaffold
import com.example.ui.components.AdaptiveIdlePromptStage
import com.example.ui.components.AudioFrequencyWaveVisualizer
import com.example.ui.components.AvatarStatesContainer
import com.example.ui.components.CyberAvatarPortrait
import com.example.ui.components.FaceEvolutionSheet
import com.example.ui.components.IcynigmaCameraSnapshotBridge
import com.example.ui.components.IcynigmaFlowDuplexStage
import com.example.ui.components.IdlePromptAlienAnimation
import com.example.ui.components.ImeAuthSheet
import com.example.ui.components.Living3DIcynigmaPortrait
import com.example.ui.components.Nigma01LiveAvatar
import com.example.ui.components.PromptAnimationMood
import com.example.ui.components.VoiceRecordingWaveStrip
import com.example.ui.components.resolvePromptAnimationMood
import com.example.ui.components.resolvePromptSceneIndex
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.IcynigmaTheme
import com.example.ui.theme.LocalIcynigmaGlassTokens
import com.example.voice.TtsPlaybackState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FullAppVerification10xTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val allThemePresets = listOf(
        "void_obsidian",
        "cryo_frost_glass",
        "solar_amber_forge",
        "alabaster_jade_prism"
    )

    private fun sampleAccount() = ImeAccountEntity(
        id = 1L,
        handle = "alex",
        displayName = "Alex",
        avatarId = 1,
        isSignedIn = true
    )

    private fun sampleState(
        themePresetId: String = "void_obsidian",
        signedIn: Boolean = true,
        composerText: String = "hello",
        liveMode: LivePersonaMode = LivePersonaMode.NIGMA_TURN,
        showTapTempo: Boolean = false,
        liveSubtitlesEnabled: Boolean = false,
        selectedModelId: String = IcynigmaDefaults.topFreeCloudModels.first().id,
        isDeveloperUnlocked: Boolean = false
    ): AppUiState {
        val acc = if (signedIn) sampleAccount() else null
        return AppUiState(
            preferences = AppPreferences(
                themePresetId = themePresetId,
                liveSubtitlesEnabled = liveSubtitlesEnabled,
                selectedModelId = selectedModelId,
                isDeveloperUnlocked = isDeveloperUnlocked
            ),
            activeAccount = acc,
            savedAccounts = listOfNotNull(acc),
            threads = listOf(
                ChatThreadEntity(id = 1L, title = "Welcome"),
                ChatThreadEntity(id = 2L, title = "Music Ideas")
            ),
            activeThreadId = 1L,
            messages = listOf(
                ChatMessageEntity(
                    id = 10L,
                    threadId = 1L,
                    role = "user",
                    content = "Give me a cyber pulse plan"
                ),
                ChatMessageEntity(
                    id = 11L,
                    threadId = 1L,
                    role = "assistant",
                    content = "Here is a clean rhythm plan at 113 BPM.",
                    providerTag = "Icynigma",
                    toolTrace = "Studio"
                )
            ),
            composerText = composerText,
            discoveredOllamaModels = listOf(
                OllamaModelInfo(name = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL, family = "local"),
                OllamaModelInfo(name = IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL, family = "qwen")
            ),
            memoryFacts = listOf(
                MemoryFactEntity(
                    id = 1L,
                    accountHandle = "alex",
                    category = "Preference",
                    title = "Preferred Tone",
                    content = "Warm and concise responses",
                    isPinned = true
                )
            ),
            sessionMemories = listOf(
                AiSessionMemoryEntity(
                    id = 1L,
                    accountHandle = "alex",
                    threadId = 1L,
                    sessionTitle = "Welcome",
                    memoryKey = "pref_style",
                    summary = "Likes step-by-step code examples",
                    contextTags = "coding,style",
                    isPinned = true
                )
            ),
            livePersonaMode = liveMode,
            showTapTempoDialog = showTapTempo,
            tapTimestampsMs = if (showTapTempo) listOf(0L, 500L, 1000L, 1500L) else emptyList(),
            tapBpmResult = if (showTapTempo) 120.0 else null
        )
    }

    @Test
    fun allFourThemes_exposeDistinctGlassTokensAndColorSchemes() {
        val collected = mutableMapOf<String, Triple<Boolean, Int, Int>>()
        composeRule.setContent {
            allThemePresets.forEach { preset ->
                IcynigmaTheme(themePresetId = preset) {
                    val tokens = LocalIcynigmaGlassTokens.current
                    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
                    val bgArgb = MaterialTheme.colorScheme.background.toArgb()
                    collected[preset] = Triple(tokens.isLight, primaryArgb, bgArgb)
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(4, collected.size)
        assertFalse(collected.getValue("void_obsidian").first)
        assertTrue(collected.getValue("cryo_frost_glass").first)
        assertFalse(collected.getValue("solar_amber_forge").first)
        assertTrue(collected.getValue("alabaster_jade_prism").first)

        assertNotEquals(
            collected.getValue("void_obsidian").second,
            collected.getValue("solar_amber_forge").second
        )
        assertNotEquals(
            collected.getValue("cryo_frost_glass").second,
            collected.getValue("alabaster_jade_prism").second
        )
        assertNotEquals(
            collected.getValue("void_obsidian").third,
            collected.getValue("cryo_frost_glass").third
        )
    }

    @Test
    fun chatScreen_rendersAllThemesAndEveryButtonChipDialogWorks() {
        var activeTheme by mutableStateOf(allThemePresets.first())
        var sentCount = 0
        var webToggled = 0
        var councilToggled = 0
        var autospeakToggled = 0
        var selectedCrew: CrewMember? = null
        var tapOpened = 0
        var threadCreated = 0
        var imeOpened = 0
        var liveNavigated = 0
        var terminalOpened = 0
        var spokeMsgId = -1L

        composeRule.setContent {
            IcynigmaTheme(themePresetId = activeTheme) {
                ChatScreen(
                    state = sampleState(themePresetId = activeTheme, isDeveloperUnlocked = true),
                    ttsState = TtsPlaybackState(isReady = true),
                    onComposerChange = {},
                    onSendPrompt = { sentCount++ },
                    onStopGeneration = {},
                    onToggleWebSearch = { webToggled++ },
                    onToggleCouncil = { councilToggled++ },
                    onSelectCrewLock = { selectedCrew = it },
                    onOpenTapTempo = { tapOpened++ },
                    onRecordTap = {},
                    onResetTaps = {},
                    onInsertTapBpm = {},
                    onDismissTapTempo = {},
                    onToggleChatAutoSpeak = { autospeakToggled++ },
                    onToggleSpeakMessage = { id, _ -> spokeMsgId = id },
                    onAttachImage = {},
                    onAttachCameraXFrame = {},
                    onAnalyzeCameraXWithGemini = { _, _ -> },
                    onAttachDocument = {},
                    onClearAttachment = {},
                    onSelectThread = {},
                    onNewThread = { threadCreated++ },
                    onDeleteThread = {},
                    onOpenImeAuth = { imeOpened++ },
                    onNavigateToLive = { liveNavigated++ },
                    onOpenTerminal = { terminalOpened++ },
                    onDismissBanner = {}
                )
            }
        }

        allThemePresets.forEach { preset ->
            composeRule.runOnIdle { activeTheme = preset }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("chat_composer_input").assertIsDisplayed()
        }

        composeRule.onNodeWithTag("crew_chip_pulse").performScrollTo().performClick()
        composeRule.onNodeWithTag("toggle_web_search_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("toggle_council_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("open_tap_tempo_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("toggle_chat_autospeak_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("chat_send_button").performClick()
        composeRule.onNodeWithTag("quick_live_button").performClick()
        composeRule.onNodeWithTag("chat_open_terminal_button").performClick()
        composeRule.onNodeWithTag("header_ime_profile_button").performClick()
        composeRule.onNodeWithTag("speak_message_11").performClick()
        composeRule.onNodeWithTag("threads_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("new_thread_button")
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        assertEquals(CrewMember.PULSE, selectedCrew)
        assertTrue(webToggled >= 1)
        assertTrue(councilToggled >= 1)
        assertTrue(tapOpened >= 1)
        assertTrue(autospeakToggled >= 1)
        assertTrue(sentCount >= 1)
        assertTrue(liveNavigated >= 1)
        assertTrue(terminalOpened >= 1)
        assertTrue(imeOpened >= 1)
        assertEquals(11L, spokeMsgId)
        assertTrue(threadCreated >= 1)
    }

    @Test
    fun chatEmptyState_quickPromptsAndTapTempoDialogWorkInLightTheme() {
        var tappedBeat = false
        var insertedBpm = false
        var composer by mutableStateOf("")

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "cryo_frost_glass") {
                ChatScreen(
                    state = sampleState(themePresetId = "cryo_frost_glass", showTapTempo = true).copy(
                        messages = emptyList(),
                        composerText = composer
                    ),
                    ttsState = TtsPlaybackState(isReady = true),
                    onComposerChange = { composer = it },
                    onSendPrompt = {},
                    onStopGeneration = {},
                    onToggleWebSearch = {},
                    onToggleCouncil = {},
                    onSelectCrewLock = {},
                    onOpenTapTempo = {},
                    onRecordTap = { tappedBeat = true },
                    onResetTaps = {},
                    onInsertTapBpm = { insertedBpm = true },
                    onDismissTapTempo = {},
                    onToggleChatAutoSpeak = {},
                    onToggleSpeakMessage = { _, _ -> },
                    onAttachImage = {},
                    onAttachCameraXFrame = {},
                    onAnalyzeCameraXWithGemini = { _, _ -> },
                    onAttachDocument = {},
                    onClearAttachment = {},
                    onSelectThread = {},
                    onNewThread = {},
                    onDeleteThread = {},
                    onOpenImeAuth = {},
                    onNavigateToLive = {},
                    onOpenTerminal = {},
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()
        val animBounds = composeRule.onNodeWithTag("idle_prompt_alien_animation").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val inputBounds = composeRule.onNodeWithTag("chat_composer_input").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Animation should be inside prompt bar vertically", animBounds.top >= inputBounds.top - 2f && animBounds.bottom <= inputBounds.bottom + 2f)
        assertTrue("Animation should be inside prompt bar horizontally", animBounds.left >= inputBounds.left - 2f && animBounds.right <= inputBounds.right + 2f)
        assertEquals(0, composeRule.onAllNodesWithTag("chat_open_terminal_button").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("studio_tap_pad_button").performClick()
        composeRule.onNodeWithText("Send Grid to Chat").performClick()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()
        assertTrue(tappedBeat)
        assertTrue(insertedBpm)

        // Animation disappears immediately once user types something
        composeRule.runOnIdle { composer = "Hello iEnigma" }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("idle_prompt_alien_animation").fetchSemanticsNodes().size)
    }

    @Test
    fun liveScreen_spokenVoicePrioritySubtitlesSwitchAndDuplexWork() {
        var activeTheme by mutableStateOf("solar_amber_forge")
        var signedInState by mutableStateOf(false)
        var liveModeState by mutableStateOf(LivePersonaMode.NIGMA_TURN)
        var subtitlesState by mutableStateOf(false)

        var unlockClicks = 0
        var modeSwitched: LivePersonaMode? = null
        var evolvedClicked = false
        var selectedAvatar = 1
        var handsFreeToggled = false
        var autoSpeakToggled = false
        var subtitlesToggled = false

        composeRule.setContent {
            val isDuplex = liveModeState == LivePersonaMode.ICYNIGMA_DUPLEX
            IcynigmaTheme(themePresetId = activeTheme) {
                LiveScreen(
                    state = sampleState(
                        themePresetId = activeTheme,
                        signedIn = signedInState,
                        liveMode = liveModeState,
                        liveSubtitlesEnabled = subtitlesState
                    ),
                    liveState = if (isDuplex) NigmaLiveState.LISTENING else NigmaLiveState.SPEAKING,
                    duplexTelemetry = if (isDuplex) {
                        DuplexTelemetry(
                            isDuplexSessionActive = true,
                            expression = DuplexExpression.CURIOUS_BROW,
                            backchannelCue = "Listening (Curious)",
                            turnCount = 3
                        )
                    } else {
                        DuplexTelemetry(turnCount = 2)
                    },
                    rmsLevel = 0.65f,
                    partialTranscript = "Live theme & eye contact test",
                    ttsBackendLabel = "Android TTS",
                    voiceError = null,
                    snapshotBridge = IcynigmaCameraSnapshotBridge(),
                    onSelectAvatar = { selectedAvatar = it },
                    onSelectLivePersonaMode = { modeSwitched = it },
                    onStartListening = {},
                    onStopLive = {},
                    onStartDuplexCall = {},
                    onBargeIn = {},
                    onToggleDuplexCamera = {},
                    onToggleHandsFreeBargeIn = { handsFreeToggled = true },
                    onUpdateCameraLuma = {},
                    onToggleAutoSpeak = { autoSpeakToggled = true },
                    onToggleLiveSubtitles = {
                        subtitlesToggled = true
                        subtitlesState = it
                    },
                    onOpenFaceEvolution = { evolvedClicked = true },
                    onOpenImeAuth = { unlockClicks++ }
                )
            }
        }

        // 1. Guest lock gate
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_unlock_ime_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, unlockClicks)

        // 2. Signed-in NIGMA_TURN with Spoken Voice Priority (subtitles OFF -> transcript hidden)
        composeRule.runOnIdle {
            activeTheme = "cryo_frost_glass"
            signedInState = true
            liveModeState = LivePersonaMode.NIGMA_TURN
            subtitlesState = false
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audio_frequency_wave_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Spoken Voice Priority").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("You: \"Live theme & eye contact test\"").fetchSemanticsNodes().size)

        // Toggle subtitles ON -> transcript appears
        composeRule.onNodeWithTag("live_subtitles_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(subtitlesToggled)
        composeRule.onNodeWithText("Live Subtitles On").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("You: \"Live theme & eye contact test\"").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("live_evolve_face_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_autospeak_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_avatar_state_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_mode_icynigma_duplex").performScrollTo().performClick()
        composeRule.onNodeWithTag("voice_recording_wave_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("live_mic_action_button").performScrollTo().assertIsDisplayed()
        composeRule.waitForIdle()

        assertTrue(evolvedClicked)
        assertTrue(autoSpeakToggled)
        assertEquals(2, selectedAvatar)
        assertEquals(LivePersonaMode.ICYNIGMA_DUPLEX, modeSwitched)

        // 3. Signed-in ICYNIGMA_DUPLEX mode
        composeRule.runOnIdle {
            activeTheme = "alabaster_jade_prism"
            liveModeState = LivePersonaMode.ICYNIGMA_DUPLEX
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("icynigma_flow_duplex_stage").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("audio_frequency_wave_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_recording_wave_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duplex_camera_toggle_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duplex_call_action_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duplex_cut_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duplex_barge_in_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(handsFreeToggled)
    }

    @Test
    fun modelsScreen_allButtonsSwitchesAndTerminalShortcutWorkInLightTheme() {
        var scanned = false
        var terminalOpened = false
        var offlineToggled = false
        var crewClicked: CrewMember? = null
        var cloudClicked = ""

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "cryo_frost_glass") {
                ModelsScreen(
                    state = sampleState(themePresetId = "cryo_frost_glass", isDeveloperUnlocked = true),
                    onScanOllama = { scanned = true },
                    onSelectModel = {},
                    onPullOllamaModel = {},
                    onSelectPreferredCloudModel = { cloudClicked = it },
                    onSelectCrewLock = { crewClicked = it },
                    onOpenTerminal = { terminalOpened = true },
                    onToggleGeminiFallback = {},
                    onImportGguf = {},
                    onSetDefaultGguf = {},
                    onDeleteGguf = {},
                    onLoadLociModel = {},
                    onDownloadLociModel = {},
                    onCancelLociDownload = {},
                    onDeleteLociModel = {},
                    onToggleForceOfflineMode = { offlineToggled = true }
                )
            }
        }
        composeRule.waitForIdle()
        val listMatcher = hasScrollToNodeAction()
        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("scan_ollama_button"))
        composeRule.onNodeWithTag("scan_ollama_button").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("force_offline_switch"))
        composeRule.onNodeWithTag("force_offline_switch").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("models_open_terminal_button"))
        composeRule.onNodeWithTag("models_open_terminal_button").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("crew_model_card_forge"))
        composeRule.onNodeWithTag("crew_model_card_forge").performClick()

        val firstCloudTag = "cloud_model_card_${IcynigmaDefaults.topFreeCloudModels.first().id}"
        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag(firstCloudTag))
        composeRule.onNodeWithTag(firstCloudTag).performClick()

        composeRule.waitForIdle()
        assertTrue(scanned)
        assertTrue(offlineToggled)
        assertTrue(terminalOpened)
        assertEquals(CrewMember.FORGE, crewClicked)
        assertTrue(cloudClicked.isNotBlank())
    }

    @Test
    fun memoryCleanSlateAndSettingsUniversalHubRecommendationsWork() {
        var stage by mutableStateOf("memory")
        var activeTheme by mutableStateOf("alabaster_jade_prism")
        var pickedTheme = ""
        var terminalOpened = false
        var torToggled = false
        var universalSaved = false
        var recAdded = false
        var ttsTested = false
        var factAdded = false

        composeRule.setContent {
            IcynigmaTheme(themePresetId = activeTheme) {
                if (stage == "memory") {
                    MemoryScreen(
                        state = sampleState(themePresetId = activeTheme).copy(
                            memoryFacts = emptyList(),
                            sessionMemories = emptyList()
                        ),
                        onAddMemoryFact = { _, _, _ -> factAdded = true },
                        onTogglePinFact = {},
                        onDeleteFact = {},
                        onAddSessionMemory = { _, _, _ -> },
                        onTogglePinSessionMemory = {},
                        onDeleteSessionMemory = {}
                    )
                } else {
                    SettingsScreen(
                        state = sampleState(themePresetId = activeTheme, isDeveloperUnlocked = true),
                        ttsState = TtsPlaybackState(isReady = true),
                        onOpenImeAuth = {},
                        onOpenFaceEvolution = {},
                        onSelectAvatar = {},
                        onToggleOllamaAutoConnect = {},
                        onUpdateOllamaUrl = {},
                        onToggleWebSearch = {},
                        onToggleGeminiFallback = {},
                        onToggleVoiceAutoSpeak = {},
                        onToggleChatAutoSpeak = {},
                        onUpdateTtsSettings = { _, _ -> },
                        onTestTts = { ttsTested = true },
                        onStopTts = {},
                        onSaveElevenLabs = { _, _ -> },
                        onSaveFreeCloudKeys = { _, _ -> },
                        onAddConnector = { _, _, _ -> },
                        onToggleConnector = {},
                        onTestConnector = {},
                        onRunConnector = { _, _ -> },
                        onDeleteConnector = {},
                        onUpdateThemePreset = { pickedTheme = it },
                        onToggleSoundEffects = {},
                        onToggleLiveSubtitles = {},
                        onToggleTorRouting = { torToggled = true },
                        onSaveUniversalConfig = { _, _, _, _, _, _, _, _, _, _, _, _ -> universalSaved = true },
                        onAddRecommendedMcp = { _, _, _ -> recAdded = true },
                        onOpenTerminal = { terminalOpened = true }
                    )
                }
            }
        }

        // 1. Clean-slate MemoryScreen (no Rogue tab)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("memory_facts_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("add_memory_fact_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithTag("tab_session_memories").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("session_memories_empty_state").assertIsDisplayed()
        assertTrue(factAdded)

        // 2. SettingsScreen: Terminal launch, Tor switch, Universal API Hub, Recommendations, Theme, TTS
        composeRule.runOnIdle {
            stage = "settings"
            activeTheme = "solar_amber_forge"
        }
        composeRule.waitForIdle()
        val listMatcher = hasScrollToNodeAction()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("open_terminal_button"))
        composeRule.onNodeWithTag("open_terminal_button").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("hacker_theme_switch"))
        composeRule.onNodeWithTag("hacker_theme_switch").assertIsDisplayed()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("theme_preset_cryo_frost_glass"))
        composeRule.onNodeWithTag("theme_preset_cryo_frost_glass").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("universal_provider_dropdown"))
        composeRule.onNodeWithTag("universal_provider_dropdown").assertIsDisplayed()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("save_universal_api_button"))
        composeRule.onNodeWithTag("save_universal_api_button").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("recommended_connectors_card"))
        composeRule.onNodeWithTag("recommended_connectors_card").assertIsDisplayed()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("tor_routing_switch"))
        composeRule.onNodeWithTag("tor_routing_switch").performSemanticsAction(SemanticsActions.OnClick)

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("test_tts_button"))
        composeRule.onNodeWithTag("test_tts_button").performClick()
        composeRule.waitForIdle()

        assertEquals("cryo_frost_glass", pickedTheme)
        assertTrue(terminalOpened)
        assertTrue(torToggled)
        assertTrue(universalSaved)
        assertTrue(ttsTested)
        assertFalse(recAdded) // verified present; not clicked separately
    }

    @Test
    fun terminalScreen_andScaffold_workCleanlyAcrossThemes() {
        var navigatedRoute = ""
        var executedCmd = ""
        var boundOllama = false
        var boundLlama = false
        var torChanged = false
        var askedAi = false

        val navDestinations = listOf(
            ObsidianNavDestination("chat", "Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_tab_chat"),
            ObsidianNavDestination("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_tab_settings")
        )

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "cryo_frost_glass") {
                ObsidianShellScaffold(
                    destinations = navDestinations,
                    currentRoute = "chat",
                    onNavigate = { navigatedRoute = it }
                ) {
                    TerminalScreen(
                        terminalState = TerminalUiState(
                            cwd = "/data/user/0/com.example/files/linux_home",
                            lines = listOf(
                                TerminalLine(1L, "Icynigma Linux Environment ready."),
                                TerminalLine(2L, "$ uname -a"),
                                TerminalLine(3L, "Linux android arm64")
                            ),
                            daemons = listOf(
                                DaemonStatus(DaemonKind.OLLAMA, isRunning = false, portOpen = false),
                                DaemonStatus(DaemonKind.LLAMA_SERVER, isRunning = false, portOpen = false),
                                DaemonStatus(DaemonKind.TOR, isRunning = false, portOpen = false)
                            )
                        ),
                        torRoutingEnabled = false,
                        torSocksPort = 9050,
                        onBack = {},
                        onRunCommand = { executedCmd = it },
                        onClearOutput = {},
                        onStartDaemon = {},
                        onStopDaemon = {},
                        onRefreshPorts = {},
                        onBindOllama = { boundOllama = true },
                        onBindLlamaServer = { boundLlama = true },
                        onToggleTorRouting = { _, _ -> torChanged = true },
                        onSendOutputToAi = { askedAi = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_settings").performClick()
        composeRule.onNodeWithTag("terminal_bind_ollama_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("terminal_bind_llama_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("terminal_tor_switch")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("terminal_send_to_ai_button").performClick()
        composeRule.onNodeWithTag("terminal_command_input").performTextReplacement("status")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("terminal_run_button").performClick()
        composeRule.waitForIdle()

        assertEquals("settings", navigatedRoute)
        assertTrue(boundOllama)
        assertTrue(boundLlama)
        assertTrue(torChanged)
        assertTrue(askedAi)
        assertEquals("status", executedCmd)
    }

    @Test
    fun sheetsAndAvatarContainer_workAcrossAllThemes() {
        var sheetStage by mutableStateOf("avatars")
        var signedInHandle = ""
        var generatedFace = false
        var selectedAvatarId = 0

        composeRule.setContent {
            when (sheetStage) {
                "avatars" -> IcynigmaTheme(themePresetId = "cryo_frost_glass") {
                    AvatarStatesContainer(
                        selectedAvatarId = 1,
                        onSelectAvatar = { selectedAvatarId = it.id }
                    )
                }
                "ime" -> IcynigmaTheme(themePresetId = "alabaster_jade_prism") {
                    ImeAuthSheet(
                        gateReason = "Test gate reason",
                        activeAccount = null,
                        savedAccounts = emptyList(),
                        onSignIn = { handle, _, _ -> signedInHandle = handle },
                        onSwitchAccount = {},
                        onSignOutToGuest = {},
                        onDismiss = {}
                    )
                }
                else -> IcynigmaTheme(themePresetId = "solar_amber_forge") {
                    FaceEvolutionSheet(
                        activeCustomFacePath = "",
                        activeFaceTitle = "Default 3D",
                        savedSelfPrompt = "Warm anime companion",
                        savedReflection = "Adaptive persona",
                        digest = InteractionPersonaDigest(
                            totalUserTurns = 12,
                            duplexTurns = 4,
                            vaultCount = 2,
                            dominantCrew = CrewMember.ORACLE,
                            communicationStyle = "Analytical",
                            topThemes = listOf("AI", "Audio"),
                            activeModelId = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL,
                            summaryBullet = "12 turns • Strategist"
                        ),
                        faceGenState = FaceGenUiState.Idle,
                        savedGeneratedFacePaths = emptyList(),
                        onGenerateFromUsage = { generatedFace = true },
                        onSelectSavedFace = { _, _ -> },
                        onResetToDefault = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("avatar_filter_female").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("avatar_option_5").performClick()
        composeRule.waitForIdle()
        assertEquals(5, selectedAvatarId)

        composeRule.runOnIdle { sheetStage = "ime" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ime_handle_input").performScrollTo().performTextReplacement("alex_v2")
        composeRule.onNodeWithTag("ime_sign_in_confirm_button")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("alex_v2", signedInHandle)

        composeRule.runOnIdle { sheetStage = "face" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("evolve_face_generate_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(generatedFace)
    }

    @Test
    fun allCustomAnimations_advanceSmoothlyAcrossKeyframesWithoutCrash() {
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IcynigmaFlowDuplexStage(
                        liveState = NigmaLiveState.LISTENING,
                        telemetry = DuplexTelemetry(
                            isDuplexSessionActive = true,
                            isCameraEnabled = true,
                            expression = DuplexExpression.BACKCHANNEL_MHM,
                            backchannelCue = "Mhm...",
                            firstAudioLatencyMs = 140L
                        ),
                        rmsLevel = 0.72f,
                        avatarId = 3,
                        snapshotBridge = IcynigmaCameraSnapshotBridge(),
                        onBargeIn = {},
                        onCameraLumaUpdated = {}
                    )
                    Nigma01LiveAvatar(
                        liveState = NigmaLiveState.SPEAKING,
                        rmsLevel = 0.85f,
                        avatarId = 1,
                        modifier = Modifier
                            .size(220.dp)
                            .testTag("anim_nigma_01_avatar")
                    )
                    Living3DIcynigmaPortrait(
                        liveState = NigmaLiveState.THINKING,
                        rmsLevel = 0.6f,
                        stateAccent = MaterialTheme.colorScheme.primary,
                        crestAccent = MaterialTheme.colorScheme.tertiary,
                        expression = DuplexExpression.CURIOUS_BROW,
                        isCameraEnabled = true,
                        modifier = Modifier
                            .size(160.dp)
                            .testTag("anim_standalone_living_face")
                    )
                    CyberAvatarPortrait(
                        avatarId = 7,
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("anim_cyber_avatar"),
                        isSelected = true
                    )
                    AudioFrequencyWaveVisualizer(
                        liveState = NigmaLiveState.LISTENING,
                        rmsLevel = 0.78f,
                        isRecordingActive = true
                    )
                    VoiceRecordingWaveStrip(
                        liveState = NigmaLiveState.LISTENING,
                        rmsLevel = 0.78f
                    )
                    IdlePromptAlienAnimation()
                }
            }
        }

        composeRule.mainClock.advanceTimeByFrame()
        listOf(16L, 250L, 600L, 1200L, 1290L, 140L).forEach { deltaMs ->
            composeRule.mainClock.advanceTimeBy(deltaMs)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("icynigma_flow_duplex_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("icynigma_living_3d_face", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("anim_nigma_01_avatar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("anim_standalone_living_face").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("anim_cyber_avatar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("audio_frequency_wave_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_recording_wave_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("idle_prompt_alien_animation").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun perAccountMemoryIsolation_startsCleanSlateAndNeverLeaksAcrossUsers() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        try {
            val repo = IcynigmaRepository(db)
            assertTrue(repo.getPinnedFactsSnapshot("guest").isEmpty())
            assertTrue(repo.getPinnedFactsSnapshot("maya").isEmpty())

            repo.saveMemoryFact(
                MemoryFactEntity(
                    accountHandle = "maya",
                    category = "Preference",
                    title = "Greeting",
                    content = "Maya likes calm jazz references",
                    isPinned = true
                )
            )
            val mayaFacts = repo.getPinnedFactsSnapshot("maya")
            val guestFacts = repo.getPinnedFactsSnapshot("guest")
            assertEquals(1, mayaFacts.size)
            assertTrue(guestFacts.isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun linuxTerminalEngine_universalCatalogAndProxyWorkEndToEnd() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = LinuxTerminalEngine(context)
        try {
            val pwdOut = engine.runCommand("pwd")
            assertTrue(pwdOut.contains("linux_home"))

            val exportOut = engine.runCommand("export TEST_VAR=icynigma_ok")
            assertEquals("TEST_VAR=icynigma_ok", exportOut)

            val helpOut = engine.runCommand("help")
            assertTrue(helpOut.contains("ollama serve"))

            val statusOut = engine.runCommand("status")
            assertTrue(statusOut.contains("Ollama Server"))
            assertTrue(statusOut.contains("llama-server"))
            assertTrue(statusOut.contains("Tor SOCKS5 Proxy"))
        } finally {
            engine.close()
        }

        // Verify Tor proxy bypasses loopback and routes external hosts
        AppNetworkProxy.configure(enabled = true, port = 9050)
        assertTrue(AppNetworkProxy.isTorEnabled)
        assertTrue(AppNetworkProxy.isLocalHost("127.0.0.1"))
        assertTrue(AppNetworkProxy.isLocalHost("localhost"))
        assertFalse(AppNetworkProxy.isLocalHost("api.openai.com"))
        AppNetworkProxy.configure(enabled = false, port = 9050)

        // Verify Universal Drop-In API catalog & Silent Unavailable message
        val ids = UniversalCatalog.providers.map { it.id }.toSet()
        listOf(
            "google_ai_studio", "openai", "claude", "claude_code",
            "opencode", "mistral", "deepseek", "huggingface", "openrouter", "groq", "custom"
        ).forEach { expectedId ->
            assertTrue("Missing provider $expectedId", ids.contains(expectedId))
        }
        assertTrue(UniversalCatalog.recommendations.size >= 3)
        assertTrue(UniversalCatalog.recommendations.none { it.mcpUrl != null })
        assertEquals("", UniversalCatalog.sanitizeSecret("placeholder"))
        assertEquals("", UniversalCatalog.sanitizeSecret("OPENAI_API_KEY_DEFAULT_VALUE"))
        assertEquals("sk-real-key", UniversalCatalog.sanitizeSecret("sk-real-key"))
        assertEquals("ICynigma cannot respond at this time.", HybridAiRouter.SILENT_UNAVAILABLE_MESSAGE)
    }

    @Test
    fun adaptivePromptScenesAndHackerMode_rotateAndRenderSmoothly() {
        // 1. Verify deterministic rotation every 5th prompt
        assertEquals(0, resolvePromptSceneIndex(0))
        assertEquals(0, resolvePromptSceneIndex(4))
        assertEquals(1, resolvePromptSceneIndex(5))
        assertEquals(2, resolvePromptSceneIndex(10))
        assertEquals(3, resolvePromptSceneIndex(15))
        assertEquals(4, resolvePromptSceneIndex(20))
        assertEquals(0, resolvePromptSceneIndex(25))

        // 2. Verify mood priority: Hacker -> Offline -> Local -> Cloud -> Original AI
        assertEquals(
            PromptAnimationMood.HACKER,
            resolvePromptAnimationMood(false, true, RouteOrigin.LOCAL_OFFLINE_AGENT, "loci:tiny.gguf", true)
        )
        assertEquals(
            PromptAnimationMood.OFFLINE,
            resolvePromptAnimationMood(false, false, RouteOrigin.GEMINI_CLOUD_FALLBACK, "gemini-2.5-flash", false)
        )
        assertEquals(
            PromptAnimationMood.LOCAL_MODEL,
            resolvePromptAnimationMood(true, false, RouteOrigin.OLLAMA_PRIMARY, "ollama:qwen", false)
        )
        assertEquals(
            PromptAnimationMood.CLOUD_LLM,
            resolvePromptAnimationMood(true, false, RouteOrigin.FREE_CLOUD_OPEN, "openrouter:llama", false)
        )
        assertEquals(
            PromptAnimationMood.ORIGINAL_AI,
            resolvePromptAnimationMood(true, false, RouteOrigin.GEMINI_CLOUD_FALLBACK, "", false)
        )

        // 3. Render all 5 distinct scenes under Hacker Mode monospace green-on-black theme
        var promptCount by mutableStateOf(0)
        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian", hackerThemeEnabled = true) {
                AdaptiveIdlePromptStage(
                    userPromptCount = promptCount,
                    isInternetOnline = true,
                    forceOfflineMode = false,
                    activeRouteOrigin = RouteOrigin.GEMINI_CLOUD_FALLBACK,
                    selectedModelId = "",
                    hackerThemeEnabled = true
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("idle_prompt_alien_animation").assertIsDisplayed()

        composeRule.runOnIdle { promptCount = 5 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("idle_prompt_scene_orbital").assertIsDisplayed()

        composeRule.runOnIdle { promptCount = 10 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("idle_prompt_scene_quantum").assertIsDisplayed()

        composeRule.runOnIdle { promptCount = 15 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("idle_prompt_scene_asteroid").assertIsDisplayed()

        composeRule.runOnIdle { promptCount = 20 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("idle_prompt_scene_radar").assertIsDisplayed()
    }
}

