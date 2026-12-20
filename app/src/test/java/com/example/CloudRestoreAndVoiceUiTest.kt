package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.MemoryFactEntity
import com.example.data.local.PromptTemplateEntity
import com.example.domain.IcynigmaDefaults
import com.example.firebase.CloudMemoryFact
import com.example.firebase.CloudPromptTemplate
import com.example.ui.AppUiState
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.IcynigmaTheme
import com.example.voice.TtsPlaybackState
import com.example.voice.TtsVoiceOption
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h768dp-mdpi")
class CloudRestoreAndVoiceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repositoryCloudMerge_isIdempotentAndDeduplicatesCaseInsensitively() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        try {
            val repo = IcynigmaRepository(db)
            repo.ensureDefaultSeedData()

            // Existing custom memory and template
            repo.saveMemoryFact(
                MemoryFactEntity(
                    accountHandle = "alex",
                    category = "Vault",
                    title = "Workflow",
                    content = "Old workflow note",
                    isPinned = true
                )
            )
            repo.savePromptTemplate(
                title = "Release Notes",
                category = "Writing",
                content = "Old template body"
            )

            val cloudMemories = listOf(
                CloudMemoryFact(
                    id = "mem_1",
                    category = "vault",
                    title = "  workflow ",
                    content = "Updated cloud workflow note",
                    isPinned = false
                ),
                CloudMemoryFact(
                    id = "mem_2",
                    category = "Audio",
                    title = "Studio Tempo",
                    content = "Prefer 113 BPM F minor",
                    isPinned = true
                )
            )
            val cloudTemplates = listOf(
                CloudPromptTemplate(
                    id = "tpl_preset",
                    title = "Should Skip Preset",
                    category = "Coding",
                    content = "Preset content",
                    isPreset = true
                ),
                CloudPromptTemplate(
                    id = "tpl_custom_1",
                    title = "release notes",
                    category = "Writing",
                    content = "Polished cloud template body",
                    isPreset = false
                ),
                CloudPromptTemplate(
                    id = "tpl_custom_2",
                    title = "Commit Digest",
                    category = "Coding",
                    content = "Summarize git diff in 3 bullets",
                    isPreset = false
                )
            )

            val mergedMems = repo.mergeCloudMemories("alex", cloudMemories)
            val mergedTpls = repo.mergeCloudPromptTemplates(cloudTemplates)
            assertEquals(2, mergedMems)
            assertEquals(2, mergedTpls)

            val factsAfterFirst = repo.getFactsForAccountSnapshot("alex")
            assertEquals(2, factsAfterFirst.size)
            assertEquals("Updated cloud workflow note", factsAfterFirst.first { it.title == "Workflow" }.content)

            val tplsAfterFirst = repo.getAllTemplatesSnapshot().filterNot { it.isPreset }
            assertEquals(2, tplsAfterFirst.size)
            assertEquals("Polished cloud template body", tplsAfterFirst.first { it.title == "Release Notes" }.content)

            // Re-running merge with identical cloud payload makes zero duplicate rows or extra edits
            assertEquals(0, repo.mergeCloudMemories("alex", cloudMemories))
            assertEquals(0, repo.mergeCloudPromptTemplates(cloudTemplates))
            assertEquals(2, repo.getFactsForAccountSnapshot("alex").size)
            assertEquals(2, repo.getAllTemplatesSnapshot().filterNot { it.isPreset }.size)
        } finally {
            db.close()
        }
    }

    @Test
    fun wideSettingsScreen_showsTwoColumnCardsVoicePickerResetAndRestore() {
        var selectedVoice = ""
        var resetClicked = false
        var restoreClicked = false
        var stage by mutableStateOf("settings")

        val voices = listOf(
            TtsVoiceOption(name = "en-us-x-sfg-local", label = "English (US) • Natural (en-us-x-sfg-local)", localeTag = "en-US", isNetwork = false),
            TtsVoiceOption(name = "en-gb-x-gba-local", label = "English (UK) • Clear (en-gb-x-gba-local)", localeTag = "en-GB", isNetwork = false)
        )

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian") {
                if (stage == "settings") {
                    SettingsScreen(
                        state = AppUiState(
                            preferences = AppPreferences(
                                ttsSpeechRate = 1.15f,
                                ttsPitch = 0.95f,
                                ttsVoiceName = selectedVoice
                            ),
                            cloudUserUid = "alex-uid",
                            cloudUserEmail = "alex@example.com",
                            cloudSyncStatus = "Cloud ready"
                        ),
                        ttsState = TtsPlaybackState(
                            isReady = true,
                            statusLabel = "Android TTS Ready",
                            availableVoices = voices,
                            selectedVoiceName = selectedVoice
                        ),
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
                        onSelectTtsVoice = { selectedVoice = it },
                        onResetTtsSettings = { resetClicked = true },
                        onTestTts = {},
                        onStopTts = {},
                        onSaveElevenLabs = { _, _ -> },
                        onSaveFreeCloudKeys = { _, _ -> },
                        onAddConnector = { _, _, _ -> },
                        onToggleConnector = {},
                        onTestConnector = {},
                        onRunConnector = { _, _ -> },
                        onDeleteConnector = {},
                        onUpdateThemePreset = {},
                        onRestoreFirebaseCloud = { restoreClicked = true }
                    )
                } else {
                    ModelsScreen(
                        state = AppUiState(
                            preferences = AppPreferences(
                                selectedModelId = IcynigmaDefaults.topFreeCloudModels.first().id
                            )
                        ),
                        onScanOllama = {},
                        onSelectModel = {},
                        onPullOllamaModel = {},
                        onSelectPreferredCloudModel = {},
                        onSelectCrewLock = {},
                        onOpenTerminal = {},
                        onToggleGeminiFallback = {},
                        onImportGguf = {},
                        onSetDefaultGguf = {},
                        onDeleteGguf = {},
                        onLoadLociModel = {},
                        onDownloadLociModel = {},
                        onCancelLociDownload = {},
                        onDeleteLociModel = {},
                        onToggleForceOfflineMode = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Both first-row cards render side-by-side cleanly on wide 1024dp screen
        val imeBounds = composeRule.onNodeWithTag("settings_ime_profile_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val restoreBounds = composeRule.onNodeWithTag("firebase_restore_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Second column card should sit to the right on wide layout", restoreBounds.left > imeBounds.right)

        composeRule.onNodeWithTag("firebase_restore_button").performClick()
        assertTrue(restoreClicked)

        val listMatcher = hasScrollToNodeAction()
        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("tts_rate_slider"))
        composeRule.onNodeWithTag("tts_rate_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("tts_pitch_slider").assertIsDisplayed()

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("tts_voice_dropdown"))
        composeRule.onNodeWithTag("tts_voice_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tts_voice_option_0").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("en-us-x-sfg-local", selectedVoice)

        composeRule.onNode(listMatcher).performScrollToNode(hasTestTag("tts_reset_button"))
        composeRule.onNodeWithTag("tts_reset_button").performClick()
        composeRule.waitForIdle()
        assertTrue(resetClicked)

        // Verify wide ModelsScreen side-by-side cards
        composeRule.runOnIdle { stage = "models" }
        composeRule.waitForIdle()
        val firstTag = "cloud_model_card_${IcynigmaDefaults.topFreeCloudModels[0].id}"
        val secondTag = "cloud_model_card_${IcynigmaDefaults.topFreeCloudModels[1].id}"
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(firstTag))
        val firstCloudBounds = composeRule.onNodeWithTag(firstTag).fetchSemanticsNode().boundsInRoot
        val secondCloudBounds = composeRule.onNodeWithTag(secondTag).fetchSemanticsNode().boundsInRoot
        assertTrue("Models cards should arrange horizontally on 1024dp wide viewport", secondCloudBounds.left > firstCloudBounds.right)
    }
}
