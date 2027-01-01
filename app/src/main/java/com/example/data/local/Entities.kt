package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ime_accounts")
data class ImeAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val handle: String,
    val displayName: String,
    val avatarId: Int = 1,
    val isSignedIn: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'guest'") val accountHandle: String = "guest"
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val threadId: Long,
    val role: String, // "user" | "assistant" | "system"
    val content: String,
    val imageUri: String? = null,
    val attachmentName: String? = null,
    val providerTag: String? = null,
    val toolTrace: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_facts")
data class MemoryFactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val accountHandle: String = "guest",
    val category: String, // "Preference", "Profile", "Knowledge", "User Memory"
    val title: String,
    val content: String,
    val isPinned: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val cloudDocumentId: String = ""
)

@Entity(tableName = "ai_session_memories")
data class AiSessionMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val accountHandle: String = "guest",
    val threadId: Long,
    val sessionTitle: String,
    val memoryKey: String,
    val summary: String,
    val contextTags: String = "",
    val importanceScore: Int = 3, // 1..5 priority weighting for prompt injection
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val ollamaBaseUrl: String = "http://127.0.0.1:11434",
    val selectedModelId: String = "hf.co/mradermacher/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic-GGUF:Q6_K",
    val fallbackOllamaModel: String = "qwen2.5:latest",
    val geminiFallbackEnabled: Boolean = true,
    val webSearchEnabled: Boolean = true,
    val voiceAutoSpeak: Boolean = true,
    val elevenLabsVoiceId: String = "21m00Tcm4TlvDq8ikWAM",
    val preferredAvatarId: Int = 1,
    val obsidianThemeVariant: String = "CYBER_MINIMALISM",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "gguf_models")
data class GgufModelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val fileUri: String,
    val sizeLabel: String,
    val quantization: String,
    val isConfiguredDefault: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val identityRole: String = "GENERAL", // "GENERAL" | "CODER" | "VISION"
    val sha256: String = "",
    val ggufVersion: Int = 0,
    val tensorCount: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val isVerified: Boolean = false,
    val contextLength: Int = 4096,
    val lastError: String = "",
    val lastLoadedAt: Long = 0L
)

@Entity(tableName = "mcp_connectors")
data class McpConnectorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val endpointUrl: String,
    val connectorType: String, // "MCP_HTTP" | "REST_WEBHOOK"
    val isEnabled: Boolean = false,
    val discoveredTools: String = "",
    val lastStatus: String = "Not tested",
    val lastCheckedAt: Long = 0L
)

@Entity(tableName = "prompt_templates")
data class PromptTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: String, // "Coding" | "Writing" | "Strategy" | "Creative" | "Custom"
    val content: String,
    val isPreset: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val cloudDocumentId: String = ""
)
