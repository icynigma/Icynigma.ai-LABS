package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.domain.DuplexExpression
import com.example.domain.DuplexTelemetry
import com.example.domain.HybridAiRouter
import com.example.domain.NigmaLiveState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "VoiceAndTtsEngine"

class VoiceAndTtsEngine(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    val androidTtsService = AndroidTtsService(context)

    private val _liveState = MutableStateFlow(NigmaLiveState.IDLE)
    val liveState: StateFlow<NigmaLiveState> = _liveState.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _ttsBackendLabel = MutableStateFlow("Android Neural TTS")
    val ttsBackendLabel: StateFlow<String> = _ttsBackendLabel.asStateFlow()

    private val _duplexTelemetry = MutableStateFlow(DuplexTelemetry())
    val duplexTelemetry: StateFlow<DuplexTelemetry> = _duplexTelemetry.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaPlayer: MediaPlayer? = null
    private var speakingPulseJob: Job? = null
    private var vadBargeInJob: Job? = null
    private var relistenJob: Job? = null

    private var duplexTurnCallback: ((String) -> Unit)? = null
    private var duplexInterruptCallback: (() -> Unit)? = null
    private var turnEndedAtMs: Long = 0L
    private var responseMessageId: Long? = null
    private var streamedAnySentenceInTurn: Boolean = false
    private val streamingSentenceBuffer = StringBuilder()
    private var recognitionSessionId: Long = 0L
    private var lastPartialTranscript: String = ""

    fun reportVoiceError(message: String) {
        _voiceError.value = message
        _liveState.value = NigmaLiveState.IDLE
        _rmsLevel.value = 0f
    }

    fun setThinkingState() {
        stopSpeakingPulse()
        stopVadBargeInMonitor()
        _liveState.value = NigmaLiveState.THINKING
        _rmsLevel.value = 0.25f
        _duplexTelemetry.update {
            it.copy(
                expression = DuplexExpression.THINKING_GLANCE,
                backchannelCue = "Processing turn..."
            )
        }
    }

    fun setIdleState() {
        stopSpeakingPulse()
        stopVadBargeInMonitor()
        _liveState.value = NigmaLiveState.IDLE
        _rmsLevel.value = 0f
        _duplexTelemetry.update {
            it.copy(
                expression = DuplexExpression.NEUTRAL,
                backchannelCue = if (it.isDuplexSessionActive) {
                    "Duplex Ready"
                } else {
                    "Standby • Tap Call for Full-Duplex"
                }
            )
        }
    }

    fun startListening(onFinalTranscript: (String) -> Unit) {
        _duplexTelemetry.update { it.copy(isDuplexSessionActive = false) }
        duplexTurnCallback = null
        duplexInterruptCallback = null
        beginRecognitionInternal(onFinalTranscript)
    }

    fun startDuplexSession(
        onUserTurnComplete: (String) -> Unit,
        onBargeInInterrupt: () -> Unit
    ) {
        relistenJob?.cancel()
        duplexTurnCallback = onUserTurnComplete
        duplexInterruptCallback = onBargeInInterrupt
        _voiceError.value = null
        _duplexTelemetry.update {
            it.copy(
                isDuplexSessionActive = true,
                expression = DuplexExpression.ATTENTIVE_NOD,
                backchannelCue = "Full-Duplex Live • Listening",
                firstAudioLatencyMs = null
            )
        }
        beginRecognitionInternal(onUserTurnComplete)
    }

    fun stopDuplexSession() {
        relistenJob?.cancel()
        duplexTurnCallback = null
        duplexInterruptCallback = null
        streamingSentenceBuffer.clear()
        _duplexTelemetry.update {
            it.copy(
                isDuplexSessionActive = false,
                expression = DuplexExpression.NEUTRAL,
                backchannelCue = "Call ended"
            )
        }
        stopListening()
        stopSpeaking()
        setIdleState()
    }

    fun setHandsFreeBargeIn(enabled: Boolean) {
        _duplexTelemetry.update { it.copy(isHandsFreeBargeInEnabled = enabled) }
        if (!enabled) {
            stopVadBargeInMonitor()
        } else if (_duplexTelemetry.value.isDuplexSessionActive && _liveState.value == NigmaLiveState.SPEAKING) {
            startVadBargeInMonitor()
        }
    }

    fun updateCameraTelemetry(enabled: Boolean, luma: Int = 0) {
        _duplexTelemetry.update {
            it.copy(
                isCameraEnabled = enabled,
                cameraLuma = if (enabled) luma else 0
            )
        }
    }

    /**
     * Immediate full-duplex barge-in: cuts off AI speech & active generation
     * and opens the microphone right away so the user can speak mid-sentence.
     */
    fun bargeInNow() {
        if (!_duplexTelemetry.value.isDuplexSessionActive) return
        relistenJob?.cancel()
        stopVadBargeInMonitor()
        stopSpeaking()
        streamingSentenceBuffer.clear()
        duplexInterruptCallback?.invoke()
        _duplexTelemetry.update {
            it.copy(
                expression = DuplexExpression.CURIOUS_BROW,
                backchannelCue = "Cut in • Listening to you"
            )
        }
        val callback = duplexTurnCallback ?: return
        beginRecognitionInternal(callback)
    }

    fun beginDuplexAssistantResponse(messageId: Long?) {
        turnEndedAtMs = System.currentTimeMillis()
        responseMessageId = messageId
        streamedAnySentenceInTurn = false
        streamingSentenceBuffer.clear()
        setThinkingState()
    }

    fun pushDuplexToken(delta: String, autoSpeakEnabled: Boolean) {
        if (!_duplexTelemetry.value.isDuplexSessionActive || !autoSpeakEnabled) return
        streamingSentenceBuffer.append(delta)
        val extracted = extractReadySentence(streamingSentenceBuffer) ?: return
        streamingSentenceBuffer.delete(0, extracted.consumedLength)
        enqueueDuplexSentence(extracted.sentence)
    }

    fun finishDuplexResponse(fallbackFullText: String, autoSpeakEnabled: Boolean) {
        if (!_duplexTelemetry.value.isDuplexSessionActive) return
        if (!autoSpeakEnabled) {
            scheduleDuplexRelisten()
            return
        }
        val remainder = streamingSentenceBuffer.toString().trim()
        streamingSentenceBuffer.clear()
        if (remainder.isNotBlank()) {
            enqueueDuplexSentence(remainder)
        } else if (!streamedAnySentenceInTurn && fallbackFullText.isNotBlank()) {
            enqueueDuplexSentence(fallbackFullText)
        }

        if (streamedAnySentenceInTurn) {
            val alreadyDone = androidTtsService.markIncrementalStreamEnded()
            if (alreadyDone) {
                scheduleDuplexRelisten()
            }
        } else {
            scheduleDuplexRelisten()
        }
    }

    private fun enqueueDuplexSentence(sentence: String) {
        val isFirst = !streamedAnySentenceInTurn
        if (isFirst) {
            val latency = (System.currentTimeMillis() - turnEndedAtMs).coerceAtLeast(12L)
            _duplexTelemetry.update {
                it.copy(
                    firstAudioLatencyMs = latency,
                    expression = DuplexExpression.SPEAKING_CADENCE,
                    backchannelCue = "Speaking • ${latency}ms latency"
                )
            }
        }
        val queued = androidTtsService.speakIncrementalChunk(
            rawChunk = sentence,
            isFirstChunk = isFirst,
            messageId = responseMessageId,
            onStarted = {
                _ttsBackendLabel.value = "Full-Duplex Streaming TTS"
                _liveState.value = NigmaLiveState.SPEAKING
                _duplexTelemetry.update {
                    it.copy(
                        expression = DuplexExpression.SPEAKING_CADENCE,
                        backchannelCue = "Speaking • Tap or speak to cut in"
                    )
                }
                startSpeakingPulse()
                if (_duplexTelemetry.value.isDuplexSessionActive &&
                    _duplexTelemetry.value.isHandsFreeBargeInEnabled
                ) {
                    startVadBargeInMonitor()
                }
            },
            onBatchCompleted = {
                stopSpeakingPulse()
                stopVadBargeInMonitor()
                if (_duplexTelemetry.value.isDuplexSessionActive) {
                    scheduleDuplexRelisten()
                } else if (_liveState.value == NigmaLiveState.SPEAKING) {
                    _liveState.value = NigmaLiveState.IDLE
                }
            }
        )
        if (queued) {
            streamedAnySentenceInTurn = true
        }
    }

    private fun scheduleDuplexRelisten() {
        val callback = duplexTurnCallback ?: return
        if (!_duplexTelemetry.value.isDuplexSessionActive) return
        relistenJob?.cancel()
        relistenJob = scope.launch {
            delay(220L)
            if (isActive && _duplexTelemetry.value.isDuplexSessionActive) {
                _duplexTelemetry.update {
                    it.copy(
                        expression = DuplexExpression.ATTENTIVE_NOD,
                        backchannelCue = "Listening • Your turn"
                    )
                }
                beginRecognitionInternal(callback)
            }
        }
    }

    private fun createBestSpeechRecognizer(): SpeechRecognizer? {
        val standardAvailable = runCatching {
            SpeechRecognizer.isRecognitionAvailable(context)
        }.getOrDefault(false)
        if (standardAvailable) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }
                .getOrNull()
                ?.let { return it }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val onDeviceAvailable = runCatching {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            }.getOrDefault(false)
            if (onDeviceAvailable) {
                runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }
                    .getOrNull()
                    ?.let { return it }
            }
        }
        return null
    }

    private fun destroySpeechRecognizerSafely() {
        val current = speechRecognizer ?: return
        speechRecognizer = null
        runCatching { current.cancel() }
        runCatching { current.destroy() }
    }

    private fun beginRecognitionInternal(onFinalTranscript: (String) -> Unit) {
        stopSpeaking()
        stopVadBargeInMonitor()
        _voiceError.value = null
        _partialTranscript.value = ""
        lastPartialTranscript = ""

        val hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPermission) {
            _voiceError.value = "Microphone permission is required for voice input."
            _liveState.value = NigmaLiveState.IDLE
            _duplexTelemetry.update {
                it.copy(
                    isDuplexSessionActive = false,
                    expression = DuplexExpression.NEUTRAL,
                    backchannelCue = "Microphone permission required"
                )
            }
            return
        }

        val sessionId = ++recognitionSessionId
        destroySpeechRecognizerSafely()

        val recognizer = createBestSpeechRecognizer()
        if (recognizer == null) {
            _voiceError.value = "Speech recognition service is not available on this device. Install or enable Google Speech Services."
            _liveState.value = NigmaLiveState.IDLE
            _duplexTelemetry.update {
                it.copy(
                    isDuplexSessionActive = false,
                    expression = DuplexExpression.NEUTRAL,
                    backchannelCue = "Speech recognition unavailable"
                )
            }
            return
        }

        speechRecognizer = recognizer.apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionId != recognitionSessionId) return
                    _liveState.value = NigmaLiveState.LISTENING
                    if (_duplexTelemetry.value.isDuplexSessionActive) {
                        _duplexTelemetry.update {
                            it.copy(
                                expression = DuplexExpression.ATTENTIVE_NOD,
                                backchannelCue = "Eye contact • Listening"
                            )
                        }
                    }
                }

                override fun onBeginningOfSpeech() {
                    if (sessionId != recognitionSessionId) return
                    _liveState.value = NigmaLiveState.LISTENING
                    if (_duplexTelemetry.value.isDuplexSessionActive) {
                        _duplexTelemetry.update {
                            it.copy(
                                expression = DuplexExpression.ATTENTIVE_NOD,
                                backchannelCue = "Nodding • Following..."
                            )
                        }
                    }
                }

                override fun onRmsChanged(rmsdB: Float) {
                    if (sessionId != recognitionSessionId) return
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                    _rmsLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    if (sessionId != recognitionSessionId) return
                    _rmsLevel.value = 0.15f
                }

                override fun onError(error: Int) {
                    if (sessionId != recognitionSessionId) return
                    val isDuplex = _duplexTelemetry.value.isDuplexSessionActive

                    // Recover spoken words if the engine delivered partial text before timing out/no-match
                    val recovered = lastPartialTranscript.trim()
                    if (recovered.isNotEmpty() &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                    ) {
                        lastPartialTranscript = ""
                        _partialTranscript.value = recovered
                        _rmsLevel.value = 0f
                        if (isDuplex) {
                            _duplexTelemetry.update {
                                it.copy(
                                    turnCount = it.turnCount + 1,
                                    expression = DuplexExpression.THINKING_GLANCE,
                                    backchannelCue = "Responding..."
                                )
                            }
                        }
                        onFinalTranscript(recovered)
                        return
                    }

                    if (isDuplex && (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                    ) {
                        // In full-duplex call mode, keep the call alive seamlessly without throwing an error
                        _rmsLevel.value = 0f
                        _duplexTelemetry.update {
                            it.copy(
                                expression = DuplexExpression.NEUTRAL,
                                backchannelCue = "Listening quietly..."
                            )
                        }
                        scheduleDuplexRelisten()
                        return
                    }

                    val msg = humanReadableSpeechError(error)
                    _voiceError.value = msg
                    _liveState.value = NigmaLiveState.IDLE
                    _rmsLevel.value = 0f
                    if (isDuplex) {
                        _duplexTelemetry.update {
                            it.copy(
                                isDuplexSessionActive = false,
                                expression = DuplexExpression.NEUTRAL,
                                backchannelCue = msg
                            )
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (sessionId != recognitionSessionId) return
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = list?.firstOrNull().orEmpty().trim().ifBlank {
                        lastPartialTranscript.trim()
                    }
                    lastPartialTranscript = ""
                    _partialTranscript.value = text
                    _rmsLevel.value = 0f
                    if (text.isNotEmpty()) {
                        if (_duplexTelemetry.value.isDuplexSessionActive) {
                            _duplexTelemetry.update {
                                it.copy(
                                    turnCount = it.turnCount + 1,
                                    expression = DuplexExpression.THINKING_GLANCE,
                                    backchannelCue = "Responding..."
                                )
                            }
                        }
                        onFinalTranscript(text)
                    } else if (_duplexTelemetry.value.isDuplexSessionActive) {
                        scheduleDuplexRelisten()
                    } else {
                        _voiceError.value = "No speech detected. Tap the mic to try again."
                        _liveState.value = NigmaLiveState.IDLE
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionId != recognitionSessionId) return
                    val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = list?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) {
                        lastPartialTranscript = text
                        _partialTranscript.value = text
                        if (_duplexTelemetry.value.isDuplexSessionActive) {
                            val (expr, cue) = inferListeningBackchannel(text, _rmsLevel.value)
                            _duplexTelemetry.update {
                                it.copy(expression = expr, backchannelCue = cue)
                            }
                        }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val languageTag = Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        }
        _liveState.value = NigmaLiveState.LISTENING
        runCatching {
            speechRecognizer?.startListening(intent)
        }.onFailure { err ->
            Log.e(TAG, "Failed to start speech recognizer", err)
            destroySpeechRecognizerSafely()
            _voiceError.value = "Unable to start microphone input (${err.message ?: "service error"})."
            _liveState.value = NigmaLiveState.IDLE
            _rmsLevel.value = 0f
            if (_duplexTelemetry.value.isDuplexSessionActive) {
                _duplexTelemetry.update {
                    it.copy(
                        isDuplexSessionActive = false,
                        expression = DuplexExpression.NEUTRAL,
                        backchannelCue = "Microphone unavailable"
                    )
                }
            }
        }
    }

    fun stopListening() {
        relistenJob?.cancel()
        recognitionSessionId++
        val activePartial = lastPartialTranscript.trim()
        lastPartialTranscript = ""
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.cancel() }
        if (activePartial.isNotEmpty() && _partialTranscript.value.isBlank()) {
            _partialTranscript.value = activePartial
        }
        if (_liveState.value == NigmaLiveState.LISTENING) {
            _liveState.value = NigmaLiveState.IDLE
        }
        _rmsLevel.value = 0f
    }

    fun speakMessageWithAndroidTts(text: String, messageId: Long? = null) {
        stopMediaPlayerOnly()
        _ttsBackendLabel.value = "Android TextToSpeech"
        val started = androidTtsService.speak(
            rawText = text,
            messageId = messageId,
            onStarted = {
                _liveState.value = NigmaLiveState.SPEAKING
                startSpeakingPulse()
            },
            onCompleted = {
                stopSpeakingPulse()
                if (_liveState.value == NigmaLiveState.SPEAKING) {
                    _liveState.value = NigmaLiveState.IDLE
                }
            }
        )
        if (!started) {
            _voiceError.value = androidTtsService.state.value.error
            setIdleState()
        }
    }

    fun speak(
        text: String,
        elevenLabsApiKey: String,
        elevenLabsVoiceId: String,
        messageId: Long? = null
    ) {
        if (text.isBlank()) {
            setIdleState()
            return
        }

        stopSpeaking()

        if (elevenLabsApiKey.isNotBlank() && HybridAiRouter.isInternetAvailable(context)) {
            scope.launch {
                val played = tryElevenLabsTts(text.take(1_200), elevenLabsApiKey, elevenLabsVoiceId)
                if (!played) {
                    speakMessageWithAndroidTts(text, messageId)
                }
            }
        } else {
            speakMessageWithAndroidTts(text, messageId)
        }
    }

    private suspend fun tryElevenLabsTts(
        text: String,
        apiKey: String,
        voiceId: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("text", text)
                .put("model_id", "eleven_flash_v2_5")
                .toString()

            val request = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                .header("xi-api-key", apiKey)
                .header("Accept", "audio/mpeg")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            val audioFile = File(context.cacheDir, "nigma_elevenlabs_tts.mp3")
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "ElevenLabs HTTP ${resp.code}, falling back to Android TTS")
                    return@withContext false
                }
                val bytes = resp.body?.bytes() ?: return@withContext false
                audioFile.writeBytes(bytes)
            }

            withContext(Dispatchers.Main.immediate) {
                _ttsBackendLabel.value = "ElevenLabs Neural Voice"
                _liveState.value = NigmaLiveState.SPEAKING
                startSpeakingPulse()
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(audioFile.absolutePath)
                    setOnCompletionListener {
                        stopSpeakingPulse()
                        if (_duplexTelemetry.value.isDuplexSessionActive) {
                            scheduleDuplexRelisten()
                        } else {
                            _liveState.value = NigmaLiveState.IDLE
                        }
                    }
                    setOnErrorListener { _, _, _ ->
                        stopSpeakingPulse()
                        _liveState.value = NigmaLiveState.IDLE
                        true
                    }
                    prepare()
                    start()
                }
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "ElevenLabs failed: ${e.message}")
            false
        }
    }

    private fun startVadBargeInMonitor() {
        if (vadBargeInJob != null) return
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        vadBargeInJob = scope.launch(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            var aec: AcousticEchoCanceler? = null
            try {
                val sampleRate = 16_000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    return@launch
                }
                if (AcousticEchoCanceler.isAvailable()) {
                    aec = runCatching {
                        AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                            enabled = true
                        }
                    }.getOrNull()
                }

                recorder.startRecording()
                // Grace period so initial TTS speaker onset does not self-trigger barge-in
                delay(520L)

                val buffer = ShortArray(640) // 40ms @ 16kHz
                var hotFrames = 0
                while (isActive && _liveState.value == NigmaLiveState.SPEAKING &&
                    _duplexTelemetry.value.isDuplexSessionActive &&
                    _duplexTelemetry.value.isHandsFreeBargeInEnabled
                ) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val norm = buffer[i] / 32768.0
                            sumSq += norm * norm
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        if (rms > 0.18f) {
                            hotFrames++
                            if (hotFrames >= 4) {
                                withContext(Dispatchers.Main.immediate) {
                                    bargeInNow()
                                }
                                break
                            }
                        } else {
                            hotFrames = (hotFrames - 1).coerceAtLeast(0)
                        }
                    }
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "VAD barge-in mic permission missing: ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "VAD barge-in monitor unavailable: ${e.message}")
            } finally {
                runCatching { aec?.release() }
                runCatching {
                    if (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                    recorder?.release()
                }
                vadBargeInJob = null
            }
        }
    }

    private fun stopVadBargeInMonitor() {
        vadBargeInJob?.cancel()
        vadBargeInJob = null
    }

    private fun stopMediaPlayerOnly() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
    }

    fun stopSpeaking() {
        stopVadBargeInMonitor()
        androidTtsService.stop()
        stopMediaPlayerOnly()
        stopSpeakingPulse()
        if (_liveState.value == NigmaLiveState.SPEAKING) {
            _liveState.value = NigmaLiveState.IDLE
        }
    }

    private fun startSpeakingPulse() {
        speakingPulseJob?.cancel()
        speakingPulseJob = scope.launch {
            var phase = 0f
            while (isActive && _liveState.value == NigmaLiveState.SPEAKING) {
                val pulse = 0.35f + 0.45f * kotlin.math.abs(sin(phase.toDouble())).toFloat()
                _rmsLevel.value = pulse
                phase += 0.48f
                delay(65L)
            }
            _rmsLevel.value = 0f
        }
    }

    private fun stopSpeakingPulse() {
        speakingPulseJob?.cancel()
        speakingPulseJob = null
        _rmsLevel.value = 0f
    }

    fun release() {
        stopDuplexSession()
        destroySpeechRecognizerSafely()
        androidTtsService.shutdown()
    }

    data class ExtractedSentence(
        val sentence: String,
        val consumedLength: Int
    )

    companion object {
        internal fun extractReadySentence(buffer: CharSequence): ExtractedSentence? {
            if (buffer.length < 18) return null
            val str = buffer.toString()
            for (i in 15 until str.length) {
                val ch = str[i]
                val nextIsBoundary = i + 1 < str.length && str[i + 1].isWhitespace()
                if ((ch == '.' || ch == '!' || ch == '?') && nextIsBoundary) {
                    val candidate = str.substring(0, i + 1).trim()
                    if (candidate.isNotBlank()) {
                        return ExtractedSentence(candidate, i + 2)
                    }
                } else if (ch == '\n' && i >= 18) {
                    val candidate = str.substring(0, i).trim()
                    if (candidate.isNotBlank()) {
                        return ExtractedSentence(candidate, i + 1)
                    }
                }
            }
            return null
        }

        internal fun inferListeningBackchannel(
            partialText: String,
            rmsLevel: Float
        ): Pair<DuplexExpression, String> {
            val trimmed = partialText.trim()
            val lower = trimmed.lowercase(Locale.US)
            val wordCount = if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
            return when {
                trimmed.endsWith("?") ||
                    lower.startsWith("why ") ||
                    lower.startsWith("how ") ||
                    lower.startsWith("what ") ->
                    DuplexExpression.CURIOUS_BROW to "Curious • Following question"
                wordCount >= 8 && rmsLevel > 0.25f ->
                    DuplexExpression.BACKCHANNEL_MHM to "Mhm • Keep going"
                wordCount >= 3 ->
                    DuplexExpression.ATTENTIVE_NOD to "Nodding • Listening"
                else ->
                    DuplexExpression.NEUTRAL to "Attentive • Listening"
            }
        }

        internal fun humanReadableSpeechError(errorCode: Int): String = when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Check that no other app is using the mic."
            SpeechRecognizer.ERROR_CLIENT -> "Speech recognizer interrupted. Tap the mic to try again."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required. Allow it in App Settings."
            SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition. Check your connection."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition timed out. Try speaking again."
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the mic and speak clearly."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment and tap the mic again."
            SpeechRecognizer.ERROR_SERVER -> "Speech recognition server error. Try again shortly."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch any speech. Tap the mic to speak."
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "Too many speech requests. Wait a moment and retry."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Selected speech language isn't available on this device."
            else -> "Speech input stopped (code $errorCode). Tap the mic to retry."
        }
    }
}
