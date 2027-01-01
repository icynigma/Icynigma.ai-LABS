package com.example.data.local

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import android.util.Log
import com.example.data.remote.OllamaChatTurn
import com.example.domain.DeviceResourceSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.nehuatl.llamacpp.LlamaHelper
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlin.coroutines.resume

private const val TAG = "NativeInferenceEngine"

data class NativeEngineStatus(
    val isRuntimeAvailable: Boolean = false,
    val isModelLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val isGenerating: Boolean = false,
    val loadedModelId: String? = null,
    val loadedModelUri: String? = null,
    val loadedContextLength: Int = 4096,
    val activeThreads: Int = 4,
    val lastTokensPerSecond: Float = 0f,
    val lastDurationMs: Long = 0L,
    val lastError: String? = null,
    val detailMessage: String = "Native llama.cpp runtime ready"
)

/**
 * Contract for embedded in-process local LLM inference (Layer B).
 * Runs completely inside the Android APK without Ollama, Termux, or any external server.
 */
interface LocalInferenceEngine {
    val status: StateFlow<NativeEngineStatus>

    fun isRuntimeAvailable(): Boolean

    suspend fun loadModel(
        modelId: String,
        modelUriString: String,
        contextLength: Int = 4096,
        useMmap: Boolean = true,
        chatTemplate: String = "chatml"
    ): Result<String>

    fun unloadModel()

    fun stopGeneration()

    fun streamChat(
        turns: List<OllamaChatTurn>,
        maxPredictTokens: Int = 1024
    ): Flow<String>
}

/**
 * Production native ARM64 GGUF inference engine powered by the prebuilt `llamacpp-kotlin` AAR
 * (`org.nehuatl.llamacpp.LlamaHelper`).
 *
 * Gracefully detects JVM/Robolectric or unsupported ABIs without throwing `UnsatisfiedLinkError`.
 */
class LlamaCppNativeEngine(
    private val context: Context
) : LocalInferenceEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val llmEvents = MutableSharedFlow<LlamaHelper.LLMEvent>(extraBufferCapacity = 256)

    private val _status = MutableStateFlow(
        NativeEngineStatus(
            isRuntimeAvailable = probeNativeLibrarySupport(),
            detailMessage = if (probeNativeLibrarySupport()) {
                "Embedded llama.cpp ARM64 runtime available"
            } else {
                "Native runtime inactive on this ABI/JVM (install on ARM64 Android device)"
            }
        )
    )
    override val status: StateFlow<NativeEngineStatus> = _status.asStateFlow()

    @Volatile
    private var helper: LlamaHelper? = null

    @Volatile
    private var activeLoadModelId: String? = null

    override fun isRuntimeAvailable(): Boolean = _status.value.isRuntimeAvailable

    private fun getOrCreateHelper(): LlamaHelper? {
        if (!isRuntimeAvailable()) return null
        helper?.let { return it }
        return synchronized(this) {
            helper ?: runCatching {
                LlamaHelper(
                    contentResolver = context.contentResolver,
                    scope = scope,
                    sharedFlow = llmEvents
                ).also { helper = it }
            }.onFailure { err ->
                Log.w(TAG, "Failed to initialize LlamaHelper: ${err.message}")
                _status.update {
                    it.copy(
                        isRuntimeAvailable = false,
                        lastError = err.message ?: err::class.java.simpleName,
                        detailMessage = "Native llama.cpp unavailable: ${err.message ?: "init error"}"
                    )
                }
            }.getOrNull()
        }
    }

    override suspend fun loadModel(
        modelId: String,
        modelUriString: String,
        contextLength: Int,
        useMmap: Boolean,
        chatTemplate: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val instance = getOrCreateHelper()
            ?: return@withContext Result.failure(
                IllegalStateException(_status.value.detailMessage)
            )
        if (modelUriString.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Blank model URI"))
        }

        val normalizedUri = normalizeModelUri(modelUriString)
        val safeCtx = contextLength.coerceIn(1024, 8192)
        val resources = inspectDeviceResources(context)
        val threads = if (resources.isThermallyThrottled) 2 else resources.recommendedThreads

        _status.update {
            it.copy(
                isLoading = true,
                lastError = null,
                detailMessage = "Loading $modelId into native memory (ctx=$safeCtx)..."
            )
        }

        val loadResult = runCatching {
            // Release prior model context deterministically before allocating a new one
            if (_status.value.isModelLoaded) {
                runCatching { instance.release() }
            }

            suspendCancellableCoroutine<Result<String>> { cont ->
                var resumed = false
                fun finish(res: Result<String>) {
                    if (!resumed && cont.isActive) {
                        resumed = true
                        cont.resume(res)
                    }
                }
                try {
                    instance.load(
                        path = normalizedUri,
                        contextLength = safeCtx,
                        useMmap = useMmap,
                        loaded = { contextPtr ->
                            activeLoadModelId = modelId
                            _status.update {
                                it.copy(
                                    isLoading = false,
                                    isModelLoaded = true,
                                    loadedModelId = modelId,
                                    loadedModelUri = normalizedUri,
                                    loadedContextLength = safeCtx,
                                    activeThreads = threads,
                                    lastError = null,
                                    detailMessage = "Loaded locally • $modelId (ctx=$safeCtx, ptr=$contextPtr)"
                                )
                            }
                            finish(Result.success("Loaded $modelId on embedded llama.cpp (ctx=$safeCtx)"))
                        },
                        failed = { reason ->
                            val cleanReason = reason.ifBlank { "Unsupported or corrupted GGUF weights" }
                            activeLoadModelId = null
                            _status.update {
                                it.copy(
                                    isLoading = false,
                                    isModelLoaded = false,
                                    loadedModelId = null,
                                    loadedModelUri = null,
                                    lastError = cleanReason,
                                    detailMessage = "Load failed: $cleanReason"
                                )
                            }
                            finish(Result.failure(IllegalStateException(cleanReason)))
                        }
                    )
                } catch (e: Throwable) {
                    val cleanReason = e.message ?: e::class.java.simpleName
                    _status.update {
                        it.copy(
                            isLoading = false,
                            isModelLoaded = false,
                            lastError = cleanReason,
                            detailMessage = "Native load error: $cleanReason"
                        )
                    }
                    finish(Result.failure(e))
                }
                cont.invokeOnCancellation {
                    runCatching { instance.abort() }
                }
            }
        }.getOrElse { err ->
            _status.update {
                it.copy(
                    isLoading = false,
                    isModelLoaded = false,
                    lastError = err.message ?: err::class.java.simpleName,
                    detailMessage = "Native load error: ${err.message ?: "unknown"}"
                )
            }
            Result.failure(err)
        }

        loadResult
    }

    override fun unloadModel() {
        val current = helper
        if (current != null) {
            scope.launch {
                runCatching { current.stopPrediction() }
                runCatching { current.release() }
            }
        }
        activeLoadModelId = null
        _status.update {
            it.copy(
                isLoading = false,
                isGenerating = false,
                isModelLoaded = false,
                loadedModelId = null,
                loadedModelUri = null,
                detailMessage = if (it.isRuntimeAvailable) {
                    "Model unloaded • Native runtime idle"
                } else {
                    it.detailMessage
                }
            )
        }
    }

    override fun stopGeneration() {
        runCatching { helper?.stopPrediction() }
        _status.update { it.copy(isGenerating = false) }
    }

    override fun streamChat(
        turns: List<OllamaChatTurn>,
        maxPredictTokens: Int
    ): Flow<String> = flow {
        val instance = helper ?: throw IllegalStateException("Native llama.cpp engine not initialized")
        if (!_status.value.isModelLoaded) {
            throw IllegalStateException("No local GGUF model is loaded")
        }

        val prompt = formatChatMlPrompt(turns)
        val startMs = System.currentTimeMillis()
        _status.update { it.copy(isGenerating = true, lastError = null) }

        var predictJob: kotlinx.coroutines.Job? = null
        try {
            collectLlamaStreamEvents(
                events = llmEvents,
                maxPredictTokens = maxPredictTokens,
                onTriggerPredict = {
                    predictJob = scope.launch {
                        runCatching {
                            instance.predict(
                                prompt = prompt,
                                partialCompletion = true
                            )
                        }.onFailure { err ->
                            llmEvents.tryEmit(
                                LlamaHelper.LLMEvent.Error(err.message ?: "Native prediction failed")
                            )
                        }
                    }
                },
                onStopRequested = { stopGeneration() },
                onDone = { tokenCount, durationMs ->
                    val elapsedMs = (durationMs.takeIf { it > 0L }
                        ?: (System.currentTimeMillis() - startMs)).coerceAtLeast(1L)
                    val tps = (tokenCount.toFloat() / (elapsedMs / 1000f)).coerceAtLeast(0f)
                    _status.update {
                        it.copy(
                            isGenerating = false,
                            lastTokensPerSecond = tps,
                            lastDurationMs = elapsedMs,
                            detailMessage = "Local inference complete • %.1f tok/s".format(tps)
                        )
                    }
                },
                onError = { message ->
                    _status.update {
                        it.copy(
                            isGenerating = false,
                            lastError = message,
                            detailMessage = "Native error: $message"
                        )
                    }
                }
            ).collect { token ->
                emit(token)
            }
        } catch (e: CancellationException) {
            stopGeneration()
            throw e
        } finally {
            predictJob?.cancel()
            _status.update { it.copy(isGenerating = false) }
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        /**
         * Subscribes to LlamaHelper events BEFORE triggering prediction and terminates
         * deterministically on Done, Error, or maxPredictTokens (fixing SharedFlow hang).
         */
        fun collectLlamaStreamEvents(
            events: SharedFlow<LlamaHelper.LLMEvent>,
            maxPredictTokens: Int,
            onTriggerPredict: () -> Unit,
            onStopRequested: () -> Unit = {},
            onDone: (tokenCount: Int, durationMs: Long) -> Unit = { _, _ -> },
            onError: (String) -> Unit = {}
        ): Flow<String> = flow {
            var emittedTokens = 0
            events
                .onSubscription { onTriggerPredict() }
                .transformWhile { event ->
                    when (event) {
                        is LlamaHelper.LLMEvent.Ongoing -> {
                            emittedTokens = event.tokenCount.coerceAtLeast(emittedTokens + 1)
                            if (event.word.isNotEmpty()) {
                                emit(event.word)
                            }
                            if (emittedTokens >= maxPredictTokens) {
                                onStopRequested()
                                onDone(emittedTokens, 0L)
                                false
                            } else {
                                true
                            }
                        }
                        is LlamaHelper.LLMEvent.Done -> {
                            val count = event.tokenCount.takeIf { it > 0 } ?: emittedTokens
                            onDone(count, event.duration)
                            false
                        }
                        is LlamaHelper.LLMEvent.Error -> {
                            onError(event.message)
                            throw IllegalStateException(event.message)
                        }
                        else -> true
                    }
                }
                .collect { emit(it) }
        }

        /**
         * Formats conversation turns into ChatML suitable for Qwen2.5, Qwen3.5,
         * DeepSeek-V4-Pro Heretic, and Gone Rogue GGUF models.
         */
        fun formatChatMlPrompt(turns: List<OllamaChatTurn>): String {
            return buildString {
                turns.forEach { turn ->
                    val role = when (turn.role.lowercase()) {
                        "system" -> "system"
                        "assistant" -> "assistant"
                        else -> "user"
                    }
                    append("<|im_start|>")
                    append(role)
                    append('\n')
                    append(turn.content.trim())
                    append("<|im_end|>\n")
                }
                append("<|im_start|>assistant\n")
            }
        }

        fun normalizeModelUri(rawPathOrUri: String): String {
            val trimmed = rawPathOrUri.trim()
            return when {
                trimmed.startsWith("content://", ignoreCase = true) -> trimmed
                trimmed.startsWith("file://", ignoreCase = true) -> trimmed
                trimmed.startsWith("/") -> Uri.fromFile(File(trimmed)).toString()
                else -> trimmed
            }
        }

        private fun probeNativeLibrarySupport(): Boolean {
            return runCatching {
                val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
                val isSupportedAbi = abi.contains("arm64") || abi.contains("armeabi") ||
                    abi.contains("x86_64") || abi.contains("x86")
                if (!isSupportedAbi) return@runCatching false
                Class.forName("org.nehuatl.llamacpp.LlamaHelper")
                true
            }.getOrDefault(false)
        }

        /**
         * Computes real SHA-256 checksum for passive model file integrity verification.
         */
        fun computeSha256(input: InputStream): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            var read = input.read(buffer)
            while (read != -1) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        /**
         * Checks real RAM, disk free space, ABI, CPU cores, and Android thermal throttling status.
         */
        fun inspectDeviceResources(context: Context): DeviceResourceSnapshot {
            val cores = Runtime.getRuntime().availableProcessors().coerceIn(2, 16)
            val memInfo = ActivityManager.MemoryInfo()
            val am = runCatching {
                context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            }.getOrNull()
            runCatching { am?.getMemoryInfo(memInfo) }
            val totalRamMb = if (memInfo.totalMem > 0L) memInfo.totalMem / (1024L * 1024L) else 4096L
            val availRamMb = if (memInfo.availMem > 0L) memInfo.availMem / (1024L * 1024L) else 2048L

            var freeStorageMb = 0L
            var totalStorageMb = 0L
            runCatching {
                val stat = StatFs(context.filesDir.absolutePath)
                freeStorageMb = stat.availableBytes / (1024L * 1024L)
                totalStorageMb = stat.totalBytes / (1024L * 1024L)
            }

            val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "unknown" }
            val isArm64 = abi.contains("arm64", ignoreCase = true)

            val (thermalLabel, isThrottled) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val pm = runCatching {
                    context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                }.getOrNull()
                when (pm?.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE,
                    PowerManager.THERMAL_STATUS_LIGHT -> "Nominal" to false
                    PowerManager.THERMAL_STATUS_MODERATE -> "Warm" to false
                    PowerManager.THERMAL_STATUS_SEVERE -> "Throttled (Severe)" to true
                    PowerManager.THERMAL_STATUS_CRITICAL,
                    PowerManager.THERMAL_STATUS_EMERGENCY,
                    PowerManager.THERMAL_STATUS_SHUTDOWN -> "Throttled (Critical)" to true
                    else -> "Nominal" to false
                }
            } else {
                "Nominal" to false
            }

            val recommendedQuant = when {
                totalRamMb >= 7500L -> "Q4_K_M / Q6_K"
                totalRamMb >= 3800L -> "Q4_K_M"
                else -> "Q3_K_S"
            }
            val baseThreads = if (isArm64) 4.coerceAtMost(cores) else (cores / 2).coerceIn(2, 4)
            val recommendedThreads = if (isThrottled) 2 else baseThreads

            return DeviceResourceSnapshot(
                totalRamMb = totalRamMb,
                availableRamMb = availRamMb,
                freeStorageMb = freeStorageMb,
                totalStorageMb = totalStorageMb,
                cpuCores = cores,
                primaryAbi = abi,
                isArm64 = isArm64,
                thermalStatusLabel = thermalLabel,
                isThermallyThrottled = isThrottled,
                recommendedThreads = recommendedThreads,
                recommendedQuant = recommendedQuant
            )
        }
    }
}
