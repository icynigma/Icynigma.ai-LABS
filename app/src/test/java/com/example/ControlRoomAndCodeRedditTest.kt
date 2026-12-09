package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.codereddit.CodeRedditScreen
import com.example.codereddit.CodeRedditUiState
import com.example.codereddit.CodeRedditViewModel
import com.example.codereddit.RedditPostItem
import com.example.controlroom.ControlRoomScreen
import com.example.controlroom.ControlRoomUiState
import com.example.controlroom.data.ControlRoomGraphDatabase
import com.example.controlroom.data.GraphNodeEntity
import com.example.controlroom.data.GraphifyRepository
import com.example.controlroom.domain.AgentActionEngine
import com.example.controlroom.domain.PlannedActionType
import com.example.controlroom.service.ControlRoomSimulator
import com.example.ui.theme.IcynigmaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ControlRoomAndCodeRedditTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun roomGraphifyDaoAndRepository_persistNodesEdgesTasksAndCheckpoint() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = ControlRoomGraphDatabase.createInMemory(context)
        try {
            val dao = db.graphifyDao()
            val repo = GraphifyRepository(dao)

            val taskId = repo.createTask("Open Wi-Fi settings", "Icynigma.ai", "SIMULATOR")
            assertTrue(taskId > 0)

            repo.completeTask(
                taskId = taskId,
                prompt = "Open Wi-Fi settings",
                sourceApp = "Icynigma.ai",
                routingEngine = "Loci Offline Planner",
                executionMode = "SIMULATOR",
                status = "SIMULATED",
                steps = listOf("Step 1 OPEN_SETTINGS -> OK"),
                summary = "Executed via Simulator",
                targetScreenLabel = "Network & Wi-Fi"
            )

            val nodes = repo.allNodes.first()
            val edges = repo.allEdges.first()
            val tasks = repo.recentTasks.first()

            assertEquals(2, nodes.size)
            assertEquals(1, edges.size)
            assertEquals("TARGETS", edges.first().relation)
            assertEquals(1, tasks.size)
            assertEquals("SIMULATED", tasks.first().status)

            val cpId = repo.tagCheckpointSnapshot("Checkpoint: controlroom")
            assertTrue(cpId > 0)
            val contextSummary = repo.buildGraphContextSummary("Wi-Fi")
            assertTrue(contextSummary.contains("Wi-Fi"))

            repo.removeNodeAndEdges(nodes.first().id)
            assertTrue(repo.allEdges.first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun controlRoomSimulatorAndActionEngine_planAndExecuteDeterministically() {
        val simulator = ControlRoomSimulator()
        assertEquals("Android Home", simulator.state.value.activeScreenTitle)

        assertTrue(simulator.openApp("Settings"))
        assertEquals("System Settings", simulator.state.value.activeScreenTitle)

        assertTrue(simulator.clickByText("Wi-Fi"))
        assertEquals("Network & Wi-Fi", simulator.state.value.activeScreenTitle)

        val beforeWifi = simulator.state.value.wifiEnabled
        assertTrue(simulator.clickByText("Toggle Wi-Fi"))
        assertFalse(simulator.state.value.wifiEnabled == beforeWifi)

        val wifiPlan = AgentActionEngine.buildDeterministicOfflinePlan("Open Wi-Fi settings")
        assertEquals(PlannedActionType.OPEN_SETTINGS, wifiPlan.first().type)

        val parsedJson = AgentActionEngine.parseActionsJson(
            """[{"type":"CLICK_TEXT","target":"Settings","value":"","rationale":"Open Settings"}]"""
        )
        assertEquals(1, parsedJson.size)
        assertEquals(PlannedActionType.CLICK_TEXT, parsedJson.first().type)
    }

    @Test
    fun codeRedditParser_extractsPostsAndCommentsCleanly() {
        val listingJson = """
            {
              "data": {
                "children": [
                  {
                    "data": {
                      "id": "abc123",
                      "title": "Kotlin Room + Compose Architecture",
                      "author": "android_dev",
                      "subreddit": "androiddev",
                      "score": 128,
                      "num_comments": 24,
                      "permalink": "/r/androiddev/comments/abc123/kotlin_room/",
                      "selftext": "Graphify + Room rocks."
                    }
                  }
                ]
              }
            }
        """.trimIndent()
        val posts = CodeRedditViewModel.parseListingJson(listingJson, "androiddev")
        assertEquals(1, posts.size)
        assertEquals("abc123", posts.first().id)
        assertEquals(128, posts.first().score)
        assertTrue(posts.first().codeSnippet.contains("pub fn thread_abc123()"))

        val commentsJson = """
            [
              {"data":{"children":[]}},
              {"data":{"children":[{"data":{"author":"reviewer","body":"Clean separation!","score":15}}]}}
            ]
        """.trimIndent()
        val comments = CodeRedditViewModel.parseCommentsJson(commentsJson)
        assertEquals(1, comments.size)
        assertEquals("reviewer", comments.first().author)
    }

    @Test
    fun controlRoomAndCodeRedditScreens_renderAcrossThemesAndTriggerActions() {
        var executedPrompt = ""
        var backClicked = false

        val sampleNodes = listOf(
            GraphNodeEntity(id = 1, label = "ControlRoom Core", category = "SYSTEM", propertiesJson = "{}")
        )

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "cryo_frost_glass") {
                ControlRoomScreen(
                    state = ControlRoomUiState(
                        isAccessibilityEnabled = false,
                        useFallbackSimulator = true,
                        graphNodes = sampleNodes,
                        activeTaskPrompt = "Open Wi-Fi settings"
                    ),
                    onBack = { backClicked = true },
                    onPromptChange = {},
                    onExecuteTask = { executedPrompt = it },
                    onToggleSimulator = {},
                    onSimulateNodeClick = {},
                    onSimulatorHome = {},
                    onSimulatorBack = {},
                    onAddMemory = { _, _ -> },
                    onDeleteMemory = {},
                    onSaveCheckpoint = {},
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enable_accessibility_button").assertIsDisplayed()
        composeRule.onNodeWithTag("controlroom_execute_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Open Wi-Fi settings", executedPrompt)
        composeRule.onNodeWithTag("controlroom_back_button").performClick()
        composeRule.waitForIdle()
        assertTrue(backClicked)
    }

    @Test
    fun allFourIcynigmaThemes_renderControlRoomAndCodeRedditWithoutErrors() {
        val presets = listOf("void_obsidian", "cryo_frost_glass", "solar_amber_forge", "alabaster_jade_prism")
        composeRule.setContent {
            presets.forEach { preset ->
                IcynigmaTheme(themePresetId = preset) {
                    ControlRoomScreen(
                        state = ControlRoomUiState(activeTaskPrompt = "Test $preset"),
                        onBack = {},
                        onPromptChange = {},
                        onExecuteTask = {},
                        onToggleSimulator = {},
                        onSimulateNodeClick = {},
                        onSimulatorHome = {},
                        onSimulatorBack = {},
                        onAddMemory = { _, _ -> },
                        onDeleteMemory = {},
                        onSaveCheckpoint = {},
                        onDismissBanner = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun codeRedditScreen_displaysPostsAndSupportsSubredditSelection() {
        var chosenSub = ""
        val samplePost = RedditPostItem(
            id = "p42",
            title = "Local AI Agents on Android",
            author = "inomokgoko",
            subreddit = "LocalLLaMA",
            score = 99,
            numComments = 12,
            permalink = "/r/LocalLLaMA/p42",
            selftext = "Body",
            codeSnippet = "pub fn thread_p42() {}"
        )

        composeRule.setContent {
            IcynigmaTheme(themePresetId = "alabaster_jade_prism") {
                CodeRedditScreen(
                    state = CodeRedditUiState(
                        selectedSubreddit = "r/programming",
                        posts = listOf(samplePost),
                        selectedPost = samplePost,
                        activeFileName = "thread_p42.rs",
                        fileContent = samplePost.codeSnippet
                    ),
                    onBack = {},
                    onSelectSubreddit = { chosenSub = it },
                    onSelectPost = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("codereddit_code_editor_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("codereddit_chip_LocalLLaMA").performClick()
        composeRule.waitForIdle()
        assertEquals("r/LocalLLaMA", chosenSub)
    }
}
