package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.IcynigmaDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "icynigma_prefs")

data class AppPreferences(
    val ollamaAutoConnect: Boolean = false,
    val ollamaBaseUrl: String = "",
    val selectedModelId: String = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL,
    val fallbackOllamaModel: String = IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL,
    val preferredCloudModel: String = IcynigmaDefaults.DEFAULT_GEMINI_MODEL,
    val geminiFallbackEnabled: Boolean = true,
    val webSearchEnabled: Boolean = true,
    val voiceAutoSpeak: Boolean = true,
    val chatAutoSpeak: Boolean = false,
    val soundEffectsEnabled: Boolean = true,
    val sfxMasterVolume: Float = 0.75f,
    val sfxSendMessageEnabled: Boolean = true,
    val sfxToolEventsEnabled: Boolean = true,
    val sfxRouteSwitchEnabled: Boolean = true,
    val liveSubtitlesEnabled: Boolean = false,
    val torRoutingEnabled: Boolean = false,
    val torSocksPort: Int = 9050,
    val tailscaleEnabled: Boolean = false,
    val tailscaleHost: String = "",
    val ttsSpeechRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val ttsVolume: Float = 1.0f,
    val ttsVoiceName: String = "",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = IcynigmaDefaults.DEFAULT_ELEVENLABS_VOICE,
    val openRouterApiKey: String = "",
    val groqApiKey: String = "",
    val activeUniversalProvider: String = "",
    val googleAiStudioApiKey: String = "",
    val openAiApiKey: String = "",
    val claudeApiKey: String = "",
    val openCodeApiKey: String = "",
    val mistralApiKey: String = "",
    val deepSeekApiKey: String = "",
    val huggingFaceApiKey: String = "",
    val customApiBaseUrl: String = "",
    val customApiKey: String = "",
    val customApiModel: String = "",
    val customFacePath: String = "",
    val customFaceTitle: String = "Icynigma.ai Default 3D",
    val customFaceSelfPrompt: String = "",
    val customFaceReflection: String = "",
    val themePresetId: String = "void_obsidian",
    val isDeveloperUnlocked: Boolean = false,
    // Auto-enabled when Hacker Mode is unlocked via the 5-tap title Easter egg; toggleable in Settings
    val hackerThemeEnabled: Boolean = false,
    // Tracks total user prompts sent so the idle prompt animation rotates to a fresh scene every 5th prompt
    val userPromptCount: Int = 0,
    val customCrewPersonasJson: String = "[]",
    val activeCustomPersonaId: String = "",
    val visualWorkflowsJson: String = "[]"
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val OLLAMA_AUTO_CONNECT = booleanPreferencesKey("ollama_auto_connect")
        val OLLAMA_BASE_URL = stringPreferencesKey("ollama_base_url")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
        val FALLBACK_OLLAMA_MODEL = stringPreferencesKey("fallback_ollama_model")
        val PREFERRED_CLOUD_MODEL = stringPreferencesKey("preferred_cloud_model")
        val GEMINI_FALLBACK_ENABLED = booleanPreferencesKey("gemini_fallback_enabled")
        val WEB_SEARCH_ENABLED = booleanPreferencesKey("web_search_enabled")
        val VOICE_AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")
        val CHAT_AUTO_SPEAK = booleanPreferencesKey("chat_auto_speak")
        val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
        val SFX_MASTER_VOLUME = floatPreferencesKey("sfx_master_volume")
        val SFX_SEND_MESSAGE_ENABLED = booleanPreferencesKey("sfx_send_message_enabled")
        val SFX_TOOL_EVENTS_ENABLED = booleanPreferencesKey("sfx_tool_events_enabled")
        val SFX_ROUTE_SWITCH_ENABLED = booleanPreferencesKey("sfx_route_switch_enabled")
        val LIVE_SUBTITLES_ENABLED = booleanPreferencesKey("live_subtitles_enabled")
        val TOR_ROUTING_ENABLED = booleanPreferencesKey("tor_routing_enabled")
        val TOR_SOCKS_PORT = intPreferencesKey("tor_socks_port")
        val TAILSCALE_ENABLED = booleanPreferencesKey("tailscale_enabled")
        val TAILSCALE_HOST = stringPreferencesKey("tailscale_host")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val TTS_VOLUME = floatPreferencesKey("tts_volume")
        val TTS_VOICE_NAME = stringPreferencesKey("tts_voice_name")
        val ELEVENLABS_API_KEY = stringPreferencesKey("elevenlabs_api_key")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        val GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        val ACTIVE_UNIVERSAL_PROVIDER = stringPreferencesKey("active_universal_provider")
        val GOOGLE_AI_STUDIO_API_KEY = stringPreferencesKey("google_ai_studio_api_key")
        val OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        val CLAUDE_API_KEY = stringPreferencesKey("claude_api_key")
        val OPENCODE_API_KEY = stringPreferencesKey("opencode_api_key")
        val MISTRAL_API_KEY = stringPreferencesKey("mistral_api_key")
        val DEEPSEEK_API_KEY = stringPreferencesKey("deepseek_api_key")
        val HUGGINGFACE_API_KEY = stringPreferencesKey("huggingface_api_key")
        val CUSTOM_API_BASE_URL = stringPreferencesKey("custom_api_base_url")
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val CUSTOM_API_MODEL = stringPreferencesKey("custom_api_model")
        val CUSTOM_FACE_PATH = stringPreferencesKey("custom_face_path")
        val CUSTOM_FACE_TITLE = stringPreferencesKey("custom_face_title")
        val CUSTOM_FACE_SELF_PROMPT = stringPreferencesKey("custom_face_self_prompt")
        val CUSTOM_FACE_REFLECTION = stringPreferencesKey("custom_face_reflection")
        val THEME_PRESET_ID = stringPreferencesKey("theme_preset_id")
        val IS_DEVELOPER_UNLOCKED = booleanPreferencesKey("is_developer_unlocked")
        val HACKER_THEME_ENABLED = booleanPreferencesKey("hacker_theme_enabled")
        val USER_PROMPT_COUNT = intPreferencesKey("user_prompt_count")
        val CUSTOM_CREW_PERSONAS_JSON = stringPreferencesKey("custom_crew_personas_json")
        val ACTIVE_CUSTOM_PERSONA_ID = stringPreferencesKey("active_custom_persona_id")
        val VISUAL_WORKFLOWS_JSON = stringPreferencesKey("visual_workflows_json")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            ollamaAutoConnect = prefs[Keys.OLLAMA_AUTO_CONNECT] ?: false,
            ollamaBaseUrl = prefs[Keys.OLLAMA_BASE_URL] ?: "",
            selectedModelId = prefs[Keys.SELECTED_MODEL_ID]?.ifBlank { IcynigmaDefaults.DEFAULT_PRIMARY_MODEL }
                ?: IcynigmaDefaults.DEFAULT_PRIMARY_MODEL,
            fallbackOllamaModel = prefs[Keys.FALLBACK_OLLAMA_MODEL]
                ?: IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL,
            preferredCloudModel = prefs[Keys.PREFERRED_CLOUD_MODEL]
                ?: IcynigmaDefaults.DEFAULT_GEMINI_MODEL,
            geminiFallbackEnabled = prefs[Keys.GEMINI_FALLBACK_ENABLED] ?: true,
            webSearchEnabled = prefs[Keys.WEB_SEARCH_ENABLED] ?: true,
            voiceAutoSpeak = prefs[Keys.VOICE_AUTO_SPEAK] ?: true,
            chatAutoSpeak = prefs[Keys.CHAT_AUTO_SPEAK] ?: false,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS_ENABLED] ?: true,
            sfxMasterVolume = (prefs[Keys.SFX_MASTER_VOLUME] ?: 0.75f).coerceIn(0f, 1f),
            sfxSendMessageEnabled = prefs[Keys.SFX_SEND_MESSAGE_ENABLED] ?: true,
            sfxToolEventsEnabled = prefs[Keys.SFX_TOOL_EVENTS_ENABLED] ?: true,
            sfxRouteSwitchEnabled = prefs[Keys.SFX_ROUTE_SWITCH_ENABLED] ?: true,
            liveSubtitlesEnabled = prefs[Keys.LIVE_SUBTITLES_ENABLED] ?: false,
            torRoutingEnabled = prefs[Keys.TOR_ROUTING_ENABLED] ?: false,
            torSocksPort = prefs[Keys.TOR_SOCKS_PORT] ?: 9050,
            tailscaleEnabled = prefs[Keys.TAILSCALE_ENABLED] ?: false,
            tailscaleHost = prefs[Keys.TAILSCALE_HOST] ?: "",
            ttsSpeechRate = prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.0f,
            ttsVolume = (prefs[Keys.TTS_VOLUME] ?: 1.0f).coerceIn(0f, 1f),
            ttsVoiceName = prefs[Keys.TTS_VOICE_NAME] ?: "",
            elevenLabsApiKey = prefs[Keys.ELEVENLABS_API_KEY] ?: "",
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID]
                ?: IcynigmaDefaults.DEFAULT_ELEVENLABS_VOICE,
            openRouterApiKey = prefs[Keys.OPENROUTER_API_KEY] ?: "",
            groqApiKey = prefs[Keys.GROQ_API_KEY] ?: "",
            activeUniversalProvider = prefs[Keys.ACTIVE_UNIVERSAL_PROVIDER] ?: "",
            googleAiStudioApiKey = prefs[Keys.GOOGLE_AI_STUDIO_API_KEY] ?: "",
            openAiApiKey = prefs[Keys.OPENAI_API_KEY] ?: "",
            claudeApiKey = prefs[Keys.CLAUDE_API_KEY] ?: "",
            openCodeApiKey = prefs[Keys.OPENCODE_API_KEY] ?: "",
            mistralApiKey = prefs[Keys.MISTRAL_API_KEY] ?: "",
            deepSeekApiKey = prefs[Keys.DEEPSEEK_API_KEY] ?: "",
            huggingFaceApiKey = prefs[Keys.HUGGINGFACE_API_KEY] ?: "",
            customApiBaseUrl = prefs[Keys.CUSTOM_API_BASE_URL] ?: "",
            customApiKey = prefs[Keys.CUSTOM_API_KEY] ?: "",
            customApiModel = prefs[Keys.CUSTOM_API_MODEL] ?: "",
            customFacePath = prefs[Keys.CUSTOM_FACE_PATH] ?: "",
            customFaceTitle = prefs[Keys.CUSTOM_FACE_TITLE] ?: "Icynigma.ai Default 3D",
            customFaceSelfPrompt = prefs[Keys.CUSTOM_FACE_SELF_PROMPT] ?: "",
            customFaceReflection = prefs[Keys.CUSTOM_FACE_REFLECTION] ?: "",
            themePresetId = prefs[Keys.THEME_PRESET_ID] ?: "void_obsidian",
            isDeveloperUnlocked = prefs[Keys.IS_DEVELOPER_UNLOCKED] ?: false,
            hackerThemeEnabled = prefs[Keys.HACKER_THEME_ENABLED] ?: false,
            userPromptCount = (prefs[Keys.USER_PROMPT_COUNT] ?: 0).coerceAtLeast(0),
            customCrewPersonasJson = prefs[Keys.CUSTOM_CREW_PERSONAS_JSON] ?: "[]",
            activeCustomPersonaId = prefs[Keys.ACTIVE_CUSTOM_PERSONA_ID] ?: "",
            visualWorkflowsJson = prefs[Keys.VISUAL_WORKFLOWS_JSON] ?: "[]"
        )
    }

    suspend fun setDeveloperUnlocked(unlocked: Boolean) {
        context.dataStore.edit {
            it[Keys.IS_DEVELOPER_UNLOCKED] = unlocked
            // Auto-enable the full Hacker green-on-black monospace UI on unlock; disable cleanly on lock
            it[Keys.HACKER_THEME_ENABLED] = unlocked
        }
    }

    suspend fun setHackerThemeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HACKER_THEME_ENABLED] = enabled }
    }

    suspend fun incrementUserPromptCount(): Int {
        var next = 1
        context.dataStore.edit { prefs ->
            next = (prefs[Keys.USER_PROMPT_COUNT] ?: 0) + 1
            prefs[Keys.USER_PROMPT_COUNT] = next
        }
        return next
    }

    suspend fun setOllamaAutoConnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OLLAMA_AUTO_CONNECT] = enabled }
    }

    suspend fun updateOllamaBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        context.dataStore.edit { it[Keys.OLLAMA_BASE_URL] = clean }
    }

    suspend fun updateSelectedModel(modelId: String) {
        context.dataStore.edit { it[Keys.SELECTED_MODEL_ID] = modelId.trim() }
    }

    suspend fun updatePreferredCloudModel(modelId: String) {
        context.dataStore.edit { it[Keys.PREFERRED_CLOUD_MODEL] = modelId.trim() }
    }

    suspend fun updateFallbackOllamaModel(modelId: String) {
        context.dataStore.edit { it[Keys.FALLBACK_OLLAMA_MODEL] = modelId.trim() }
    }

    suspend fun setGeminiFallbackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GEMINI_FALLBACK_ENABLED] = enabled }
    }

    suspend fun setWebSearchEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WEB_SEARCH_ENABLED] = enabled }
    }

    suspend fun setVoiceAutoSpeak(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_AUTO_SPEAK] = enabled }
    }

    suspend fun setChatAutoSpeak(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CHAT_AUTO_SPEAK] = enabled }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_EFFECTS_ENABLED] = enabled }
    }

    suspend fun setSfxMasterVolume(volume: Float) {
        context.dataStore.edit { it[Keys.SFX_MASTER_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setSfxSendMessageEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SFX_SEND_MESSAGE_ENABLED] = enabled }
    }

    suspend fun setSfxToolEventsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SFX_TOOL_EVENTS_ENABLED] = enabled }
    }

    suspend fun setSfxRouteSwitchEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SFX_ROUTE_SWITCH_ENABLED] = enabled }
    }

    suspend fun setTtsVolume(volume: Float) {
        context.dataStore.edit { it[Keys.TTS_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun saveCustomCrewPersonasJson(json: String) {
        context.dataStore.edit { it[Keys.CUSTOM_CREW_PERSONAS_JSON] = json }
    }

    suspend fun setActiveCustomPersonaId(personaId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_CUSTOM_PERSONA_ID] = personaId.trim() }
    }

    suspend fun saveVisualWorkflowsJson(json: String) {
        context.dataStore.edit { it[Keys.VISUAL_WORKFLOWS_JSON] = json }
    }

    suspend fun setLiveSubtitlesEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_SUBTITLES_ENABLED] = enabled }
    }

    suspend fun setTorRouting(enabled: Boolean, port: Int = 9050) {
        context.dataStore.edit {
            it[Keys.TOR_ROUTING_ENABLED] = enabled
            it[Keys.TOR_SOCKS_PORT] = port.coerceIn(1024, 65535)
        }
    }

    suspend fun updateTtsSettings(speechRate: Float, pitch: Float) {
        context.dataStore.edit {
            it[Keys.TTS_SPEECH_RATE] = speechRate.coerceIn(0.6f, 2.0f)
            it[Keys.TTS_PITCH] = pitch.coerceIn(0.7f, 1.4f)
        }
    }

    suspend fun updateTtsVoiceName(voiceName: String) {
        context.dataStore.edit {
            it[Keys.TTS_VOICE_NAME] = voiceName.trim().take(128)
        }
    }

    suspend fun resetTtsSettings() {
        context.dataStore.edit {
            it[Keys.TTS_SPEECH_RATE] = 1.0f
            it[Keys.TTS_PITCH] = 1.0f
            it[Keys.TTS_VOLUME] = 1.0f
            it[Keys.TTS_VOICE_NAME] = ""
        }
    }

    suspend fun restoreCloudPreferences(
        selectedModelId: String?,
        themePresetId: String?,
        hackerThemeEnabled: Boolean?,
        webSearchEnabled: Boolean?,
        voiceAutoSpeak: Boolean?,
        geminiFallbackEnabled: Boolean?,
        ttsSpeechRate: Float?,
        ttsPitch: Float?,
        ttsVoiceName: String?
    ) {
        context.dataStore.edit { prefs ->
            selectedModelId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)?.let {
                prefs[Keys.SELECTED_MODEL_ID] = it
            }
            themePresetId?.trim()?.takeIf { it.isNotEmpty() }?.let {
                prefs[Keys.THEME_PRESET_ID] = it
            }
            if (hackerThemeEnabled != null && prefs[Keys.IS_DEVELOPER_UNLOCKED] == true) {
                prefs[Keys.HACKER_THEME_ENABLED] = hackerThemeEnabled
            }
            webSearchEnabled?.let { prefs[Keys.WEB_SEARCH_ENABLED] = it }
            voiceAutoSpeak?.let { prefs[Keys.VOICE_AUTO_SPEAK] = it }
            geminiFallbackEnabled?.let { prefs[Keys.GEMINI_FALLBACK_ENABLED] = it }
            ttsSpeechRate?.let { prefs[Keys.TTS_SPEECH_RATE] = it.coerceIn(0.6f, 2.0f) }
            ttsPitch?.let { prefs[Keys.TTS_PITCH] = it.coerceIn(0.7f, 1.4f) }
            ttsVoiceName?.let { prefs[Keys.TTS_VOICE_NAME] = it.trim().take(128) }
        }
    }

    suspend fun updateElevenLabsConfig(apiKey: String, voiceId: String) {
        context.dataStore.edit {
            it[Keys.ELEVENLABS_API_KEY] = apiKey.trim()
            it[Keys.ELEVENLABS_VOICE_ID] =
                voiceId.trim().ifEmpty { IcynigmaDefaults.DEFAULT_ELEVENLABS_VOICE }
        }
    }

    suspend fun updateFreeCloudKeys(openRouterKey: String, groqKey: String) {
        context.dataStore.edit {
            it[Keys.OPENROUTER_API_KEY] = openRouterKey.trim()
            it[Keys.GROQ_API_KEY] = groqKey.trim()
        }
    }

    suspend fun updateUniversalProviderConfig(
        activeProvider: String,
        googleAiStudioApiKey: String,
        openAiApiKey: String,
        claudeApiKey: String,
        openCodeApiKey: String,
        mistralApiKey: String,
        deepSeekApiKey: String,
        huggingFaceApiKey: String,
        openRouterApiKey: String,
        customApiBaseUrl: String,
        customApiKey: String,
        customApiModel: String
    ) {
        context.dataStore.edit {
            it[Keys.ACTIVE_UNIVERSAL_PROVIDER] = activeProvider.trim().ifBlank { "auto" }
            it[Keys.GOOGLE_AI_STUDIO_API_KEY] = googleAiStudioApiKey.trim()
            it[Keys.OPENAI_API_KEY] = openAiApiKey.trim()
            it[Keys.CLAUDE_API_KEY] = claudeApiKey.trim()
            it[Keys.OPENCODE_API_KEY] = openCodeApiKey.trim()
            it[Keys.MISTRAL_API_KEY] = mistralApiKey.trim()
            it[Keys.DEEPSEEK_API_KEY] = deepSeekApiKey.trim()
            it[Keys.HUGGINGFACE_API_KEY] = huggingFaceApiKey.trim()
            it[Keys.OPENROUTER_API_KEY] = openRouterApiKey.trim()
            it[Keys.CUSTOM_API_BASE_URL] = customApiBaseUrl.trim().trimEnd('/')
            it[Keys.CUSTOM_API_KEY] = customApiKey.trim()
            it[Keys.CUSTOM_API_MODEL] = customApiModel.trim()
        }
    }

    suspend fun updateThemePreset(themeId: String) {
        context.dataStore.edit {
            it[Keys.THEME_PRESET_ID] = themeId.trim().ifBlank { "void_obsidian" }
        }
    }

    suspend fun updateCustomFace(
        path: String,
        title: String,
        selfPrompt: String,
        reflection: String
    ) {
        context.dataStore.edit {
            it[Keys.CUSTOM_FACE_PATH] = path.trim()
            it[Keys.CUSTOM_FACE_TITLE] = title.trim().ifBlank { "AI Evolved Persona" }
            it[Keys.CUSTOM_FACE_SELF_PROMPT] = selfPrompt.trim()
            it[Keys.CUSTOM_FACE_REFLECTION] = reflection.trim()
        }
    }

    suspend fun resetToDefaultFace() {
        context.dataStore.edit {
            it[Keys.CUSTOM_FACE_PATH] = ""
            it[Keys.CUSTOM_FACE_TITLE] = "Icynigma.ai Default 3D"
            it[Keys.CUSTOM_FACE_SELF_PROMPT] = ""
            it[Keys.CUSTOM_FACE_REFLECTION] = ""
        }
    }

    suspend fun updateTailscaleConfig(enabled: Boolean, host: String) {
        context.dataStore.edit {
            it[Keys.TAILSCALE_ENABLED] = enabled
            it[Keys.TAILSCALE_HOST] = host.trim()
        }
    }
}
