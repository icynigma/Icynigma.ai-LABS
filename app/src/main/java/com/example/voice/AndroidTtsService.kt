package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

private const val TAG = "AndroidTtsService"

data class TtsVoiceOption(
    val name: String,
    val label: String,
    val localeTag: String,
    val isNetwork: Boolean = false
)

data class TtsPlaybackState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeMessageId: Long? = null,
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val volume: Float = 1.0f,
    val availableVoices: List<TtsVoiceOption> = emptyList(),
    val selectedVoiceName: String = "",
    val statusLabel: String = "Initializing Android TTS...",
    val error: String? = null
)

/**
 * Dedicated Android TextToSpeech service handling markdown sanitization,
 * chunked queueing (safe for responses exceeding getMaxSpeechInputLength),
 * speech rate/pitch control, and utterance lifecycle state.
 */
class AndroidTtsService(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var lastUtteranceId: String? = null
    private var pendingUtterances: Int = 0
    private var streamCompleted: Boolean = true
    private var onPlaybackStarted: (() -> Unit)? = null
    private var onPlaybackCompleted: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            scope.launch {
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    val langResult = engine?.setLanguage(Locale.US)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine?.language = Locale.getDefault()
                    }
                    engine?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    engine?.setSpeechRate(_state.value.speechRate)
                    engine?.setPitch(_state.value.pitch)
                    val voiceOptions = buildVoiceOptions(engine)
                    val desiredVoice = _state.value.selectedVoiceName
                    if (desiredVoice.isNotBlank()) {
                        applyVoiceInternal(engine, desiredVoice)
                    }
                    attachProgressListener(engine)
                    _state.update {
                        it.copy(
                            isReady = true,
                            availableVoices = voiceOptions,
                            statusLabel = "Android TextToSpeech Ready",
                            error = null
                        )
                    }
                } else {
                    Log.e(TAG, "TextToSpeech init failed with status $status")
                    _state.update {
                        it.copy(
                            isReady = false,
                            statusLabel = "Android TTS Unavailable",
                            error = "TextToSpeech engine unavailable on this device (code $status)."
                        )
                    }
                }
            }
        }
    }

    private fun attachProgressListener(engine: TextToSpeech?) {
        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                scope.launch {
                    _state.update { it.copy(isSpeaking = true, error = null) }
                    onPlaybackStarted?.invoke()
                }
            }

            override fun onDone(utteranceId: String?) {
                scope.launch {
                    pendingUtterances = (pendingUtterances - 1).coerceAtLeast(0)
                    val finishedAll = streamCompleted &&
                        (pendingUtterances == 0 || utteranceId == lastUtteranceId)
                    if (finishedAll) {
                        pendingUtterances = 0
                        _state.update { it.copy(isSpeaking = false, activeMessageId = null) }
                        onPlaybackCompleted?.invoke()
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                scope.launch {
                    pendingUtterances = (pendingUtterances - 1).coerceAtLeast(0)
                    _state.update {
                        it.copy(
                            isSpeaking = false,
                            activeMessageId = null,
                            error = "TTS playback error occurred."
                        )
                    }
                    if (streamCompleted && pendingUtterances == 0) {
                        onPlaybackCompleted?.invoke()
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                scope.launch {
                    pendingUtterances = (pendingUtterances - 1).coerceAtLeast(0)
                    _state.update {
                        it.copy(
                            isSpeaking = false,
                            activeMessageId = null,
                            error = "TTS playback error (code $errorCode)."
                        )
                    }
                    if (streamCompleted && pendingUtterances == 0) {
                        onPlaybackCompleted?.invoke()
                    }
                }
            }
        })
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.0f)
        tts?.setSpeechRate(clamped)
        _state.update { it.copy(speechRate = clamped) }
    }

    fun setVolume(volume: Float) {
        val clamped = if (volume.isNaN()) 1.0f else volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
    }

    fun setPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.7f, 1.4f)
        tts?.setPitch(clamped)
        _state.update { it.copy(pitch = clamped) }
    }

    fun setVoice(voiceName: String) {
        val cleanName = voiceName.trim().take(128)
        _state.update { it.copy(selectedVoiceName = cleanName) }
        val engine = tts
        if (_state.value.isReady && engine != null) {
            applyVoiceInternal(engine, cleanName)
        }
    }

    private fun applyVoiceInternal(engine: TextToSpeech?, voiceName: String) {
        if (engine == null) return
        if (voiceName.isBlank()) {
            val langRes = engine.setLanguage(Locale.US)
            if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = Locale.getDefault()
            }
            return
        }
        val matched = runCatching {
            engine.voices?.firstOrNull { it.name == voiceName }
        }.getOrNull()
        if (matched != null) {
            runCatching { engine.voice = matched }
        }
    }

    private fun buildVoiceOptions(engine: TextToSpeech?): List<TtsVoiceOption> {
        val voices = runCatching { engine?.voices }.getOrNull().orEmpty()
        if (voices.isEmpty()) return emptyList()
        val deviceLang = Locale.getDefault().language
        return voices
            .asSequence()
            .filter { voice ->
                voice.name.isNotBlank() &&
                    (voice.locale.language == "en" || voice.locale.language == deviceLang)
            }
            .distinctBy { it.name }
            .sortedWith(
                compareBy<android.speech.tts.Voice>(
                    { it.locale.language != deviceLang },
                    { it.locale.toLanguageTag() != "en-US" },
                    { it.isNetworkConnectionRequired },
                    { it.name }
                )
            )
            .take(40)
            .map { voice ->
                val shortCode = voice.name
                    .substringAfterLast('-')
                    .substringAfterLast('#')
                    .take(16)
                    .ifBlank { voice.name.take(16) }
                val modeTag = if (voice.isNetworkConnectionRequired) "Network" else "Local"
                TtsVoiceOption(
                    name = voice.name,
                    label = "${voice.locale.toLanguageTag()} • $modeTag ($shortCode)",
                    localeTag = voice.locale.toLanguageTag(),
                    isNetwork = voice.isNetworkConnectionRequired
                )
            }
            .toList()
    }

    fun speak(
        rawText: String,
        messageId: Long? = null,
        onStarted: (() -> Unit)? = null,
        onCompleted: (() -> Unit)? = null
    ): Boolean {
        val engine = tts
        if (!_state.value.isReady || engine == null) {
            _state.update {
                it.copy(error = "Android TextToSpeech engine is not ready yet.")
            }
            return false
        }

        val cleanText = sanitizeForSpeech(rawText)
        if (cleanText.isBlank()) {
            return false
        }

        stop()
        streamCompleted = true
        onPlaybackStarted = onStarted
        onPlaybackCompleted = onCompleted

        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceIn(500, 3_600)
        val chunks = splitIntoSpeechChunks(cleanText, maxLen)
        val batchParams = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, _state.value.volume.coerceIn(0f, 1f))
        }.apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, _state.value.volume.coerceIn(0f, 1f))
        }

        _state.update {
            it.copy(
                isSpeaking = true,
                activeMessageId = messageId,
                error = null
            )
        }

        pendingUtterances = chunks.size
        chunks.forEachIndexed { index, chunk ->
            val utteranceId = UUID.randomUUID().toString()
            if (index == chunks.lastIndex) {
                lastUtteranceId = utteranceId
            }
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunk, mode, batchParams, utteranceId)
        }
        return true
    }

    /**
     * Streams a single sentence chunk into Android TTS without flushing earlier
     * sentences in the same full-duplex turn, minimizing first-word voice latency.
     */
    fun speakIncrementalChunk(
        rawChunk: String,
        isFirstChunk: Boolean,
        messageId: Long? = null,
        onStarted: (() -> Unit)? = null,
        onBatchCompleted: (() -> Unit)? = null
    ): Boolean {
        val engine = tts
        if (!_state.value.isReady || engine == null) return false

        val cleanChunk = sanitizeForSpeech(rawChunk)
        if (cleanChunk.isBlank()) return false

        if (isFirstChunk) {
            stop()
            streamCompleted = false
            pendingUtterances = 0
        }
        onPlaybackStarted = onStarted
        onPlaybackCompleted = onBatchCompleted

        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceIn(400, 2_400)
        val subChunks = splitIntoSpeechChunks(cleanChunk, maxLen)
        val batchParams = Bundle()

        _state.update {
            it.copy(
                isSpeaking = true,
                activeMessageId = messageId,
                error = null
            )
        }

        subChunks.forEachIndexed { idx, part ->
            val utteranceId = UUID.randomUUID().toString()
            lastUtteranceId = utteranceId
            pendingUtterances += 1
            val mode = if (isFirstChunk && idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(part, mode, batchParams, utteranceId)
        }
        return true
    }

    fun markIncrementalStreamEnded(): Boolean {
        streamCompleted = true
        if (pendingUtterances <= 0) {
            _state.update { it.copy(isSpeaking = false, activeMessageId = null) }
            onPlaybackCompleted?.invoke()
            return true
        }
        return false
    }

    fun stop() {
        lastUtteranceId = null
        pendingUtterances = 0
        streamCompleted = true
        runCatching { tts?.stop() }
        _state.update { it.copy(isSpeaking = false, activeMessageId = null) }
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }

    companion object {
        internal fun sanitizeForSpeech(raw: String): String {
            return raw
                .replace(Regex("```[\\s\\S]*?```"), " Code snippet omitted. ")
                .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
                .replace(Regex("https?://\\S+"), "link")
                .replace(Regex("[*_`#>]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        internal fun splitIntoSpeechChunks(text: String, maxChunkSize: Int): List<String> {
            if (text.length <= maxChunkSize) return listOf(text)
            val chunks = mutableListOf<String>()
            var start = 0
            while (start < text.length) {
                val end = (start + maxChunkSize).coerceAtMost(text.length)
                if (end == text.length) {
                    chunks.add(text.substring(start, end).trim())
                    break
                }
                val splitAt = text.lastIndexOf('.', end - 1)
                    .takeIf { it > start + maxChunkSize / 2 }
                    ?: text.lastIndexOf(' ', end - 1).takeIf { it > start }
                    ?: end
                chunks.add(text.substring(start, splitAt).trim())
                start = splitAt + if (splitAt < text.length && text[splitAt] == ' ') 1 else 0
            }
            return chunks.filter { it.isNotBlank() }
        }
    }
}
