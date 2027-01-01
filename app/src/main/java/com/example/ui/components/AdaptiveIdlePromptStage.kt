package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.example.domain.RouteOrigin
import com.example.ui.theme.LocalIcynigmaGlassTokens

/**
 * Visual mood applied to the rotating idle prompt animation bar so users can immediately
 * see their network status, active model source, and Hacker Mode state at a glance.
 */
enum class PromptAnimationMood(
    val badgeLabel: String,
    val speedMultiplier: Float
) {
    OFFLINE(badgeLabel = "OFFLINE", speedMultiplier = 0.62f),
    ORIGINAL_AI(badgeLabel = "ICYNIGMA AI", speedMultiplier = 1.0f),
    CLOUD_LLM(badgeLabel = "CLOUD LLM", speedMultiplier = 1.18f),
    LOCAL_MODEL(badgeLabel = "LOCAL ENGINE", speedMultiplier = 0.88f),
    HACKER(badgeLabel = "ROOT • HACKER", speedMultiplier = 1.25f)
}

/**
 * Theme-safe color palette resolved for any idle prompt mini-scene from the active mood
 * and current Material 3 / Liquid Glass theme tokens.
 */
data class PromptAnimationPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val glow: Color,
    val surface: Color,
    val outline: Color,
    val onSurfaceVariant: Color,
    val isLight: Boolean,
    val badgeLabel: String,
    val speedMultiplier: Float
)

/**
 * Pure mood resolver used by [AdaptiveIdlePromptStage] and unit tests.
 * Priority: Hacker Mode -> Offline -> Local Model -> Cloud LLM -> Original Icynigma AI.
 */
fun resolvePromptAnimationMood(
    isInternetOnline: Boolean,
    forceOfflineMode: Boolean,
    activeRouteOrigin: RouteOrigin,
    selectedModelId: String,
    hackerThemeEnabled: Boolean
): PromptAnimationMood {
    if (hackerThemeEnabled) return PromptAnimationMood.HACKER
    if (!isInternetOnline || forceOfflineMode) return PromptAnimationMood.OFFLINE

    val modelLower = selectedModelId.lowercase()
    val isExplicitLocal = modelLower.contains(".gguf") ||
        modelLower.startsWith("loci:") ||
        modelLower.startsWith("ollama:") ||
        activeRouteOrigin == RouteOrigin.NATIVE_LOCAL_LLAMA ||
        activeRouteOrigin == RouteOrigin.LOCAL_OFFLINE_AGENT ||
        activeRouteOrigin == RouteOrigin.OLLAMA_PRIMARY ||
        activeRouteOrigin == RouteOrigin.OLLAMA_QWEN_FALLBACK

    if (isExplicitLocal) return PromptAnimationMood.LOCAL_MODEL

    val isExternalCloud = activeRouteOrigin == RouteOrigin.UNIVERSAL_API ||
        activeRouteOrigin == RouteOrigin.FREE_CLOUD_OPEN ||
        modelLower.startsWith("openrouter:") ||
        modelLower.startsWith("openai:") ||
        modelLower.startsWith("anthropic:") ||
        modelLower.startsWith("groq:")

    if (isExternalCloud) return PromptAnimationMood.CLOUD_LLM

    return PromptAnimationMood.ORIGINAL_AI
}

/**
 * Computes which of the 5 distinct mini-scenes is active based on the persisted prompt count.
 * Rotates to a fresh animation after every 5th user prompt.
 */
fun resolvePromptSceneIndex(userPromptCount: Int): Int {
    return (userPromptCount.coerceAtLeast(0) / 5) % 5
}

@Composable
fun rememberPromptAnimationPalette(mood: PromptAnimationMood): PromptAnimationPalette {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val cs = MaterialTheme.colorScheme
    return remember(mood, glassTokens, cs) {
        when (mood) {
            PromptAnimationMood.HACKER -> PromptAnimationPalette(
                primary = cs.primary,
                secondary = cs.secondary,
                tertiary = cs.tertiary,
                glow = cs.primary,
                surface = cs.surfaceContainerLowest,
                outline = cs.outlineVariant,
                onSurfaceVariant = cs.onSurfaceVariant,
                isLight = false,
                badgeLabel = mood.badgeLabel,
                speedMultiplier = mood.speedMultiplier
            )
            PromptAnimationMood.OFFLINE -> PromptAnimationPalette(
                primary = glassTokens.statusWarningColor,
                secondary = cs.onSurfaceVariant,
                tertiary = glassTokens.statusWarningColor.copy(alpha = 0.72f),
                glow = glassTokens.statusWarningColor,
                surface = cs.surfaceContainerLowest,
                outline = glassTokens.statusWarningColor.copy(alpha = 0.45f),
                onSurfaceVariant = cs.onSurfaceVariant,
                isLight = glassTokens.isLight,
                badgeLabel = mood.badgeLabel,
                speedMultiplier = mood.speedMultiplier
            )
            PromptAnimationMood.LOCAL_MODEL -> PromptAnimationPalette(
                primary = glassTokens.statusPositiveColor,
                secondary = cs.tertiary,
                tertiary = cs.primary,
                glow = glassTokens.statusPositiveColor,
                surface = cs.surfaceContainerLowest,
                outline = glassTokens.statusPositiveColor.copy(alpha = 0.48f),
                onSurfaceVariant = cs.onSurfaceVariant,
                isLight = glassTokens.isLight,
                badgeLabel = mood.badgeLabel,
                speedMultiplier = mood.speedMultiplier
            )
            PromptAnimationMood.CLOUD_LLM -> PromptAnimationPalette(
                primary = cs.secondary,
                secondary = cs.tertiary,
                tertiary = cs.primary,
                glow = cs.secondary,
                surface = cs.surfaceContainerLowest,
                outline = cs.secondary.copy(alpha = 0.48f),
                onSurfaceVariant = cs.onSurfaceVariant,
                isLight = glassTokens.isLight,
                badgeLabel = mood.badgeLabel,
                speedMultiplier = mood.speedMultiplier
            )
            PromptAnimationMood.ORIGINAL_AI -> PromptAnimationPalette(
                primary = cs.primary,
                secondary = cs.secondary,
                tertiary = cs.tertiary,
                glow = glassTokens.statusPositiveColor,
                surface = cs.surfaceContainerLowest,
                outline = cs.outline,
                onSurfaceVariant = cs.onSurfaceVariant,
                isLight = glassTokens.isLight,
                badgeLabel = mood.badgeLabel,
                speedMultiplier = mood.speedMultiplier
            )
        }
    }
}

/**
 * Orchestrates the 5 rotating interactive prompt animations displayed above the empty chat input.
 * Smoothly crossfades to a new mini-scene after every 5th user prompt and dynamically shifts
 * colors, status badges, and motion pace according to internet status, model origin, and Hacker Mode.
 */
@Composable
fun AdaptiveIdlePromptStage(
    userPromptCount: Int,
    isInternetOnline: Boolean,
    forceOfflineMode: Boolean,
    activeRouteOrigin: RouteOrigin,
    selectedModelId: String,
    hackerThemeEnabled: Boolean,
    embeddedInInput: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sceneIndex = resolvePromptSceneIndex(userPromptCount)
    val promptsInCycle = (userPromptCount.coerceAtLeast(0) % 5)
    val mood = resolvePromptAnimationMood(
        isInternetOnline = isInternetOnline,
        forceOfflineMode = forceOfflineMode,
        activeRouteOrigin = activeRouteOrigin,
        selectedModelId = selectedModelId,
        hackerThemeEnabled = hackerThemeEnabled
    )
    val palette = rememberPromptAnimationPalette(mood)
    val cycleTag = "${mood.badgeLabel} • ${promptsInCycle}/5"

    val sceneModifier = if (embeddedInInput) Modifier.fillMaxSize() else Modifier.fillMaxWidth()

    AnimatedContent(
        targetState = sceneIndex,
        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(220)) },
        label = "adaptive_idle_prompt_scene",
        modifier = modifier
            .then(sceneModifier)
            .testTag("adaptive_idle_prompt_stage")
    ) { index ->
        when (index) {
            0 -> IdlePromptAlienAnimation(
                palette = palette,
                statusBadge = cycleTag,
                embeddedInInput = embeddedInInput,
                modifier = sceneModifier
            )
            1 -> OrbitalRelayPromptScene(
                palette = palette,
                statusBadge = cycleTag,
                embeddedInInput = embeddedInInput,
                modifier = sceneModifier
            )
            2 -> QuantumReactorPromptScene(
                palette = palette,
                statusBadge = cycleTag,
                embeddedInInput = embeddedInInput,
                modifier = sceneModifier
            )
            3 -> AsteroidRunnerPromptScene(
                palette = palette,
                statusBadge = cycleTag,
                embeddedInInput = embeddedInInput,
                modifier = sceneModifier
            )
            else -> RadarSonarPromptScene(
                palette = palette,
                statusBadge = cycleTag,
                embeddedInInput = embeddedInInput,
                modifier = sceneModifier
            )
        }
    }
}
