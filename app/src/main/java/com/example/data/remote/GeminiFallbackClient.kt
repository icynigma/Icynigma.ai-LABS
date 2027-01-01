package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.IcynigmaDefaults
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeout
import kotlin.math.roundToInt

private const val TAG = "GeminiFallbackClient"

open class GeminiFallbackClient {
    private fun createModel(modelName: String, systemInstructionText: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.7f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = if (modelName.equals(IcynigmaDefaults.DEFAULT_FAST_GEMINI_MODEL, ignoreCase = true)) {
                        ThinkingLevel.MINIMAL
                    } else {
                        ThinkingLevel.LOW
                    }
                }
            },
            systemInstruction = content {
                text(systemInstructionText)
            }
        )

    open fun streamGenerate(
        systemPrompt: String,
        historyTurns: List<OllamaChatTurn>,
        userPrompt: String,
        bitmaps: List<Bitmap> = emptyList(),
        preferredModelName: String = IcynigmaDefaults.DEFAULT_GEMINI_MODEL,
        onModelSwitched: (String) -> Unit = {}
    ): Flow<String> = flow {
        val normalizedBitmaps = bitmaps.map { capBitmapForCloud(it) }
        val contextTranscript = buildContextTranscript(historyTurns, userPrompt)
        val inputContent = content {
            normalizedBitmaps.forEach { bmp -> image(bmp) }
            text(contextTranscript)
        }

        val primaryModelName = preferredModelName
            .takeIf { it.startsWith("gemini-", ignoreCase = true) }
            ?: IcynigmaDefaults.DEFAULT_GEMINI_MODEL

        var emittedAny = false
        var lastError: Exception? = null

        // Tier A: Stream from primary free-tier Gemini model on IO dispatcher
        try {
            val model = createModel(primaryModelName, systemPrompt)
            withTimeout(PRIMARY_STREAM_TIMEOUT_MS) {
                model.generateContentStream(inputContent).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        emittedAny = true
                        emit(piece)
                    }
                }
            }
            if (emittedAny) return@flow
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Streaming on $primaryModelName timed out after ${PRIMARY_STREAM_TIMEOUT_MS}ms; falling back cleanly", e)
            lastError = e
            if (emittedAny) return@flow
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Streaming on $primaryModelName failed: ${e.message}", e)
            lastError = e
            if (emittedAny) return@flow
            if (isNonRetryableCloudError(e)) {
                throw IllegalStateException(
                    lastError.localizedMessage ?: "Cloud Gemini unavailable (non-retryable error).",
                    lastError
                )
            }
        }

        // Tier B: Ultra-fast unary fallback using gemini-3.5-flash-lite (avoids SSE stalls)
        val fastModelName = IcynigmaDefaults.DEFAULT_FAST_GEMINI_MODEL
        try {
            onModelSwitched(fastModelName)
            val fastModel = createModel(fastModelName, systemPrompt)
            val response = withTimeout(FAST_UNARY_TIMEOUT_MS) {
                fastModel.generateContent(inputContent)
            }
            val text = response.text.orEmpty()
            if (text.isNotBlank()) {
                emit(text)
                return@flow
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Unary fallback on $fastModelName timed out after ${FAST_UNARY_TIMEOUT_MS}ms", e)
            lastError = e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unary fallback on $fastModelName failed: ${e.message}", e)
            lastError = e
        }

        val reason = when (lastError) {
            is TimeoutCancellationException ->
                "Cloud Gemini requests timed out across both $primaryModelName and $fastModelName. Check network connectivity and retry."
            else ->
                lastError?.localizedMessage ?: "Cloud Gemini models did not return content."
        }
        throw IllegalStateException(reason, lastError)
    }.flowOn(Dispatchers.IO)

    companion object {
        const val PRIMARY_STREAM_TIMEOUT_MS = 12_000L
        const val FAST_UNARY_TIMEOUT_MS = 10_000L

        internal fun isNonRetryableCloudError(error: Throwable?): Boolean {
            if (error == null) return false
            val msg = buildString {
                append(error::class.java.simpleName)
                append(' ')
                append(error.message.orEmpty())
                error.cause?.let {
                    append(' ')
                    append(it::class.java.simpleName)
                    append(' ')
                    append(it.message.orEmpty())
                }
            }.lowercase()
            return msg.contains("app check") ||
                msg.contains("appcheck") ||
                msg.contains("api key") ||
                msg.contains("api_key") ||
                msg.contains("permission_denied") ||
                msg.contains("permission denied") ||
                msg.contains("unauthenticated") ||
                msg.contains("unauthorized") ||
                msg.contains("forbidden") ||
                msg.contains("http 401") ||
                msg.contains("http 403") ||
                msg.contains("status 401") ||
                msg.contains("status 403") ||
                msg.contains("quota exceeded") ||
                msg.contains("resource_exhausted") ||
                msg.contains("billing") ||
                msg.contains("not initialized") ||
                msg.contains("invalidargument") ||
                msg.contains("invalid argument")
        }
    }

    private fun buildContextTranscript(
        historyTurns: List<OllamaChatTurn>,
        userPrompt: String
    ): String = buildString {
        val recent = historyTurns.filter { it.role != "system" }.takeLast(8)
        if (recent.isNotEmpty()) {
            appendLine("Recent conversation context:")
            recent.forEach { turn ->
                appendLine("${turn.role.uppercase()}: ${turn.content.take(1_500)}")
            }
            appendLine()
        }
        append("USER: ")
        append(userPrompt)
    }

    private fun capBitmapForCloud(source: Bitmap, maxEdge: Int = 768): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val ratio = minOf(maxEdge.toFloat() / w, maxEdge.toFloat() / h, 1f)
        if (ratio >= 1f) return source
        return Bitmap.createScaledBitmap(
            source,
            (w * ratio).roundToInt().coerceAtLeast(1),
            (h * ratio).roundToInt().coerceAtLeast(1),
            true
        )
    }
}
