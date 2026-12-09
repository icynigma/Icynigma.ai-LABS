package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.IcynigmaDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "icynigma_prefs")

data class AppPreferences(
    val ollamaAutoConnect: Boolean = true,
    val ollamaBaseUrl: String = "",
    val selectedModelId: String = IcynigmaDefaults.DEFAULT_PRIMARY_MODEL,
    val fallbackOllamaModel: String = IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL,
    val preferredCloudModel: String = IcynigmaDefaults.DEFAULT_GEMINI_MODEL,
    val geminiFallbackEnabled: Boolean = true,
    val webSearchEnabled: Boolean = true,
    val voiceAutoSpeak: Boolean = true,
    val chatAutoSpeak: Boolean = false,
    val ttsSpeechRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = IcynigmaDefaults.DEFAULT_ELEVENLABS_VOICE,
    val openRouterApiKey: String = "",
    val groqApiKey: String = "",
    val customFacePath: String = "",
    val customFaceTitle: String = "Icynigma.ai Default 3D",
    val customFaceSelfPrompt: String = "",
    val customFaceReflection: String = "",
    val themePresetId: String = "void_obsidian"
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
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val ELEVENLABS_API_KEY = stringPreferencesKey("elevenlabs_api_key")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        val GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        val CUSTOM_FACE_PATH = stringPreferencesKey("custom_face_path")
        val CUSTOM_FACE_TITLE = stringPreferencesKey("custom_face_title")
        val CUSTOM_FACE_SELF_PROMPT = stringPreferencesKey("custom_face_self_prompt")
        val CUSTOM_FACE_REFLECTION = stringPreferencesKey("custom_face_reflection")
        val THEME_PRESET_ID = stringPreferencesKey("theme_preset_id")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            ollamaAutoConnect = prefs[Keys.OLLAMA_AUTO_CONNECT] ?: true,
            ollamaBaseUrl = prefs[Keys.OLLAMA_BASE_URL] ?: "",
            selectedModelId = prefs[Keys.SELECTED_MODEL_ID] ?: IcynigmaDefaults.DEFAULT_PRIMARY_MODEL,
            fallbackOllamaModel = prefs[Keys.FALLBACK_OLLAMA_MODEL]
                ?: IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL,
            preferredCloudModel = prefs[Keys.PREFERRED_CLOUD_MODEL]
                ?: IcynigmaDefaults.DEFAULT_GEMINI_MODEL,
            geminiFallbackEnabled = prefs[Keys.GEMINI_FALLBACK_ENABLED] ?: true,
            webSearchEnabled = prefs[Keys.WEB_SEARCH_ENABLED] ?: true,
            voiceAutoSpeak = prefs[Keys.VOICE_AUTO_SPEAK] ?: true,
            chatAutoSpeak = prefs[Keys.CHAT_AUTO_SPEAK] ?: false,
            ttsSpeechRate = prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.0f,
            elevenLabsApiKey = prefs[Keys.ELEVENLABS_API_KEY] ?: "",
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID]
                ?: IcynigmaDefaults.DEFAULT_ELEVENLABS_VOICE,
            openRouterApiKey = prefs[Keys.OPENROUTER_API_KEY] ?: "",
            groqApiKey = prefs[Keys.GROQ_API_KEY] ?: "",
            customFacePath = prefs[Keys.CUSTOM_FACE_PATH] ?: "",
            customFaceTitle = prefs[Keys.CUSTOM_FACE_TITLE] ?: "Icynigma.ai Default 3D",
            customFaceSelfPrompt = prefs[Keys.CUSTOM_FACE_SELF_PROMPT] ?: "",
            customFaceReflection = prefs[Keys.CUSTOM_FACE_REFLECTION] ?: "",
            themePresetId = prefs[Keys.THEME_PRESET_ID] ?: "void_obsidian"
        )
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

    suspend fun updateTtsSettings(speechRate: Float, pitch: Float) {
        context.dataStore.edit {
            it[Keys.TTS_SPEECH_RATE] = speechRate.coerceIn(0.6f, 2.0f)
            it[Keys.TTS_PITCH] = pitch.coerceIn(0.7f, 1.4f)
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
}
