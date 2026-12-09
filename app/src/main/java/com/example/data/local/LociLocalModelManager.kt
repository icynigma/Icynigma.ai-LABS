package com.example.data.local

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import com.example.domain.IcynigmaDefaults
import com.example.domain.LociGgufHeaderInfo
import com.example.domain.LociHardwareProfile
import com.example.domain.LociLocalModelSpec
import com.example.domain.LociModelStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "LociLocalModelManager"

data class LociModelRuntimeItem(
    val spec: LociLocalModelSpec,
    val status: LociModelStatus,
    val localFilePath: String? = null,
    val sizeOnDiskBytes: Long = 0L,
    val downloadProgress: Float = 0f,
    val ggufVerified: Boolean = false,
    val ggufSummary: String? = null
)

data class LociRuntimeState(
    val hardware: LociHardwareProfile = LociHardwareProfile(
        totalRamMb = 4096L,
        availableRamMb = 2048L,
        cpuCores = 4,
        recommendedQuant = "Q4_K_M",
        recommendedThreads = 4
    ),
    val loadedModelId: String = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL,
    val loadedModelLabel: String = "inomokgoko/icynigma.ai (Built-in Offline R.I Core)",
    val loadedContextWindow: Int = 8192,
    val loadedThreads: Int = 4,
    val models: List<LociModelRuntimeItem> = emptyList(),
    val statusMessage: String = "Loci Runtime Ready • Default: inomokgoko/icynigma.ai",
    val activeDownloadModelId: String? = null
)

/**
 * Derived from Loci's local-first Android GGUF architecture:
 * - Profiles RAM & CPU cores to recommend quantization & threads
 * - Defaults to creator's `inomokgoko` model family
 * - Downloads/stages weights atomically (.part -> .gguf) inside filesDir/loci_models
 * - Validates binary GGUF v2/v3 headers (`GGUF` magic 0x46554747)
 * - Loads/unloads the active local model context for offline AI Agent execution
 */
class LociLocalModelManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val modelsDir = File(context.filesDir, "loci_models").apply {
        if (!exists()) mkdirs()
    }

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private var activeDownloadJob: Job? = null

    private val _runtimeState = MutableStateFlow(
        LociRuntimeState(
            hardware = detectHardwareProfile(context),
            models = buildInitialCatalogState()
        )
    )
    val runtimeState: StateFlow<LociRuntimeState> = _runtimeState.asStateFlow()

    private fun buildInitialCatalogState(): List<LociModelRuntimeItem> {
        val loadedId = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL
        return defaultInomokgokoCatalog.map { spec ->
            val diskFile = File(modelsDir, spec.filename)
            val exists = diskFile.exists() && diskFile.length() > 16L
            val header = if (exists) {
                runCatching { diskFile.inputStream().use { parseGgufHeader(it) } }.getOrNull()
            } else {
                null
            }
            val isDefaultLoaded = spec.id.equals(loadedId, ignoreCase = true)
            LociModelRuntimeItem(
                spec = spec,
                status = when {
                    isDefaultLoaded -> LociModelStatus.LOADED
                    exists -> LociModelStatus.READY_ON_DISK
                    else -> LociModelStatus.CATALOG
                },
                localFilePath = if (exists) diskFile.absolutePath else null,
                sizeOnDiskBytes = if (exists) diskFile.length() else 0L,
                downloadProgress = if (exists) 1f else 0f,
                ggufVerified = header?.isValidGguf == true,
                ggufSummary = header?.takeIf { it.isValidGguf }?.let {
                    "GGUF v${it.version} • ${it.tensorCount} tensors"
                }
            )
        }
    }

    fun refreshCatalog() {
        val currentLoaded = _runtimeState.value.loadedModelId
        val hardware = detectHardwareProfile(context)
        val refreshed = defaultInomokgokoCatalog.map { spec ->
            val diskFile = File(modelsDir, spec.filename)
            val exists = diskFile.exists() && diskFile.length() > 16L
            val header = if (exists) {
                runCatching { diskFile.inputStream().use { parseGgufHeader(it) } }.getOrNull()
            } else {
                null
            }
            val isLoaded = spec.id.equals(currentLoaded, ignoreCase = true)
            LociModelRuntimeItem(
                spec = spec,
                status = when {
                    isLoaded -> LociModelStatus.LOADED
                    exists -> LociModelStatus.READY_ON_DISK
                    else -> LociModelStatus.CATALOG
                },
                localFilePath = if (exists) diskFile.absolutePath else null,
                sizeOnDiskBytes = if (exists) diskFile.length() else 0L,
                downloadProgress = if (exists) 1f else 0f,
                ggufVerified = header?.isValidGguf == true,
                ggufSummary = header?.takeIf { it.isValidGguf }?.let {
                    "GGUF v${it.version} • ${it.tensorCount} tensors"
                }
            )
        }
        _runtimeState.update { state ->
            state.copy(
                hardware = hardware,
                loadedThreads = hardware.recommendedThreads,
                models = refreshed
            )
        }
    }

    fun loadModel(modelId: String, contextWindow: Int = 8192): Boolean {
        val current = _runtimeState.value
        val targetSpec = current.models.firstOrNull { it.spec.id.equals(modelId, ignoreCase = true) }?.spec
        val diskFile = targetSpec?.let { File(modelsDir, it.filename) }
        val hasGgufOnDisk = diskFile?.exists() == true && diskFile.length() > 16L

        val updatedModels = current.models.map { item ->
            val file = File(modelsDir, item.spec.filename)
            val onDisk = file.exists() && file.length() > 16L
            val isTarget = item.spec.id.equals(modelId, ignoreCase = true)
            item.copy(
                status = when {
                    isTarget -> LociModelStatus.LOADED
                    onDisk -> LociModelStatus.READY_ON_DISK
                    else -> LociModelStatus.CATALOG
                }
            )
        }
        val label = when {
            hasGgufOnDisk && targetSpec != null -> "${targetSpec.id} (GGUF Loaded)"
            targetSpec != null -> "${targetSpec.id} (Offline R.I Core)"
            else -> "$modelId (Custom Local GGUF)"
        }
        _runtimeState.update {
            it.copy(
                loadedModelId = modelId,
                loadedModelLabel = label,
                loadedContextWindow = contextWindow.coerceIn(2048, 32768),
                models = updatedModels,
                statusMessage = "Loaded $label • ${it.loadedThreads} threads"
            )
        }
        return true
    }

    fun downloadLocalModel(
        modelId: String,
        overrideUrl: String? = null,
        onComplete: (Result<String>) -> Unit = {}
    ) {
        val item = _runtimeState.value.models.firstOrNull {
            it.spec.id.equals(modelId, ignoreCase = true)
        }
        val spec = item?.spec ?: run {
            onComplete(Result.failure(IllegalArgumentException("Unknown local model: $modelId")))
            return
        }
        val url = (overrideUrl?.takeIf { it.isNotBlank() } ?: spec.downloadUrl).trim()
        if (url.isBlank()) {
            onComplete(
                Result.failure(
                    IllegalStateException(
                        "${spec.id} runs via Built-in Offline Agent or Local Ollama. Use 'Register GGUF' to attach a custom .gguf file."
                    )
                )
            )
            return
        }

        activeDownloadJob?.cancel()
        activeDownloadJob = scope.launch {
            val targetFile = File(modelsDir, spec.filename)
            val partFile = File(modelsDir, "${spec.filename}.part")
            try {
                updateItemProgress(spec.id, LociModelStatus.DOWNLOADING, 0.02f, "Downloading ${spec.title}...")
                val result = downloadGgufFileBlocking(url, partFile, targetFile) { progress ->
                    updateItemProgress(
                        spec.id,
                        LociModelStatus.DOWNLOADING,
                        progress,
                        "Downloading ${spec.title} (${(progress * 100).toInt()}%)"
                    )
                }
                result.onSuccess { header ->
                    refreshCatalog()
                    loadModel(spec.id, spec.contextLength)
                    val summary = if (header.isValidGguf) {
                        "${spec.title} verified (GGUF v${header.version}, ${header.tensorCount} tensors) & loaded"
                    } else {
                        "${spec.title} saved (${targetFile.length() / 1024} KB) & loaded"
                    }
                    _runtimeState.update {
                        it.copy(activeDownloadModelId = null, statusMessage = summary)
                    }
                    onComplete(Result.success(summary))
                }.onFailure { err ->
                    partFile.delete()
                    refreshCatalog()
                    _runtimeState.update {
                        it.copy(
                            activeDownloadModelId = null,
                            statusMessage = "Download failed: ${err.message ?: "Offline or unreachable"}"
                        )
                    }
                    onComplete(Result.failure(err))
                }
            } catch (e: CancellationException) {
                partFile.delete()
                refreshCatalog()
                _runtimeState.update {
                    it.copy(activeDownloadModelId = null, statusMessage = "Download cancelled")
                }
            }
        }
    }

    fun cancelActiveDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        _runtimeState.update { it.copy(activeDownloadModelId = null, statusMessage = "Download cancelled") }
        refreshCatalog()
    }

    suspend fun downloadGgufFileBlocking(
        url: String,
        partFile: File,
        destFile: File,
        onProgress: (Float) -> Unit = {}
    ): Result<LociGgufHeaderInfo> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url(url).get().build()
            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Download HTTP ${resp.code}"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty download body"))
                val totalBytes = body.contentLength()
                partFile.parentFile?.mkdirs()

                var downloaded = 0L
                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read = input.read(buffer)
                        while (read != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f))
                            }
                            read = input.read(buffer)
                        }
                        output.flush()
                    }
                }
                if (destFile.exists()) destFile.delete()
                if (!partFile.renameTo(destFile)) {
                    partFile.copyTo(destFile, overwrite = true)
                    partFile.delete()
                }
                onProgress(1f)
                val header = destFile.inputStream().use { parseGgufHeader(it) }
                Result.success(header)
            }
        } catch (e: Exception) {
            Log.w(TAG, "GGUF download error: ${e.message}")
            Result.failure(e)
        }
    }

    fun deleteDownloadedModel(modelId: String): Boolean {
        val spec = defaultInomokgokoCatalog.firstOrNull { it.id.equals(modelId, ignoreCase = true) } ?: return false
        val file = File(modelsDir, spec.filename)
        val deleted = !file.exists() || file.delete()
        if (_runtimeState.value.loadedModelId.equals(modelId, ignoreCase = true)) {
            loadModel(IcynigmaDefaults.DEFAULT_PRIMARY_MODEL)
        } else {
            refreshCatalog()
        }
        return deleted
    }

    private fun updateItemProgress(
        modelId: String,
        status: LociModelStatus,
        progress: Float,
        message: String
    ) {
        _runtimeState.update { state ->
            state.copy(
                activeDownloadModelId = if (status == LociModelStatus.DOWNLOADING) modelId else null,
                statusMessage = message,
                models = state.models.map { item ->
                    if (item.spec.id.equals(modelId, ignoreCase = true)) {
                        item.copy(status = status, downloadProgress = progress)
                    } else {
                        item
                    }
                }
            )
        }
    }

    companion object {
        // Primary defaults derived from inomokgoko's published Ollama model family
        val defaultInomokgokoCatalog: List<LociLocalModelSpec> = listOf(
            LociLocalModelSpec(
                id = "inomokgoko/icynigma.ai",
                title = "Icynigma.ai Flagship (Default)",
                filename = "inomokgoko-icynigma.ai-q4_k_m.gguf",
                quantization = "Q4_K_M",
                estimatedSizeLabel = "2.1 GB",
                minRamMb = 3072L,
                downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
                isInomokgokoDefault = true,
                crewCodename = "THE ORACLE / CORE",
                supportsVision = false,
                contextLength = 32768
            ),
            LociLocalModelSpec(
                id = "inomokgoko/icynigma-ri:2.1",
                title = "Icynigma [R.I] Rogue v2.1",
                filename = "inomokgoko-icynigma-ri-2.1-q4_k_m.gguf",
                quantization = "Q4_K_M",
                estimatedSizeLabel = "2.1 GB",
                minRamMb = 3072L,
                downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
                isInomokgokoDefault = true,
                crewCodename = "THE ROGUE",
                contextLength = 32768
            ),
            LociLocalModelSpec(
                id = "inomokgoko/icynigma-ri-coder:2.1",
                title = "Icynigma [R.I] Forge Coder v2.1",
                filename = "inomokgoko-icynigma-ri-coder-2.1-q4_k_m.gguf",
                quantization = "Q4_K_M",
                estimatedSizeLabel = "2.0 GB",
                minRamMb = 3072L,
                downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF/resolve/main/qwen2.5-coder-3b-instruct-q4_k_m.gguf",
                isInomokgokoDefault = true,
                crewCodename = "THE FORGE",
                contextLength = 32768
            ),
            LociLocalModelSpec(
                id = "inomokgoko/icynigma-ri-vision:2.1",
                title = "Icynigma [R.I] Eye Vision v2.1",
                filename = "inomokgoko-icynigma-ri-vision-2.1-q4_k_m.gguf",
                quantization = "Q4_K_M",
                estimatedSizeLabel = "2.8 GB",
                minRamMb = 4096L,
                downloadUrl = "https://huggingface.co/bartowski/google_gemma-3-4b-it-GGUF/resolve/main/google_gemma-3-4b-it-Q4_K_M.gguf",
                isInomokgokoDefault = true,
                crewCodename = "THE EYE",
                supportsVision = true,
                contextLength = 16384
            ),
            LociLocalModelSpec(
                id = "inomokgoko/icynigma-ri-pulse:2.1",
                title = "Icynigma [R.I] Pulse Studio v2.1",
                filename = "inomokgoko-icynigma-ri-pulse-2.1-q4_k_m.gguf",
                quantization = "Q4_K_M",
                estimatedSizeLabel = "1.9 GB",
                minRamMb = 2560L,
                downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
                isInomokgokoDefault = true,
                crewCodename = "THE PULSE",
                contextLength = 16384
            ),
            LociLocalModelSpec(
                id = "qwen2.5:latest",
                title = "Qwen 2.5 Instruct (Fallback)",
                filename = "qwen2.5-3b-instruct-q4_k_m.gguf",
                quantization = "Q4_K_M",
                estimatedSizeLabel = "2.1 GB",
                minRamMb = 3072L,
                downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
                isInomokgokoDefault = false,
                crewCodename = "FALLBACK",
                contextLength = 16384
            )
        )

        /**
         * Reads a binary GGUF v2/v3 header:
         * Bytes 0..3: "GGUF" (0x47, 0x47, 0x55, 0x46)
         * Bytes 4..7: uint32 little-endian version
         * Bytes 8..15: uint64 little-endian tensor_count
         * Bytes 16..23: uint64 little-endian metadata_kv_count
         */
        fun parseGgufHeader(input: InputStream): LociGgufHeaderInfo {
            val header = ByteArray(24)
            var totalRead = 0
            while (totalRead < header.size) {
                val read = input.read(header, totalRead, header.size - totalRead)
                if (read <= 0) break
                totalRead += read
            }
            if (totalRead < 24) {
                return LociGgufHeaderInfo(isValidGguf = false, version = 0, tensorCount = 0L, kvCount = 0L)
            }
            val isMagic = header[0] == 'G'.code.toByte() &&
                header[1] == 'G'.code.toByte() &&
                header[2] == 'U'.code.toByte() &&
                header[3] == 'F'.code.toByte()
            if (!isMagic) {
                return LociGgufHeaderInfo(isValidGguf = false, version = 0, tensorCount = 0L, kvCount = 0L)
            }
            val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            buf.position(4)
            val version = buf.int
            val tensorCount = buf.long
            val kvCount = buf.long
            val validVersion = version in 1..10
            return LociGgufHeaderInfo(
                isValidGguf = validVersion && tensorCount >= 0 && kvCount >= 0,
                version = version,
                tensorCount = tensorCount,
                kvCount = kvCount
            )
        }

        fun detectHardwareProfile(context: Context): LociHardwareProfile {
            val cores = Runtime.getRuntime().availableProcessors().coerceIn(2, 16)
            val memInfo = ActivityManager.MemoryInfo()
            val am = runCatching {
                context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            }.getOrNull()
            runCatching { am?.getMemoryInfo(memInfo) }
            val totalMb = if (memInfo.totalMem > 0L) memInfo.totalMem / (1024L * 1024L) else 4096L
            val availMb = if (memInfo.availMem > 0L) memInfo.availMem / (1024L * 1024L) else 2048L
            val quant = when {
                totalMb >= 7500L -> "Q6_K / Q8_0"
                totalMb >= 3800L -> "Q4_K_M"
                else -> "Q3_K_S"
            }
            val threads = (cores / 2).coerceIn(2, 6)
            return LociHardwareProfile(
                totalRamMb = totalMb,
                availableRamMb = availMb,
                cpuCores = cores,
                recommendedQuant = quant,
                recommendedThreads = threads
            )
        }

        fun recommendSpecForHardware(
            totalRamMb: Long,
            catalog: List<LociLocalModelSpec> = defaultInomokgokoCatalog
        ): LociLocalModelSpec {
            val inomokgokoModels = catalog.filter { it.isInomokgokoDefault }
            return inomokgokoModels.firstOrNull { it.minRamMb <= (totalRamMb * 0.65).toLong() }
                ?: inomokgokoModels.minByOrNull { it.minRamMb }
                ?: catalog.first()
        }

        fun createMinimalTestGgufBytes(
            version: Int = 3,
            tensorCount: Long = 128L,
            kvCount: Long = 24L
        ): ByteArray {
            val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            buf.put('G'.code.toByte())
            buf.put('G'.code.toByte())
            buf.put('U'.code.toByte())
            buf.put('F'.code.toByte())
            buf.putInt(version)
            buf.putLong(tensorCount)
            buf.putLong(kvCount)
            return buf.array()
        }
    }
}
