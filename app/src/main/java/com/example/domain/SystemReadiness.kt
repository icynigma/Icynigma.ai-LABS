package com.example.domain

/**
 * Explicit 3-layer readiness states so failures in Layer C (optional online/remote services)
 * never degrade or mask readiness of Layer A (core app) or Layer B (on-device native AI).
 */
enum class LayerReadiness(val label: String) {
    READY("Ready"),
    INITIALIZING("Starting"),
    DEGRADED("Limited"),
    UNAVAILABLE("Offline")
}

/**
 * The three preserved Rogue Intelligence model identities.
 */
enum class ModelIdentityRole(
    val id: String,
    val displayTitle: String,
    val shortLabel: String,
    val defaultCrew: CrewMember,
    val recommendedTemp: Float,
    val recommendedCtx: Int,
    val roleDescription: String
) {
    GENERAL(
        id = "GENERAL",
        displayTitle = "Icynigma.ai [R.I]",
        shortLabel = "[R.I] Core",
        defaultCrew = CrewMember.ROGUE,
        recommendedTemp = 0.72f,
        recommendedCtx = 4096,
        roleDescription = "Main reasoning, strategy, research, creative & everyday offline companion"
    ),
    CODER(
        id = "CODER",
        displayTitle = "Icynigma.ai [R.I]: Coder",
        shortLabel = "[R.I] Coder",
        defaultCrew = CrewMember.FORGE,
        recommendedTemp = 0.2f,
        recommendedCtx = 4096,
        roleDescription = "Code generation, debugging, Android/Linux engineering & architecture"
    ),
    VISION(
        id = "VISION",
        displayTitle = "Icynigma.ai [R.I]: Vision",
        shortLabel = "[R.I] Vision",
        defaultCrew = CrewMember.EYE,
        recommendedTemp = 0.4f,
        recommendedCtx = 4096,
        roleDescription = "Image & screenshot inspection (local multimodal GGUF when loaded + luma telemetry)"
    );

    companion object {
        fun fromId(raw: String?): ModelIdentityRole =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: GENERAL

        fun forCrew(crew: CrewMember): ModelIdentityRole = when (crew) {
            CrewMember.FORGE -> CODER
            CrewMember.EYE -> VISION
            CrewMember.ORACLE, CrewMember.ROGUE, CrewMember.PULSE -> GENERAL
        }
    }
}

/**
 * Real device hardware, storage, ABI, and thermal telemetry for safe ARM64 local execution.
 */
data class DeviceResourceSnapshot(
    val totalRamMb: Long = 4096L,
    val availableRamMb: Long = 2048L,
    val freeStorageMb: Long = 0L,
    val totalStorageMb: Long = 0L,
    val cpuCores: Int = 4,
    val primaryAbi: String = "unknown",
    val isArm64: Boolean = false,
    val thermalStatusLabel: String = "Nominal",
    val isThermallyThrottled: Boolean = false,
    val recommendedThreads: Int = 4,
    val recommendedQuant: String = "Q4_K_M"
)

/**
 * Clear separation across Layer A (core app), Layer B (local native inference & model weights),
 * and Layer C (optional online / remote integrations such as Firebase Cloud AI, Ollama, Tailscale).
 */
data class SystemReadinessState(
    val coreAppStatus: LayerReadiness = LayerReadiness.READY,
    val nativeEngineStatus: LayerReadiness = LayerReadiness.INITIALIZING,
    val nativeEngineDetail: String = "Checking embedded ARM64 llama.cpp runtime",
    val localModelStatus: LayerReadiness = LayerReadiness.UNAVAILABLE,
    val localModelDetail: String = "No local GGUF model loaded yet",
    val activeIdentityRole: ModelIdentityRole = ModelIdentityRole.GENERAL,
    val onlineServicesStatus: LayerReadiness = LayerReadiness.UNAVAILABLE,
    val onlineServicesDetail: String = "Optional cloud services standby",
    val optionalOllamaStatus: LayerReadiness = LayerReadiness.UNAVAILABLE,
    val optionalOllamaDetail: String = "Not required • Optional bridge disabled or idle",
    val resources: DeviceResourceSnapshot = DeviceResourceSnapshot(),
    val lastTokensPerSecond: Float = 0f,
    val lastNativeLoadError: String? = null
) {
    val isFullyOfflineAiReady: Boolean
        get() = coreAppStatus == LayerReadiness.READY &&
            nativeEngineStatus == LayerReadiness.READY &&
            localModelStatus == LayerReadiness.READY
}
