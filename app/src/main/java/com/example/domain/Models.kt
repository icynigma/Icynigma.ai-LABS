package com.example.domain

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CryoCyan
import com.example.ui.theme.RogueCrimson
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.UltravioletCore
import com.example.ui.theme.WarningAmber

object NavRoutes {
    const val CHAT = "chat"
    const val LIVE = "live"
    const val MODELS = "models"
    const val MEMORY = "memory"
    const val SETTINGS = "settings"
    const val CONTROLROOM = "controlroom"
    const val CODEREDDIT = "codereddit"
}

enum class NigmaLiveState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

enum class LivePersonaMode(val label: String) {
    NIGMA_TURN("NIGMA-01"),
    ICYNIGMA_DUPLEX("FLOW DUPLX")
}

enum class DuplexExpression(val label: String) {
    NEUTRAL("Attentive"),
    ATTENTIVE_NOD("Nodding"),
    CURIOUS_BROW("Curious"),
    BACKCHANNEL_MHM("Mhm..."),
    THINKING_GLANCE("Thinking"),
    SPEAKING_CADENCE("Speaking")
}

data class DuplexTelemetry(
    val isDuplexSessionActive: Boolean = false,
    val isCameraEnabled: Boolean = false,
    val isHandsFreeBargeInEnabled: Boolean = true,
    val expression: DuplexExpression = DuplexExpression.NEUTRAL,
    val backchannelCue: String = "Standby • Tap Call for Full-Duplex Flow",
    val firstAudioLatencyMs: Long? = null,
    val turnCount: Int = 0,
    val cameraLuma: Int = 0
)

enum class RouteOrigin(val label: String) {
    OLLAMA_PRIMARY("Ollama • Primary"),
    OLLAMA_QWEN_FALLBACK("Ollama • Fallback"),
    FREE_CLOUD_OPEN("Cloud • Free Open LLM"),
    GEMINI_CLOUD_FALLBACK("Cloud • Gemini Free Tier"),
    LOCAL_OFFLINE_AGENT("Loci • Offline Agent"),
    TOOL_BRIDGE("Tool & MCP Bridge")
}

enum class LociModelStatus {
    CATALOG,
    DOWNLOADING,
    READY_ON_DISK,
    LOADED
}

data class LociHardwareProfile(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val cpuCores: Int,
    val recommendedQuant: String,
    val recommendedThreads: Int
)

data class LociLocalModelSpec(
    val id: String,
    val title: String,
    val filename: String,
    val quantization: String,
    val estimatedSizeLabel: String,
    val minRamMb: Long,
    val downloadUrl: String,
    val isInomokgokoDefault: Boolean,
    val crewCodename: String,
    val supportsVision: Boolean = false,
    val contextLength: Int = 8192
)

data class LociGgufHeaderInfo(
    val isValidGguf: Boolean,
    val version: Int,
    val tensorCount: Long,
    val kvCount: Long
)

data class OllamaEndpointTarget(
    val baseUrl: String,
    val bearerToken: String? = null,
    val sourceLabel: String,
    val isCloud: Boolean = false
)

data class OllamaDiscoveryResult(
    val endpoint: OllamaEndpointTarget?,
    val models: List<OllamaModelInfo>,
    val summaryMessage: String
)

enum class CloudLlmProvider(val displayName: String) {
    FIREBASE_GEMINI("Firebase AI Logic (No Key)"),
    OPENROUTER_FREE("OpenRouter (:free)"),
    GROQ_FREE("Groq Free Tier"),
    POLLINATIONS_FREE("Pollinations Free (No Key)")
}

data class FreeLlmPreset(
    val id: String,
    val title: String,
    val provider: CloudLlmProvider,
    val tierBadge: String,
    val supportsVision: Boolean = false,
    val requiresOptionalKey: Boolean = false
)

data class OllamaModelInfo(
    val name: String,
    val sizeBytes: Long = 0L,
    val family: String = "ollama",
    val isInomokgokoSeries: Boolean = name.startsWith("inomokgoko/", ignoreCase = true),
    val isVisionCapable: Boolean = name.contains("vision", ignoreCase = true) ||
        name.contains("omni", ignoreCase = true) ||
        name.contains("llava", ignoreCase = true) ||
        name.contains("gemma3", ignoreCase = true)
)

data class PendingAttachment(
    val uriString: String,
    val displayName: String,
    val isImage: Boolean,
    val textSnippet: String? = null
)

data class AvatarSpec(
    val id: Int,
    val name: String,
    val gender: String,
    val archetype: String,
    val primaryColor: Color,
    val accentColor: Color
)

object CyberAvatars {
    val all: List<AvatarSpec> = listOf(
        // 4 Male Cyber-Illustrated Avatars
        AvatarSpec(1, "Astral Susanoo", "Male", "Saga Anime / Storm Blade", CryoCyan, UltravioletCore),
        AvatarSpec(2, "Xenon Sovereign", "Male", "Alien / High Orbit", SignalEmerald, CryoCyan),
        AvatarSpec(3, "Chronos Arcanist", "Male", "Esoteric / Time Sigil", UltravioletCore, RogueCrimson),
        AvatarSpec(4, "Valkyrie-09 Commander", "Male", "Sci-Fi / Tactical Visor", WarningAmber, RogueCrimson),
        // 4 Female Cyber-Illustrated Avatars
        AvatarSpec(5, "Amaterasu Nova", "Female", "Mythology / Solar Flare", RogueCrimson, WarningAmber),
        AvatarSpec(6, "Nebula Empress", "Female", "Alien / Void Crown", CryoCyan, RogueCrimson),
        AvatarSpec(7, "Seraphim Susanoo", "Female", "Saga Anime / Astral Wing", UltravioletCore, CryoCyan),
        AvatarSpec(8, "Aether Oracle", "Female", "Esoteric / Cyber Halo", SignalEmerald, UltravioletCore)
    )

    fun byId(id: Int): AvatarSpec = all.firstOrNull { it.id == id } ?: all.first()
}

data class RogueWorkspaceFile(
    val name: String,
    val sizeBytes: Long,
    val updatedAt: Long,
    val preview: String
)

object IcynigmaDefaults {
    const val MAX_GUEST_CHARS = 7_000
    const val DEFAULT_OLLAMA_URL = "http://127.0.0.1:11434"
    const val OLLAMA_CLOUD_BASE_URL = "https://ollama.com"
    const val OLLAMA_CREATOR_NAMESPACE = "inomokgoko"
    const val DEFAULT_PRIMARY_MODEL = "inomokgoko/icynigma.ai"
    const val DEFAULT_FALLBACK_OLLAMA_MODEL = "qwen2.5:latest"
    const val DEFAULT_GEMINI_MODEL = "gemini-3.8-flash"
    const val DEFAULT_FAST_GEMINI_MODEL = "gemini-3.5-flash-lite"
    const val DEFAULT_ELEVENLABS_VOICE = "21m00Tcm4TlvDq8ikWAM"

    val knownInomokgokoModels = listOf(
        "inomokgoko/icynigma.ai",
        "inomokgoko/Icynigma.ai:2.1",
        "inomokgoko/icynigma-ri:2.1",
        "inomokgoko/icynigma-ri-coder:2.1",
        "inomokgoko/icynigma-ri-vision:2.1",
        "inomokgoko/icynigma-ri-pulse:2.1",
        "inomokgoko/icynigma-ri:beta",
        "inomokgoko/icynigma-ri-vision:beta",
        "inomokgoko/icynigma-ri-coder:beta",
        "qwen2.5:latest",
        "qwen2.5:7b",
        "deepseek-r1:8b",
        "llama3.3:latest",
        "llama3.2:3b",
        "gemma3:4b",
        "mistral:latest",
        "phi4:latest"
    )

    val topFreeCloudModels = listOf(
        FreeLlmPreset(
            id = "gemini-3.8-flash",
            title = "Gemini 3.8 Flash",
            provider = CloudLlmProvider.FIREBASE_GEMINI,
            tierBadge = "Free Tier • Multimodal Vision",
            supportsVision = true,
            requiresOptionalKey = false
        ),
        FreeLlmPreset(
            id = "gemini-3.5-flash-lite",
            title = "Gemini 3.5 Flash-Lite",
            provider = CloudLlmProvider.FIREBASE_GEMINI,
            tierBadge = "Free Tier • Ultra-Fast Fallback",
            supportsVision = true,
            requiresOptionalKey = false
        ),
        FreeLlmPreset(
            id = "pollinations/openai",
            title = "Pollinations Open-Weight",
            provider = CloudLlmProvider.POLLINATIONS_FREE,
            tierBadge = "Zero-Key Free Gateway",
            supportsVision = false,
            requiresOptionalKey = false
        ),
        FreeLlmPreset(
            id = "deepseek/deepseek-r1:free",
            title = "DeepSeek R1 (:free)",
            provider = CloudLlmProvider.OPENROUTER_FREE,
            tierBadge = "OpenRouter Free Reasoning",
            supportsVision = false,
            requiresOptionalKey = true
        ),
        FreeLlmPreset(
            id = "meta-llama/llama-3.3-70b-instruct:free",
            title = "Llama 3.3 70B (:free)",
            provider = CloudLlmProvider.OPENROUTER_FREE,
            tierBadge = "OpenRouter Free Flagship",
            supportsVision = false,
            requiresOptionalKey = true
        ),
        FreeLlmPreset(
            id = "qwen/qwen-2.5-72b-instruct:free",
            title = "Qwen 2.5 72B (:free)",
            provider = CloudLlmProvider.OPENROUTER_FREE,
            tierBadge = "OpenRouter Free Polyglot",
            supportsVision = false,
            requiresOptionalKey = true
        ),
        FreeLlmPreset(
            id = "google/gemma-3-27b-it:free",
            title = "Gemma 3 27B (:free)",
            provider = CloudLlmProvider.OPENROUTER_FREE,
            tierBadge = "OpenRouter Free Multimodal",
            supportsVision = false,
            requiresOptionalKey = true
        ),
        FreeLlmPreset(
            id = "groq/llama-3.3-70b-versatile",
            title = "Llama 3.3 70B (Groq LPU)",
            provider = CloudLlmProvider.GROQ_FREE,
            tierBadge = "Groq Free Instant",
            supportsVision = false,
            requiresOptionalKey = true
        ),
        FreeLlmPreset(
            id = "groq/qwen-qwq-32b",
            title = "Qwen QwQ 32B (Groq LPU)",
            provider = CloudLlmProvider.GROQ_FREE,
            tierBadge = "Groq Free Reasoning",
            supportsVision = false,
            requiresOptionalKey = true
        )
    )
}
