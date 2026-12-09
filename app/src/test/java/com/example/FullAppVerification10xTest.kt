package com.example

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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.codereddit.CodeRedditScreen
import com.example.codereddit.CodeRedditUiState
import com.example.codereddit.RedditPostItem
import com.example.controlroom.ControlRoomScreen
import com.example.controlroom.ControlRoomUiState
import com.example.controlroom.data.GraphNodeEntity
import com.example.data.local.AiSessionMemoryEntity
import com.example.data.local.AppPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.ImeAccountEntity
import com.example.data.local.MemoryFactEntity
import com.example.domain.CrewMember
import com.example.domain.DuplexExpression
import com.example.domain.DuplexTelemetry
import com.example.domain.FaceGenUiState
import com.example.domain.IcynigmaDefaults
import com.example.domain.InteractionPersonaDigest
import com.example.domain.LivePersonaMode
import com.example.domain.NigmaLiveState
import com.example.domain.OllamaModelInfo
import com.example.domain.RogueWorkspaceFile
import com.example.ui.AppUiState
import com.example.ui.base.ObsidianNavDestination
import com.example.ui.base.ObsidianShellScaffold
import com.example.ui.components.AvatarStatesContainer
import com.example.ui.components.CyberAvatarPortrait
import com.example.ui.components.FaceEvolutionSheet
import com.example.ui.components.IcynigmaCameraSnapshotBridge
import com.example.ui.components.IcynigmaFlowDuplexStage
import com.example.ui.components.ImeAuthSheet
import com.example.ui.components.Living3DIcynigmaPortrait
import com.example.ui.components.Nigma01LiveAvatar
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.IcynigmaTheme
import com.example.ui.theme.LocalIcynigmaGlassTokens
import com.example.voice.TtsPlaybackState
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
        handle = "inomokgoko",
        displayName = "IME Operative",
        avatarId = 1,
        isSignedIn = true
    )

    private fun sampleState(
        themePresetId: String = "void_obsidian",
        signedIn: Boolean = true,
        composerText: String = "hello",
        liveMode: LivePersonaMode = LivePersonaMode.NIGMA_TURN,
        showTapTempo: Boolean = false
    ): AppUiState {
        val acc = if (signedIn) sampleAccount() else null
        return AppUiState(
            preferences = AppPreferences(themePresetId = themePresetId),
            activeAccount = acc,
            savedAccounts = listOfNotNull(acc),
            threads = listOf(
                ChatThreadEntity(id = 1L, title = "Frostbite Session"),
                ChatThreadEntity(id = 2L, title = "ControlRoom Trace")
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
                    content = "Pulse crew online at 113 BPM.",
                    providerTag = "inomokgoko/icynigma.ai",
                    toolTrace = "FrostbiteStudio"
                )
            ),
            composerText = composerText,
            discoveredOllamaModels = listOf(
                OllamaModelInfo(name = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL, family = "inomokgoko"),
                OllamaModelInfo(name = IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL, family = "qwen")
            ),
            memoryFacts = listOf(
                MemoryFactEntity(
                    id = 1L,
                    category = "System",
                    title = "Zero-URL Ollama",
                    content = "Auto route enabled",
                    isPinned = true
                )
            ),
            sessionMemories = listOf(
                AiSessionMemoryEntity(
                    id = 1L,
                    threadId = 1L,
                    sessionTitle = "Core",
                    memoryKey = "crew_lock",
                    summary = "Oracle default",
                    contextTags = "oracle,core",
                    isPinned = true
                )
            ),
            rogueFiles = listOf(
                RogueWorkspaceFile(
                    name = "ROGUE_CORE_NOTES.md",
                    sizeBytes = 128L,
                    updatedAt = 1L,
                    preview = "Ready"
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

        // Distinct primary accents & distinct backgrounds across dark pair and light pair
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
        var spokeMsgId = -1L

        composeRule.setContent {
            IcynigmaTheme(themePresetId = activeTheme) {
                ChatScreen(
                    state = sampleState(themePresetId = activeTheme),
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
                    onDismissBanner = {}
                )
            }
        }

        allThemePresets.forEach { preset ->
            composeRule.runOnIdle { activeTheme = preset }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("chat_composer_input").assertIsDisplayed()
        }

        // Exercise interactive chat controls
        composeRule.onNodeWithTag("crew_chip_pulse").performScrollTo().performClick()
        composeRule.onNodeWithTag("toggle_web_search_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("toggle_council_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("open_tap_tempo_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("toggle_chat_autospeak_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("chat_send_button").performClick()
        composeRule.onNodeWithTag("quick_live_button").performClick()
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
        assertTrue(imeOpened >= 1)
        assertEquals(11L, spokeMsgId)
        assertTrue(threadCreated >= 1)
    }

    @Test
    fun chatEmptyState_quickPromptsAndTapTempoDialogWorkInLightTheme() {
        var tappedBeat = false
        var insertedBpm = false

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "cryo_frost_glass") {
                ChatScreen(
                    state = sampleState(themePresetId = "cryo_frost_glass", showTapTempo = true).copy(
                        messages = emptyList(),
                        composerText = ""
                    ),
                    ttsState = TtsPlaybackState(isReady = true),
                    onComposerChange = {},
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
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_tap_pad_button").performClick()
        composeRule.onNodeWithText("Send Grid to Chat").performClick()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()
        assertTrue(tappedBeat)
        assertTrue(insertedBpm)
    }

    @Test
    fun liveScreen_guestGateAndSignedInTurnAndDuplexModesWorkAcrossThemes() {
        var activeTheme by mutableStateOf("solar_amber_forge")
        var signedInState by mutableStateOf(false)
        var liveModeState by mutableStateOf(LivePersonaMode.NIGMA_TURN)

        var unlockClicks = 0
        var modeSwitched: LivePersonaMode? = null
        var evolvedClicked = false
        var selectedAvatar = 1
        var handsFreeToggled = false
        var autoSpeakToggled = false

        composeRule.setContent {
            val isDuplex = liveModeState == LivePersonaMode.ICYNIGMA_DUPLEX
            IcynigmaTheme(themePresetId = activeTheme) {
                LiveScreen(
                    state = sampleState(
                        themePresetId = activeTheme,
                        signedIn = signedInState,
                        liveMode = liveModeState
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
                    partialTranscript = "Live theme & duplex test",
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
                    onOpenFaceEvolution = { evolvedClicked = true },
                    onOpenImeAuth = { unlockClicks++ }
                )
            }
        }

        // 1. Guest lock gate in Solar Amber Forge
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_unlock_ime_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, unlockClicks)

        // 2. Signed-in NIGMA_TURN mode in Cryo Frost Glass
        composeRule.runOnIdle {
            activeTheme = "cryo_frost_glass"
            signedInState = true
            liveModeState = LivePersonaMode.NIGMA_TURN
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_evolve_face_button").performClick()
        composeRule.onNodeWithTag("live_autospeak_toggle").performClick()
        composeRule.onNodeWithTag("live_avatar_state_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_mode_icynigma_duplex").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_mic_action_button").performScrollTo().assertIsDisplayed()
        composeRule.waitForIdle()

        assertTrue(evolvedClicked)
        assertTrue(autoSpeakToggled)
        assertEquals(2, selectedAvatar)
        assertEquals(LivePersonaMode.ICYNIGMA_DUPLEX, modeSwitched)

        // 3. Signed-in ICYNIGMA_DUPLEX mode in Alabaster Jade Prism
        composeRule.runOnIdle {
            activeTheme = "alabaster_jade_prism"
            liveModeState = LivePersonaMode.ICYNIGMA_DUPLEX
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("icynigma_flow_duplex_stage").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duplex_camera_toggle_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duplex_call_action_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duplex_cut_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("duplex_barge_in_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(handsFreeToggled)
    }

    @Test
    fun modelsScreen_allButtonsSwitchesAndCardsWorkInLightTheme() {
        var scanned = false
        var doctorRan = false
        var offlineToggled = false
        var crewClicked: CrewMember? = null
        var cloudClicked = ""

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "cryo_frost_glass") {
                ModelsScreen(
                    state = sampleState(themePresetId = "cryo_frost_glass"),
                    onScanOllama = { scanned = true },
                    onSelectModel = {},
                    onPullOllamaModel = {},
                    onSelectPreferredCloudModel = { cloudClicked = it },
                    onSelectCrewLock = { crewClicked = it },
                    onRunDoctor = { doctorRan = true },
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
        composeRule.onNodeWithTag("scan_ollama_button").performClick()

        val listMatcher = hasScrollToNodeAction()
        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("force_offline_switch"))
        composeRule.onNodeWithTag("force_offline_switch").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("run_doctor_button"))
        composeRule.onNodeWithTag("run_doctor_button").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("crew_model_card_forge"))
        composeRule.onNodeWithTag("crew_model_card_forge").performClick()

        val firstCloudTag = "cloud_model_card_${IcynigmaDefaults.topFreeCloudModels.first().id}"
        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag(firstCloudTag))
        composeRule.onNodeWithTag(firstCloudTag).performClick()

        composeRule.waitForIdle()
        assertTrue(scanned)
        assertTrue(offlineToggled)
        assertTrue(doctorRan)
        assertEquals(CrewMember.FORGE, crewClicked)
        assertTrue(cloudClicked.isNotBlank())
    }

    @Test
    fun memoryAndSettingsScreens_tabsDialogsAndThemeSwitchersWork() {
        var stage by mutableStateOf("memory")
        var activeTheme by mutableStateOf("alabaster_jade_prism")
        var pickedTheme = ""
        var controlOpened = false
        var redditOpened = false
        var ttsTested = false
        var factAdded = false

        composeRule.setContent {
            IcynigmaTheme(themePresetId = activeTheme) {
                if (stage == "memory") {
                    MemoryScreen(
                        state = sampleState(themePresetId = activeTheme),
                        onAddMemoryFact = { _, _, _ -> factAdded = true },
                        onTogglePinFact = {},
                        onDeleteFact = {},
                        onAddSessionMemory = { _, _, _ -> },
                        onTogglePinSessionMemory = {},
                        onDeleteSessionMemory = {},
                        onSaveRogueFile = { _, _ -> },
                        onReadRogueFile = { Result.success("") },
                        onDeleteRogueFile = {}
                    )
                } else {
                    SettingsScreen(
                        state = sampleState(themePresetId = activeTheme),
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
                        onOpenControlRoom = { controlOpened = true },
                        onOpenCodeReddit = { redditOpened = true }
                    )
                }
            }
        }

        // 1. MemoryScreen tabs & dialog in Alabaster Jade Prism
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_memory_fact_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithTag("tab_session_memories").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_session_memory_button").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_rogue_workspace").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_rogue_file_button").assertIsDisplayed()
        assertTrue(factAdded)

        // 2. SettingsScreen theme gallery, side modules & TTS in Solar Amber Forge
        composeRule.runOnIdle {
            stage = "settings"
            activeTheme = "solar_amber_forge"
        }
        composeRule.waitForIdle()
        val listMatcher = hasScrollToNodeAction()
        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("theme_preset_cryo_frost_glass"))
        composeRule.onNodeWithTag("theme_preset_cryo_frost_glass").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("open_controlroom_button"))
        composeRule.onNodeWithTag("open_controlroom_button").performClick()
        composeRule.onNodeWithTag("open_codereddit_button").performClick()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("test_tts_button"))
        composeRule.onNodeWithTag("test_tts_button").performClick()
        composeRule.waitForIdle()

        assertEquals("cryo_frost_glass", pickedTheme)
        assertTrue(controlOpened)
        assertTrue(redditOpened)
        assertTrue(ttsTested)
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
                        savedSelfPrompt = "Crystalline visor prompt",
                        savedReflection = "Adaptive crew intelligence",
                        digest = InteractionPersonaDigest(
                            totalUserTurns = 12,
                            duplexTurns = 4,
                            vaultCount = 2,
                            dominantCrew = CrewMember.ORACLE,
                            communicationStyle = "Analytical",
                            topThemes = listOf("AI", "Audio"),
                            activeModelId = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL,
                            summaryBullet = "12 turns • ORACLE lead"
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

        // 1. AvatarStatesContainer in Cryo Frost Glass
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("avatar_filter_female").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("avatar_option_5").performClick()
        composeRule.waitForIdle()
        assertEquals(5, selectedAvatarId)

        // 2. ImeAuthSheet in Alabaster Jade Prism
        composeRule.runOnIdle { sheetStage = "ime" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ime_handle_input").performScrollTo().performTextReplacement("inomokgoko_v2")
        composeRule.onNodeWithTag("ime_sign_in_confirm_button")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("inomokgoko_v2", signedInHandle)

        // 3. FaceEvolutionSheet in Solar Amber Forge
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
                }
            }
        }

        // Advance across blink, breath, shard orbit, and shimmer keyframes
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
    }

    @Test
    fun controlRoomAndScaffold_adaptiveNavAndSimulatorControlsWork() {
        var navigatedRoute = ""
        var checkpointSaved = false
        var addedNodeLabel = ""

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
                    ControlRoomScreen(
                        state = ControlRoomUiState(
                            isAccessibilityEnabled = false,
                            useFallbackSimulator = true,
                            graphNodes = listOf(
                                GraphNodeEntity(id = 1L, label = "Wi-Fi", category = "SYSTEM", propertiesJson = "{}")
                            ),
                            activeTaskPrompt = "Go Home",
                            executionLogs = listOf(">>> Planning", "<<< Completed")
                        ),
                        onBack = {},
                        onPromptChange = {},
                        onExecuteTask = {},
                        onToggleSimulator = {},
                        onSimulateNodeClick = {},
                        onSimulatorHome = {},
                        onSimulatorBack = {},
                        onAddMemory = { label, _ -> addedNodeLabel = label },
                        onDeleteMemory = {},
                        onSaveCheckpoint = { checkpointSaved = true },
                        onDismissBanner = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_settings").performClick()
        composeRule.onNodeWithTag("controlroom_checkpoint_button").performClick()

        val verticalLazyList = hasScrollToNodeAction() and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("controlroom_add_node_button"))
        composeRule.onNodeWithTag("controlroom_add_node_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save Node").performClick()
        composeRule.waitForIdle()

        assertEquals("settings", navigatedRoute)
        assertTrue(checkpointSaved)
        assertEquals("", addedNodeLabel)
    }

    @Test
    fun codeRedditWideAndCompactLayouts_renderInAllThemes() {
        var activeTheme by mutableStateOf(allThemePresets.first())
        var refreshed = false
        val post = RedditPostItem(
            id = "99",
            title = "Jetpack Compose 3D Liquid Glass",
            author = "builder",
            subreddit = "androiddev",
            score = 256,
            numComments = 42,
            permalink = "/r/androiddev/99",
            selftext = "Specular borders!",
            codeSnippet = "fun renderGlass() {}"
        )

        composeRule.setContent {
            IcynigmaTheme(themePresetId = activeTheme) {
                CodeRedditScreen(
                    state = CodeRedditUiState(
                        selectedSubreddit = "r/androiddev",
                        posts = listOf(post),
                        selectedPost = post,
                        activeFileName = "thread_99.rs",
                        fileContent = post.codeSnippet
                    ),
                    onBack = {},
                    onSelectSubreddit = { refreshed = true },
                    onSelectPost = {}
                )
            }
        }

        allThemePresets.forEach { preset ->
            composeRule.runOnIdle { activeTheme = preset }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("codereddit_refresh_button").assertIsDisplayed()
        }

        composeRule.onNodeWithTag("codereddit_refresh_button").performClick()
        composeRule.waitForIdle()
        assertTrue(refreshed)
    }
}
