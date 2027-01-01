package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.data.local.AppPreferences
import com.example.data.remote.AppNetworkProxy
import com.example.data.remote.OllamaClient
import com.example.data.remote.TailscaleHelper
import com.example.domain.RouteOrigin
import com.example.ui.AppUiState
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.IcynigmaTheme
import com.example.voice.TtsPlaybackState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.ServerSocket

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class TailscaleAndNeonGlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun isTailscaleHost_validatesCgnatRangeAndMagicDns() {
        assertTrue(TailscaleHelper.isTailscaleHost("100.64.0.1"))
        assertTrue(TailscaleHelper.isTailscaleHost("100.127.255.254"))
        assertTrue(TailscaleHelper.isTailscaleHost("http://100.100.100.100:11434"))
        assertTrue(TailscaleHelper.isTailscaleHost("galaxy-a6.tail12ab34.ts.net"))
        assertTrue(TailscaleHelper.isTailscaleHost("https://node.tail12ab.ts.net/api"))

        assertFalse(TailscaleHelper.isTailscaleHost("100.63.255.254"))
        assertFalse(TailscaleHelper.isTailscaleHost("100.128.0.1"))
        assertFalse(TailscaleHelper.isTailscaleHost("192.168.1.50"))
        assertFalse(TailscaleHelper.isTailscaleHost("example.com"))
        assertFalse(TailscaleHelper.isTailscaleHost("not-ts.net"))
        assertFalse(TailscaleHelper.isTailscaleHost(""))
    }

    @Test
    fun normalizeTailscaleOllamaUrl_handlesMagicDnsAndCgnatDefaults() {
        assertEquals(
            "https://node.tail12ab.ts.net",
            TailscaleHelper.normalizeTailscaleOllamaUrl("node.tail12ab.ts.net")
        )
        assertEquals(
            "http://100.88.12.4:11434",
            TailscaleHelper.normalizeTailscaleOllamaUrl("100.88.12.4")
        )
        assertEquals(
            "http://100.88.12.4:8080",
            TailscaleHelper.normalizeTailscaleOllamaUrl("100.88.12.4:8080")
        )
        assertEquals(
            "https://node.tail12ab.ts.net:8443",
            TailscaleHelper.normalizeTailscaleOllamaUrl("https://node.tail12ab.ts.net:8443/")
        )
        assertEquals("", TailscaleHelper.normalizeTailscaleOllamaUrl("   "))
    }

    @Test
    fun appNetworkProxy_bypassesTorForTailscaleHosts() {
        assertTrue(AppNetworkProxy.isLocalHost("100.64.5.10"))
        assertTrue(AppNetworkProxy.isLocalHost("node.tail12ab.ts.net"))
        assertFalse(AppNetworkProxy.isLocalHost("api.openai.com"))
    }

    @Test
    fun probeTailscaleEndpoint_measuresOpenPortAndReportsClosedPort() = runBlocking {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { socket ->
            val okResult = TailscaleHelper.probeTailscaleEndpoint(
                rawHostOrUrl = "http://127.0.0.1:${socket.localPort}",
                timeoutMs = 800
            )
            assertTrue(okResult.isReachable)
            assertTrue(okResult.latencyMs >= 1L)
            assertTrue(okResult.message.contains("reachable"))
        }

        val closedPort = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val failResult = TailscaleHelper.probeTailscaleEndpoint(
            rawHostOrUrl = "http://127.0.0.1:$closedPort",
            timeoutMs = 600
        )
        assertFalse(failResult.isReachable)
        assertTrue(failResult.message.contains("unreachable"))

        val blankResult = TailscaleHelper.probeTailscaleEndpoint("   ")
        assertFalse(blankResult.isReachable)
    }

    @Test
    fun ollamaClient_labelsTailscaleCandidateTargets() {
        val targets = OllamaClient.buildCandidateTargets(
            ollamaApiKey = null,
            sharedHostUrl = null,
            customOverrideUrl = "node.tail12ab.ts.net",
            autoConnectEnabled = false,
            allowCloudEndpoints = false
        )
        assertEquals(1, targets.size)
        assertEquals("https://node.tail12ab.ts.net", targets.first().baseUrl)
        assertEquals("Tailscale Mesh", targets.first().sourceLabel)
    }

    @Test
    fun chatScreen_rendersGlowingActiveRouteIndicatorAndSendButton() {
        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian") {
                ChatScreen(
                    state = AppUiState(
                        composerText = "test prompt",
                        activeRouteModel = "Tailscale Mesh",
                        activeRouteOrigin = RouteOrigin.OLLAMA_PRIMARY
                    ),
                    ttsState = TtsPlaybackState(isReady = true),
                    onComposerChange = {},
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
                    onDismissBanner = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("active_route_indicator").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_send_button").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_tailscaleCardConnectsEnteredHost() {
        var connectedHost: String? = null
        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian") {
                SettingsScreen(
                    state = AppUiState(
                        preferences = AppPreferences(
                            tailscaleEnabled = false,
                            tailscaleHost = ""
                        ),
                        isTailscaleVpnActive = true
                    ),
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
                    onConnectTailscale = { host -> connectedHost = host }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("tailscale_settings_card"))
        composeRule.onNodeWithTag("tailscale_settings_card").assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("tailscale_host_input"))
        composeRule.onNodeWithTag("tailscale_host_input").performClick()
        composeRule.onNodeWithTag("tailscale_host_input")
            .performTextReplacement("galaxy-a6.tail12ab.ts.net")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tailscale_host_input")
            .assertTextContains("galaxy-a6.tail12ab.ts.net")

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("tailscale_connect_button"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tailscale_connect_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("galaxy-a6.tail12ab.ts.net", connectedHost)
    }
}
