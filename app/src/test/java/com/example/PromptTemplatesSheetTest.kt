package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.data.local.PromptTemplateEntity
import com.example.ui.AppUiState
import com.example.ui.components.SavedPromptTemplatesSheet
import com.example.ui.screens.ChatScreen
import com.example.ui.theme.IcynigmaTheme
import com.example.voice.TtsPlaybackState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class PromptTemplatesSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun roomPromptTemplates_seedCrudAndRestoreWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        try {
            val repo = IcynigmaRepository(db)
            repo.ensureDefaultSeedData()

            val seeded = repo.promptTemplates.first()
            assertEquals(6, seeded.size)
            assertTrue(seeded.all { it.isPreset })

            val insertedId = repo.savePromptTemplate(
                title = "Security Audit Brief",
                category = "Coding",
                content = "Audit this diff for security vulnerabilities:\n\n[diff]"
            )
            val afterInsert = repo.promptTemplates.first()
            assertEquals(7, afterInsert.size)
            val custom = afterInsert.first { it.id == insertedId }
            assertEquals("Security Audit Brief", custom.title)
            assertEquals(false, custom.isPreset)

            repo.updatePromptTemplate(
                template = custom,
                title = "API Security Audit",
                category = "Strategy",
                content = "Check auth, rate limits, and validation:\n\n[spec]"
            )
            val afterUpdate = repo.promptTemplates.first().first { it.id == insertedId }
            assertEquals("API Security Audit", afterUpdate.title)
            assertEquals("Strategy", afterUpdate.category)

            // Deleting a preset and restoring preserves custom template and restores all 6 presets
            val presetToRemove = afterUpdate.id.let { cid ->
                repo.promptTemplates.first().first { it.id != cid && it.isPreset }
            }
            repo.deletePromptTemplate(presetToRemove.id)
            assertEquals(6, repo.promptTemplates.first().size)

            repo.restoreStarterPromptTemplates()
            val afterRestore = repo.promptTemplates.first()
            assertEquals(7, afterRestore.size)
            assertTrue(afterRestore.any { it.id == insertedId && it.title == "API Security Audit" })

            repo.deletePromptTemplate(insertedId)
            assertEquals(6, repo.promptTemplates.first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun savedPromptTemplatesSheet_filtersValidatesCreatesEditsAndDeletes() {
        var templates by mutableStateOf(
            listOf(
                PromptTemplateEntity(
                    id = 1L,
                    title = "Debug Root Cause",
                    category = "Coding",
                    content = "Find the bug root cause in [code]",
                    isPreset = true
                ),
                PromptTemplateEntity(
                    id = 2L,
                    title = "Explain Like a Mentor",
                    category = "Strategy",
                    content = "Explain [topic] clearly.",
                    isPreset = true
                )
            )
        )
        var createdTuple: Triple<String, String, String>? = null
        var updatedTuple: Triple<String, String, String>? = null
        var deletedId: Long? = null
        var selectedId: Long? = null

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian") {
                SavedPromptTemplatesSheet(
                    templates = templates,
                    onSelectTemplate = { selectedId = it.id },
                    onSaveNewTemplate = { t, c, b ->
                        createdTuple = Triple(t, c, b)
                        templates = templates + PromptTemplateEntity(3L, t, c, b, isPreset = false)
                    },
                    onUpdateTemplate = { existing, t, c, b ->
                        updatedTuple = Triple(t, c, b)
                        templates = templates.map { if (it.id == existing.id) existing.copy(title = t, category = c, content = b) else it }
                    },
                    onDeleteTemplate = { tpl ->
                        deletedId = tpl.id
                        templates = templates.filterNot { it.id == tpl.id }
                    },
                    onRestorePresets = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Search filter & empty state
        composeRule.onNodeWithTag("template_search_input").performTextInput("mentor")
        composeRule.onNodeWithTag("prompt_template_card_2").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("prompt_template_card_1").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("template_search_input").performTextReplacement("zzzz-missing")
        composeRule.onNodeWithTag("templates_empty_state").assertIsDisplayed()

        composeRule.onNodeWithTag("template_search_input").performTextReplacement("")
        composeRule.onNodeWithTag("template_filter_cat_coding").performClick()
        composeRule.onNodeWithTag("prompt_template_card_1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("prompt_template_card_2").fetchSemanticsNodes().size)

        // Tap card -> select template
        composeRule.onNodeWithTag("prompt_template_card_1").performClick()
        assertEquals(1L, selectedId)

        // Inline editor validation + create
        composeRule.onNodeWithTag("new_template_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("template_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("template_validation_error").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("template_title_input").performScrollTo().performTextInput("API Diff Check")
        composeRule.onNodeWithTag("template_content_input").performScrollTo().performTextInput("Review this endpoint diff.")
        composeRule.onNodeWithTag("template_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(Triple("API Diff Check", "Coding", "Review this endpoint diff."), createdTuple)

        // Edit newly created template
        composeRule.onNodeWithTag("edit_template_button_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("template_title_input").performScrollTo().performTextReplacement("Updated Diff Check")
        composeRule.onNodeWithTag("template_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Updated Diff Check", updatedTuple?.first)

        // Delete with confirmation
        composeRule.onNodeWithTag("delete_template_button_3").performClick()
        composeRule.onNodeWithTag("confirm_delete_template_button").performClick()
        composeRule.waitForIdle()
        assertEquals(3L, deletedId)
        assertEquals(0, composeRule.onAllNodesWithTag("prompt_template_card_3").fetchSemanticsNodes().size)
    }

    @Test
    fun chatScreen_tappingTemplateFillsPromptBarAndHidesIdleAnimation() {
        var composer by mutableStateOf("")
        val preset = PromptTemplateEntity(
            id = 42L,
            title = "Quick Refactor",
            category = "Coding",
            content = "Refactor this function for clarity:\n[paste code]",
            isPreset = true
        )

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian", hackerThemeEnabled = true) {
                ChatScreen(
                    state = AppUiState(
                        composerText = composer,
                        promptTemplates = listOf(preset)
                    ),
                    ttsState = TtsPlaybackState(isReady = true),
                    onComposerChange = { composer = it },
                    onSendPrompt = {},
                    onStopGeneration = {},
                    onToggleWebSearch = {},
                    onToggleCouncil = {},
                    onSelectCrewLock = {},
                    onOpenTapTempo = {},
                    onRecordTap = {},
                    onResetTaps = {},
                    onInsertTapBpm = {},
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
                    onApplyTemplate = { composer = it.content },
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Animation plays inside empty prompt bar initially
        composeRule.onNodeWithTag("idle_prompt_alien_animation").assertIsDisplayed()

        // Open sheet via Templates chip & tap preset
        composeRule.onNodeWithTag("open_prompt_templates_chip").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("prompt_templates_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Quick Refactor").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        // Sheet closed, prompt bar populated, embedded animation dismissed
        assertEquals(preset.content, composer)
        assertEquals(0, composeRule.onAllNodesWithTag("prompt_templates_sheet").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("idle_prompt_alien_animation").fetchSemanticsNodes().size)
    }
}
