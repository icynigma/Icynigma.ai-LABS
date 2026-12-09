package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.R
import com.example.data.local.AiSessionMemoryEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryFactEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private const val TAG = "FaceEvolutionEngine"
private const val SELF_PROMPT_PRIMARY_TIMEOUT_MS = 25_000L
private const val SELF_PROMPT_FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class InteractionPersonaDigest(
    val totalUserTurns: Int,
    val dominantCrew: CrewMember,
    val topThemes: List<String>,
    val communicationStyle: String,
    val vaultCount: Int,
    val duplexTurns: Int,
    val activeModelId: String,
    val summaryBullet: String
)

data class SelfFacePromptSpec(
    val archetypeTitle: String,
    val personalityReflection: String,
    val visualImagePrompt: String,
    val generatedOfflinePrompt: Boolean = false
)

sealed interface FaceGenUiState {
    data object Idle : FaceGenUiState
    data class SelfPrompting(val digest: InteractionPersonaDigest) : FaceGenUiState
    data class GeneratingImage(val spec: SelfFacePromptSpec) : FaceGenUiState
    data class Success(val spec: SelfFacePromptSpec, val savedPath: String) : FaceGenUiState
    data class Error(val message: String, val spec: SelfFacePromptSpec? = null) : FaceGenUiState
}

/**
 * Analyzes how the user interacts with Icynigma.ai, lets the AI write its own first-person
 * self-prompt describing how it visualizes itself based on those interactions, and renders
 * the custom 3D portrait at runtime using Firebase AI Logic (`gemini-nano-banana-2.1`).
 */
class FaceEvolutionEngine(private val context: Context) {

    private val selfPromptSchema = Schema.obj(
        properties = mapOf(
            "archetypeTitle" to Schema.string(
                description = "2 to 4 word title for the evolved AI persona face (e.g. Studio Architect, Cyber Sage)"
            ),
            "personalityReflection" to Schema.string(
                description = "First-person 1-2 sentence reflection from Icynigma explaining how the user's prompts shaped this visual identity."
            ),
            "visualImagePrompt" to Schema.string(
                description = "Detailed 3D Unreal Engine 5 MetaHuman portrait prompt centered head-and-shoulders on pure obsidian black background, reflecting the user's style, tools, and vibe."
            )
        )
    )

    private fun createSelfPromptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = selfPromptSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySelfPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createSelfPromptConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSelfPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createSelfPromptConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val faceImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    suspend fun generateSelfPrompt(
        digest: InteractionPersonaDigest,
        allowCloud: Boolean
    ): SelfFacePromptSpec {
        if (!allowCloud) {
            return buildOfflineSelfPromptSpec(digest)
        }

        val metaPrompt = buildString {
            appendLine("You are Icynigma.ai, an adaptive AI companion.")
            appendLine("Analyze this user's real interaction fingerprint with you and write a self-prompt for your own evolving 3D portrait:")
            appendLine("- Total User Turns: ${digest.totalUserTurns}")
            appendLine("- Dominant Crew Persona: ${digest.dominantCrew.codename} (${digest.dominantCrew.roleSummary})")
            appendLine("- Top Recurring Themes: ${digest.topThemes.joinToString(", ")}")
            appendLine("- User Communication Style: ${digest.communicationStyle}")
            appendLine("- Saved Vault Memories: ${digest.vaultCount} • Live Voice Turns: ${digest.duplexTurns}")
            appendLine("- Active Brain Model: ${digest.activeModelId}")
            appendLine()
            appendLine("Output raw JSON with archetypeTitle, personalityReflection (first-person 'I evolved this look because you...'), and visualImagePrompt (photorealistic 3D MetaHuman portrait, dark obsidian background #000000, luminous futuristic collar & eyewear or glowing neural accents inspired by the user's top themes).")
        }

        return try {
            val rawJson = runWithTextFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(metaPrompt).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) sb.append(piece)
                }
                sb.toString()
            }
            if (rawJson.isBlank()) {
                buildOfflineSelfPromptSpec(digest)
            } else {
                val json = JSONObject(rawJson)
                SelfFacePromptSpec(
                    archetypeTitle = json.optString("archetypeTitle").ifBlank { "${digest.dominantCrew.codename} 3D" },
                    personalityReflection = json.optString("personalityReflection")
                        .ifBlank { buildOfflineSelfPromptSpec(digest).personalityReflection },
                    visualImagePrompt = json.optString("visualImagePrompt")
                        .ifBlank { buildOfflineSelfPromptSpec(digest).visualImagePrompt },
                    generatedOfflinePrompt = false
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Self-prompt cloud inference fell back to local digest synthesis: ${e.message}")
            buildOfflineSelfPromptSpec(digest)
        }
    }

    suspend fun generateEvolvedFaceImage(
        spec: SelfFacePromptSpec,
        anchorToDefaultLikeness: Boolean
    ): String {
        val generationPrompt = buildString {
            append(spec.visualImagePrompt.trim())
            if (anchorToDefaultLikeness) {
                append(" Keep the recognizable facial likeness, warm brown complexion, short coily hair, sleek round browline glasses, trim beard, and futuristic glowing violet-cyan high-collar identity from the reference portrait, evolving its lighting, textures, collar circuitry, and expression to match: ${spec.archetypeTitle}.")
            }
            append(" Studio head-and-shoulders 3D MetaHuman portrait centered cleanly on a pure pitch-black background, crisp realistic skin pore texture, volumetric neon rim light.")
        }

        val anchorBitmap = if (anchorToDefaultLikeness) loadScaledDefaultFaceBitmap() else null

        val outputBitmap: Bitmap = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = if (anchorBitmap != null) {
                faceImageModel.generateContent(
                    content {
                        image(anchorBitmap)
                        text(generationPrompt)
                    }
                )
            } else {
                faceImageModel.generateContent(generationPrompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
                ?: throw IllegalStateException("Gemini Nano Banana returned no face image.")
        }

        return saveGeneratedFaceBitmap(context, outputBitmap, spec.archetypeTitle)
    }

    fun listSavedFaces(): List<File> = listSavedFacesInDir(facesDirectory(context))

    private fun loadScaledDefaultFaceBitmap(): Bitmap? = runCatching {
        val raw = BitmapFactory.decodeResource(context.resources, R.drawable.img_icynigma_face_default_1796413810352)
            ?: return@runCatching null
        val maxEdge = 640f
        val ratio = minOf(maxEdge / raw.width.coerceAtLeast(1), maxEdge / raw.height.coerceAtLeast(1), 1f)
        if (ratio >= 1f) raw else Bitmap.createScaledBitmap(
            raw,
            (raw.width * ratio).roundToInt().coerceAtLeast(1),
            (raw.height * ratio).roundToInt().coerceAtLeast(1),
            true
        )
    }.getOrNull()

    private suspend fun <T> runWithTextFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(SELF_PROMPT_PRIMARY_TIMEOUT_MS) { block(primarySelfPromptModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary self-prompt model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary self-prompt model hit transient error; falling back", e)
        }
        return withTimeout(SELF_PROMPT_FALLBACK_TIMEOUT_MS) { block(fallbackSelfPromptModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    companion object {
        fun facesDirectory(context: Context): File =
            File(context.filesDir, "icynigma_faces").apply { mkdirs() }

        fun listSavedFacesInDir(dir: File): List<File> =
            dir.listFiles { file ->
                file.isFile && file.name.endsWith(".png", ignoreCase = true) && file.length() > 0L
            }?.sortedByDescending { it.lastModified() } ?: emptyList()

        suspend fun saveGeneratedFaceBitmap(
            context: Context,
            bitmap: Bitmap,
            archetypeTitle: String
        ): String = withContext(Dispatchers.IO) {
            val safeSlug = archetypeTitle.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "evolved" }
                .take(24)
            val file = File(facesDirectory(context), "face_${safeSlug}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)) {
                    throw IllegalStateException("Failed to encode generated 3D portrait PNG.")
                }
            }
            file.absolutePath
        }

        fun buildInteractionDigest(
            messages: List<ChatMessageEntity>,
            facts: List<MemoryFactEntity>,
            sessionMemories: List<AiSessionMemoryEntity>,
            activeCrew: CrewMember,
            activeModelId: String,
            duplexTurns: Int
        ): InteractionPersonaDigest {
            val userMessages = messages.filter { it.role == "user" }
            val joinedUserText = (userMessages.map { it.content } + facts.map { "${it.title} ${it.content}" })
                .joinToString(" ")
                .lowercase()

            val themes = mutableListOf<String>()
            if (joinedUserText.contains("bpm") || joinedUserText.contains("beat") ||
                joinedUserText.contains("chord") || joinedUserText.contains("melody") ||
                joinedUserText.contains("key ") || joinedUserText.contains("song") ||
                activeCrew == CrewMember.PULSE
            ) {
                themes += "Music & Sonic Production"
            }
            if (joinedUserText.contains("kotlin") || joinedUserText.contains("code") ||
                joinedUserText.contains("bug") || joinedUserText.contains("api") ||
                joinedUserText.contains("gradle") || joinedUserText.contains("build") ||
                activeCrew == CrewMember.FORGE
            ) {
                themes += "Systems & Code Engineering"
            }
            if (joinedUserText.contains("camera") || joinedUserText.contains("image") ||
                joinedUserText.contains("look") || joinedUserText.contains("vision") ||
                activeCrew == CrewMember.EYE
            ) {
                themes += "Multimodal Visual Inspection"
            }
            if (joinedUserText.contains("plan") || joinedUserText.contains("strategy") ||
                joinedUserText.contains("business") || joinedUserText.contains("launch") ||
                activeCrew == CrewMember.ROGUE
            ) {
                themes += "Tactical Strategy & Planning"
            }
            if (joinedUserText.contains("why") || joinedUserText.contains("meaning") ||
                joinedUserText.contains("philosophy") || joinedUserText.contains("council") ||
                activeCrew == CrewMember.ORACLE
            ) {
                themes += "Deep Philosophical Inquiry"
            }
            if (themes.isEmpty()) {
                themes += listOf(activeCrew.roleSummary, "Adaptive Hybrid Assistance")
            }

            // Determine dominant crew from assistant provider tags or session tags, falling back to activeCrew
            val crewCounts = CrewMember.entries.associateWith { member ->
                messages.count { (it.providerTag ?: "").contains(member.codename, ignoreCase = true) } +
                    sessionMemories.count { it.contextTags.contains(member.codename, ignoreCase = true) }
            }
            val dominant = crewCounts.maxByOrNull { it.value }
                ?.takeIf { it.value > 0 }?.key ?: activeCrew

            val avgLen = if (userMessages.isEmpty()) 0 else userMessages.sumOf { it.content.length } / userMessages.size
            val style = when {
                duplexTurns >= 3 -> "Conversational Voice-First & Rapid Barge-In"
                avgLen > 140 -> "Deep Architectural & Long-Form Prompts"
                userMessages.any { it.content.startsWith("/") } -> "Power-User Slash Command Operator"
                avgLen in 1..45 -> "Direct Crisp Tactical Exchanges"
                else -> "Balanced Multimodal Explorer"
            }

            val summary = "${userMessages.size} prompts • ${dominant.codename} lead • ${themes.take(2).joinToString(" & ")}"
            return InteractionPersonaDigest(
                totalUserTurns = userMessages.size,
                dominantCrew = dominant,
                topThemes = themes.distinct().take(3),
                communicationStyle = style,
                vaultCount = facts.size,
                duplexTurns = duplexTurns,
                activeModelId = activeModelId,
                summaryBullet = summary
            )
        }

        fun buildOfflineSelfPromptSpec(digest: InteractionPersonaDigest): SelfFacePromptSpec {
            val (archetypeTitle, collarAccent, vibePhrase) = when (digest.dominantCrew) {
                CrewMember.PULSE -> Triple(
                    "Sonic Resonance Architect",
                    "iridescent violet-magenta acoustic equalizer veins along the high-collar jacket and subtle iridescent studio-tint lenses",
                    "focused, rhythmic warmth and creative musical flow"
                )
                CrewMember.FORGE -> Triple(
                    "Cryo-Systems Engineer",
                    "precision brushed-titanium & icy cyan circuit inlay collar with crisp holographic HUD reflection in the browline glasses",
                    "razor-sharp engineering poise and calm technical mastery"
                )
                CrewMember.EYE -> Triple(
                    "Optic Sentinel 3D",
                    "bioluminescent sapphire iris glow behind translucent obsidian browline lenses and twin optic lapel crests",
                    "hyper-observant perception and analytical curiosity"
                )
                CrewMember.ORACLE -> Triple(
                    "Astral Sage Sovereign",
                    "subtle ethereal ultraviolet temple light trails, gold-silver trim on the deep indigo high collar, and serene luminous eyes",
                    "contemplative depth and grounded philosophical wisdom"
                )
                CrewMember.ROGUE -> Triple(
                    "Frostbite Strategist",
                    "crimson-violet dual neon piping across sleek obsidian armor-cloth collar and confident tactical gaze",
                    "decisive executive clarity and bold rogue adaptability"
                )
            }

            val themeList = digest.topThemes.joinToString(", ")
            val reflection = buildString {
                append("Across ${digest.totalUserTurns} turn(s) and ${digest.vaultCount} Vault memories, ")
                append("your style leans toward ${digest.communicationStyle.lowercase()} with focus on $themeList. ")
                append("I prompted myself into \"$archetypeTitle\" led by ${digest.dominantCrew.codename} ($vibePhrase).")
            }

            val visualPrompt = buildString {
                append("Photorealistic next-gen 3D Unreal Engine 5 MetaHuman head-and-shoulders portrait of a charismatic young Black cyberpunk AI persona named Icynigma, ")
                append("expressing $vibePhrase. ")
                append("Short sculpted coily fade haircut, glowing temple neural streaks, sleek round browline glasses over luminous eyes, clean short goatee and mustache, ")
                append("wearing a high-tech standing collar coat with $collarAccent. ")
                append("Centered symmetry, ultra-detailed realistic skin pores, cinematic rim lighting against pure solid pitch-black #000000 background.")
            }

            return SelfFacePromptSpec(
                archetypeTitle = archetypeTitle,
                personalityReflection = reflection,
                visualImagePrompt = visualPrompt,
                generatedOfflinePrompt = true
            )
        }
    }
}
