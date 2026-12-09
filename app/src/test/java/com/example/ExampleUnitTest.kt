package com.example

import com.example.camera.CameraXVisionManager
import com.example.data.remote.FreeCloudLlmClient
import com.example.data.remote.OllamaClient
import com.example.data.remote.RogueWorkspaceManager
import com.example.domain.CloudLlmProvider
import com.example.domain.CrewMember
import com.example.domain.CyberAvatars
import com.example.domain.FrostbiteStudio
import com.example.domain.FrostbiteSwitchboard
import com.example.domain.HybridAiRouter
import com.example.domain.IcynigmaDefaults
import com.example.voice.AndroidTtsService
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

import com.example.domain.DuplexExpression
import com.example.domain.LivePersonaMode
import com.example.voice.VoiceAndTtsEngine

class ExampleUnitTest {

    @Test
    fun cyberAvatars_containsFourMaleAndFourFemale() {
        assertEquals(8, CyberAvatars.all.size)
        assertEquals(4, CyberAvatars.all.count { it.gender == "Male" })
        assertEquals(4, CyberAvatars.all.count { it.gender == "Female" })
    }

    @Test
    fun defaults_enforceInomokgokoQwenGeminiAndFreeLlms() {
        assertEquals("inomokgoko/icynigma.ai", IcynigmaDefaults.DEFAULT_PRIMARY_MODEL)
        assertEquals("qwen2.5:latest", IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL)
        assertEquals("gemini-3.8-flash", IcynigmaDefaults.DEFAULT_GEMINI_MODEL)
        assertEquals("gemini-3.5-flash-lite", IcynigmaDefaults.DEFAULT_FAST_GEMINI_MODEL)
        assertEquals(7_000, IcynigmaDefaults.MAX_GUEST_CHARS)

        // Top-rated free local open-weight models + v2.1 crew tags
        assertTrue(IcynigmaDefaults.knownInomokgokoModels.any { it.contains("icynigma-ri-pulse") })
        assertTrue(IcynigmaDefaults.knownInomokgokoModels.any { it.startsWith("deepseek-r1") })
        assertTrue(IcynigmaDefaults.knownInomokgokoModels.any { it.startsWith("llama3") })
        assertTrue(IcynigmaDefaults.knownInomokgokoModels.any { it.startsWith("gemma3") })

        // Top-rated free cloud models (Firebase Gemini free tier, Pollinations, OpenRouter :free, Groq)
        assertTrue(IcynigmaDefaults.topFreeCloudModels.any { it.provider == CloudLlmProvider.FIREBASE_GEMINI })
        assertTrue(IcynigmaDefaults.topFreeCloudModels.any { it.provider == CloudLlmProvider.POLLINATIONS_FREE })
        assertTrue(IcynigmaDefaults.topFreeCloudModels.any { it.provider == CloudLlmProvider.OPENROUTER_FREE })
        assertTrue(IcynigmaDefaults.topFreeCloudModels.any { it.provider == CloudLlmProvider.GROQ_FREE })
        assertNotNull(HybridAiRouter.findCloudPreset("deepseek/deepseek-r1:free"))
    }

    @Test
    fun frostbiteSwitchboard_routesCrewStickyCarryoverAndFallbacks() {
        assertEquals(5, CrewMember.entries.size)
        // Image overrides to THE EYE
        assertEquals(CrewMember.EYE, FrostbiteSwitchboard.route("Describe this", hasImage = true).crew)
        // Code -> THE FORGE
        assertEquals(CrewMember.FORGE, FrostbiteSwitchboard.route("Fix this Python API bug", hasImage = false).crew)
        // Business before Music: "album marketing" -> ROGUE, "album beat" -> PULSE
        assertEquals(CrewMember.ROGUE, FrostbiteSwitchboard.route("Plan my album marketing rollout", hasImage = false).crew)
        assertEquals(CrewMember.PULSE, FrostbiteSwitchboard.route("Give me an amapiano album beat", hasImage = false).crew)
        // Big philosophy question -> ORACLE
        assertEquals(CrewMember.ORACLE, FrostbiteSwitchboard.route("Why would God exist?", hasImage = false).crew)
        // Sticky carryover on ambiguous follow-up without explicit keywords
        val sticky = FrostbiteSwitchboard.route("make it darker and tighter", hasImage = false, stickyCrew = CrewMember.PULSE)
        assertEquals(CrewMember.PULSE, sticky.crew)
        assertTrue(sticky.isStickyCarryover)
        // Explicit music follow-up also stays with Pulse
        assertEquals(CrewMember.PULSE, FrostbiteSwitchboard.route("and the second verse?", hasImage = false, stickyCrew = CrewMember.PULSE).crew)
        // Pulse fallback chain: PULSE -> ROGUE -> ORACLE
        assertEquals(
            listOf(CrewMember.PULSE, CrewMember.ROGUE, CrewMember.ORACLE),
            FrostbiteSwitchboard.fallbackChainFor(CrewMember.PULSE)
        )
    }

    @Test
    fun frostbiteStudio_computesExactBpmKeyAndTapTempo() {
        val bpm113 = FrostbiteStudio.analyzeBpm(113.0)
        assertTrue(bpm113.contains("531.0 ms"))
        assertTrue(bpm113.contains("398.2 ms"))

        val bpm120 = FrostbiteStudio.analyzeBpm(120.0)
        assertTrue(bpm120.contains("500.0 ms"))

        val fMinor = FrostbiteStudio.analyzeKey("F minor")
        assertTrue(fMinor.contains("F – G – G# – A# – C – C# – D#"))
        assertTrue(fMinor.contains("G# major"))

        // 500ms intervals = 120.0 BPM
        assertEquals(120.0, FrostbiteStudio.computeBpmFromTaps(listOf(0L, 500L, 1000L, 1500L)))
    }

    @Test
    fun freeCloudLlmClient_parsesOpenAiSseAndJsonResponses() {
        val sseJson = """{"choices":[{"delta":{"content":"Hello from Free LLM"}}]}"""
        assertEquals("Hello from Free LLM", FreeCloudLlmClient.extractDeltaText(sseJson))

        val fullJson = """{"choices":[{"message":{"content":"Complete free response"}}]}"""
        assertEquals("Complete free response", FreeCloudLlmClient.extractMessageText(fullJson))
    }

    @Test
    fun androidTtsService_sanitizesMarkdownAndChunksLongText() {
        val raw = "# Briefing\nCheck [Release Notes](https://example.com) and **status**:\n```kotlin\nprintln(\"ok\")\n```"
        val clean = AndroidTtsService.sanitizeForSpeech(raw)
        assertFalse(clean.contains("```"))
        assertFalse(clean.contains("https://"))
        assertTrue(clean.contains("Release Notes"))
        assertTrue(clean.contains("Code snippet omitted."))

        val longText = List(12) { "Sentence number $it is calibrated for Android speech synthesis." }.joinToString(" ")
        val chunks = AndroidTtsService.splitIntoSpeechChunks(longText, 120)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 120 && it.isNotBlank() })
    }

    @Test
    fun cameraXVisionAndHybridRouting_validateScalingAndVisionModels() {
        assertEquals(1024 to 768, CameraXVisionManager.computeScaledDimensions(2048, 1536))
        assertEquals(720 to 1024, CameraXVisionManager.computeScaledDimensions(1080, 1536))
        assertEquals(640 to 480, CameraXVisionManager.computeScaledDimensions(640, 480))

        assertTrue(HybridAiRouter.isVisionCapableModel("inomokgoko/icynigma-ri-vision:beta"))
        assertTrue(HybridAiRouter.isVisionCapableModel("Qwen2.5-Omni"))
        assertTrue(HybridAiRouter.isVisionCapableModel("llava:latest"))
        assertFalse(HybridAiRouter.isVisionCapableModel("qwen2.5:latest"))
    }

    @Test
    fun rogueWorkspace_crudJournalExportAndTraversalGuard() = runTest {
        val tempDir = Files.createTempDirectory("rogue_test_ws").toFile()
        try {
            val manager = RogueWorkspaceManager(tempDir)
            assertTrue(manager.listFiles().any { it.name == "ROGUE_CORE_NOTES.md" })

            val saveRes = manager.createOrUpdateFile("mission.md", "R.I Active Dec 2026")
            assertTrue(saveRes.isSuccess)

            val journalRes = manager.appendJournalTurn("Beat Session", "THE PULSE", "BPM?", "Try 113 BPM.")
            assertTrue(journalRes.isSuccess)
            val exportRes = manager.exportAnswerToJournal("my-hook", "[Hook]\nMidnight frost.")
            assertTrue(exportRes.isSuccess)
            assertTrue(manager.listFiles().any { it.name == "journal/my-hook.md" })

            val readRes = manager.readFile("mission.md")
            assertEquals("R.I Active Dec 2026", readRes.getOrNull())

            val traversalRes = manager.createOrUpdateFile("../escape.txt", "blocked")
            assertTrue(traversalRes.isFailure)

            val delRes = manager.deleteFile("mission.md")
            assertTrue(delRes.isSuccess)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun icynigmaFlowDuplex_extractsSentencesAndInfersBackchannels() {
        assertEquals(2, LivePersonaMode.entries.size)

        val partialShort = StringBuilder("Hold on a sec")
        assertEquals(null, VoiceAndTtsEngine.extractReadySentence(partialShort))

        val readyBuffer = StringBuilder("Got it, that bassline works great. Now let's test the snare.")
        val extracted = VoiceAndTtsEngine.extractReadySentence(readyBuffer)
        assertNotNull(extracted)
        assertEquals("Got it, that bassline works great.", extracted?.sentence)

        val (curiousExpr, curiousCue) = VoiceAndTtsEngine.inferListeningBackchannel(
            partialText = "Why is the sub bass clashing with the kick?",
            rmsLevel = 0.4f
        )
        assertEquals(DuplexExpression.CURIOUS_BROW, curiousExpr)
        assertTrue(curiousCue.contains("Curious"))

        val (mhmExpr, mhmCue) = VoiceAndTtsEngine.inferListeningBackchannel(
            partialText = "I was thinking we layer two warm synth pads behind the chorus",
            rmsLevel = 0.5f
        )
        assertEquals(DuplexExpression.BACKCHANNEL_MHM, mhmExpr)
        assertTrue(mhmCue.contains("Mhm"))
    }

    @Test
    fun ollamaClient_zeroUrlCandidateOrderAndSecretFiltering() {
        val candidatesWithSecrets = OllamaClient.buildCandidateTargets(
            ollamaApiKey = "test-ollama-cloud-key",
            sharedHostUrl = "my-ollama.trycloudflare.com",
            customOverrideUrl = "",
            autoConnectEnabled = true,
            lanDiscoveredUrls = listOf("http://192.168.1.44:11434")
        )
        assertEquals(IcynigmaDefaults.OLLAMA_CLOUD_BASE_URL, candidatesWithSecrets[0].baseUrl)
        assertEquals("test-ollama-cloud-key", candidatesWithSecrets[0].bearerToken)
        assertTrue(candidatesWithSecrets[0].isCloud)
        assertEquals("https://my-ollama.trycloudflare.com", candidatesWithSecrets[1].baseUrl)
        assertTrue(candidatesWithSecrets[1].isCloud)
        assertEquals("http://192.168.1.44:11434", candidatesWithSecrets[2].baseUrl)
        assertTrue(candidatesWithSecrets.any { it.baseUrl == "http://127.0.0.1:11434" })

        val candidatesWithPlaceholders = OllamaClient.buildCandidateTargets(
            ollamaApiKey = "OLLAMA_API_KEY_DEFAULT_VALUE",
            sharedHostUrl = "OLLAMA_SHARED_HOST_DEFAULT_VALUE",
            customOverrideUrl = "",
            autoConnectEnabled = true
        )
        assertFalse(candidatesWithPlaceholders.any { it.isCloud })
        assertEquals("http://127.0.0.1:11434", candidatesWithPlaceholders.first().baseUrl)
    }
}
