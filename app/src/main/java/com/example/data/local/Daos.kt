package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ImeAccountDao {
    @Query("SELECT * FROM ime_accounts WHERE isSignedIn = 1 ORDER BY id DESC LIMIT 1")
    fun observeActiveAccount(): Flow<ImeAccountEntity?>

    @Query("SELECT * FROM ime_accounts ORDER BY createdAt DESC")
    fun observeAllAccounts(): Flow<List<ImeAccountEntity>>

    @Query("UPDATE ime_accounts SET isSignedIn = 0")
    suspend fun signOutAll()

    @Query("UPDATE ime_accounts SET isSignedIn = 1 WHERE id = :id")
    suspend fun signInById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: ImeAccountEntity): Long

    @Query("UPDATE ime_accounts SET avatarId = :avatarId WHERE id = :id")
    suspend fun updateAvatar(id: Long, avatarId: Int)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_threads WHERE accountHandle = :accountHandle ORDER BY updatedAt DESC")
    fun observeThreads(accountHandle: String): Flow<List<ChatThreadEntity>>

    @Query(
        """
        SELECT messages.* FROM chat_messages AS messages
        INNER JOIN chat_threads AS threads ON threads.id = messages.threadId
        WHERE threads.id = :threadId AND threads.accountHandle = :accountHandle
        ORDER BY messages.createdAt ASC, messages.id ASC
        """
    )
    fun observeMessages(threadId: Long, accountHandle: String): Flow<List<ChatMessageEntity>>

    @Query(
        """
        SELECT messages.* FROM chat_messages AS messages
        INNER JOIN chat_threads AS threads ON threads.id = messages.threadId
        WHERE threads.id = :threadId AND threads.accountHandle = :accountHandle
        ORDER BY messages.createdAt ASC, messages.id ASC
        """
    )
    suspend fun getMessagesSnapshot(threadId: Long, accountHandle: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_threads WHERE accountHandle = :accountHandle ORDER BY updatedAt DESC LIMIT :limit")
    suspend fun getRecentThreadsSnapshot(accountHandle: String, limit: Int = 10): List<ChatThreadEntity>

    @Query("SELECT COUNT(*) FROM chat_threads WHERE accountHandle = :accountHandle")
    suspend fun countThreads(accountHandle: String): Int

    @Query("SELECT EXISTS(SELECT 1 FROM chat_threads WHERE id = :threadId AND accountHandle = :accountHandle)")
    suspend fun threadBelongsToAccount(threadId: Long, accountHandle: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThread(thread: ChatThreadEntity): Long

    @Query("UPDATE chat_threads SET title = :title, updatedAt = :updatedAt WHERE id = :threadId AND accountHandle = :accountHandle")
    suspend fun updateThread(threadId: Long, accountHandle: String, title: String, updatedAt: Long): Int

    @Query("DELETE FROM chat_threads WHERE id = :threadId AND accountHandle = :accountHandle")
    suspend fun deleteThread(threadId: Long, accountHandle: String): Int

    @Query(
        """
        DELETE FROM chat_messages WHERE threadId = :threadId
        AND EXISTS (
            SELECT 1 FROM chat_threads
            WHERE chat_threads.id = :threadId AND chat_threads.accountHandle = :accountHandle
        )
        """
    )
    suspend fun deleteMessagesForThread(threadId: Long, accountHandle: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query(
        """
        UPDATE chat_messages
        SET content = :content, providerTag = :providerTag, toolTrace = :toolTrace
        WHERE id = :id AND EXISTS (
            SELECT 1 FROM chat_threads
            WHERE chat_threads.id = chat_messages.threadId
                AND chat_threads.accountHandle = :accountHandle
        )
        """
    )
    suspend fun updateMessageContent(
        id: Long,
        content: String,
        providerTag: String?,
        toolTrace: String?,
        accountHandle: String
    )
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_facts ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllFacts(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts WHERE accountHandle = :accountHandle ORDER BY isPinned DESC, updatedAt DESC")
    fun observeFactsForAccount(accountHandle: String): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllFactsSnapshot(): List<MemoryFactEntity>

    @Query("SELECT * FROM memory_facts WHERE accountHandle = :accountHandle ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllFactsForAccountSnapshot(accountHandle: String): List<MemoryFactEntity>

    @Query("SELECT * FROM memory_facts WHERE isPinned = 1 ORDER BY updatedAt DESC")
    suspend fun getPinnedFactsSnapshot(): List<MemoryFactEntity>

    @Query("SELECT * FROM memory_facts WHERE accountHandle = :accountHandle AND isPinned = 1 ORDER BY updatedAt DESC")
    suspend fun getPinnedFactsForAccountSnapshot(accountHandle: String): List<MemoryFactEntity>

    @Query("SELECT * FROM memory_facts WHERE accountHandle = :accountHandle AND category = :category AND title = :title LIMIT 1")
    suspend fun findFactForAccountByCategoryAndTitle(
        accountHandle: String,
        category: String,
        title: String
    ): MemoryFactEntity?

    @Query("SELECT * FROM memory_facts WHERE category = :category AND title = :title LIMIT 1")
    suspend fun findFactByCategoryAndTitle(category: String, title: String): MemoryFactEntity?

    @Query("SELECT COUNT(*) FROM memory_facts")
    suspend fun countFacts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFact(fact: MemoryFactEntity): Long

    @Update
    suspend fun updateFact(fact: MemoryFactEntity)

    @Query("DELETE FROM memory_facts WHERE id = :id")
    suspend fun deleteFact(id: Long)
}

@Dao
interface AiSessionMemoryDao {
    @Query("SELECT * FROM ai_session_memories ORDER BY isPinned DESC, importanceScore DESC, updatedAt DESC")
    fun observeAllSessionMemories(): Flow<List<AiSessionMemoryEntity>>

    @Query("SELECT * FROM ai_session_memories WHERE accountHandle = :accountHandle ORDER BY isPinned DESC, importanceScore DESC, updatedAt DESC")
    fun observeSessionMemoriesForAccount(accountHandle: String): Flow<List<AiSessionMemoryEntity>>

    @Query("SELECT * FROM ai_session_memories WHERE threadId = :threadId ORDER BY isPinned DESC, updatedAt DESC")
    fun observeMemoriesForThread(threadId: Long): Flow<List<AiSessionMemoryEntity>>

    @Query("SELECT * FROM ai_session_memories WHERE isPinned = 1 ORDER BY importanceScore DESC, updatedAt DESC")
    fun observePinnedSessionMemories(): Flow<List<AiSessionMemoryEntity>>

    @Query("SELECT * FROM ai_session_memories ORDER BY isPinned DESC, importanceScore DESC, updatedAt DESC")
    suspend fun getAllSessionMemoriesSnapshot(): List<AiSessionMemoryEntity>

    @Query("SELECT * FROM ai_session_memories WHERE memoryKey = :memoryKey LIMIT 1")
    suspend fun findSessionMemoryByKey(memoryKey: String): AiSessionMemoryEntity?

    @Query(
        """
        SELECT * FROM ai_session_memories
        WHERE threadId = :threadId OR isPinned = 1
        ORDER BY isPinned DESC, importanceScore DESC, updatedAt DESC
        LIMIT :limit
        """
    )
    suspend fun getSessionMemoriesForPrompt(threadId: Long, limit: Int = 8): List<AiSessionMemoryEntity>

    @Query(
        """
        SELECT * FROM ai_session_memories
        WHERE accountHandle = :accountHandle AND (threadId = :threadId OR isPinned = 1)
        ORDER BY isPinned DESC, importanceScore DESC, updatedAt DESC
        LIMIT :limit
        """
    )
    suspend fun getSessionMemoriesForPromptForAccount(
        accountHandle: String,
        threadId: Long,
        limit: Int = 8
    ): List<AiSessionMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateMemory(memory: AiSessionMemoryEntity): Long

    @Update
    suspend fun updateMemory(memory: AiSessionMemoryEntity)

    @Query("UPDATE ai_session_memories SET isPinned = :isPinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: Long, isPinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM ai_session_memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM ai_session_memories WHERE threadId = :threadId AND accountHandle = :accountHandle")
    suspend fun deleteMemoriesForThread(threadId: Long, accountHandle: String)
}

@Dao
interface UserPreferencesDao {
    @Query("SELECT * FROM user_preferences WHERE id = 1")
    fun observePreferences(): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM user_preferences WHERE id = 1")
    suspend fun getPreferencesSnapshot(): UserPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(preferences: UserPreferencesEntity)

    @Query("UPDATE user_preferences SET ollamaBaseUrl = :url, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateOllamaBaseUrl(url: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE user_preferences SET selectedModelId = :modelId, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateSelectedModel(modelId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE user_preferences SET preferredAvatarId = :avatarId, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updatePreferredAvatar(avatarId: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE user_preferences SET geminiFallbackEnabled = :enabled, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateGeminiFallback(enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE user_preferences SET webSearchEnabled = :enabled, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateWebSearch(enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE user_preferences SET voiceAutoSpeak = :enabled, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateVoiceAutoSpeak(enabled: Boolean, updatedAt: Long = System.currentTimeMillis())
}

@Dao
interface GgufDao {
    @Query("SELECT * FROM gguf_models ORDER BY isConfiguredDefault DESC, addedAt DESC")
    fun observeModels(): Flow<List<GgufModelEntity>>

    @Query("SELECT * FROM gguf_models ORDER BY isConfiguredDefault DESC, addedAt DESC")
    suspend fun getAllModelsSnapshot(): List<GgufModelEntity>

    @Query("SELECT COUNT(*) FROM gguf_models")
    suspend fun countModels(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModel(model: GgufModelEntity): Long

    @Query("UPDATE gguf_models SET isConfiguredDefault = (id = :id)")
    suspend fun setDefaultModel(id: Long)

    @Query("UPDATE gguf_models SET identityRole = :role WHERE id = :id")
    suspend fun updateIdentityRole(id: Long, role: String)

    @Query(
        """
        UPDATE gguf_models
        SET sha256 = :sha256,
            ggufVersion = :ggufVersion,
            tensorCount = :tensorCount,
            fileSizeBytes = :fileSizeBytes,
            isVerified = :isVerified,
            lastError = :lastError
        WHERE id = :id
        """
    )
    suspend fun updateIntegrity(
        id: Long,
        sha256: String,
        ggufVersion: Int,
        tensorCount: Long,
        fileSizeBytes: Long,
        isVerified: Boolean,
        lastError: String
    )

    @Query("UPDATE gguf_models SET lastLoadedAt = :loadedAt, lastError = :lastError WHERE id = :id")
    suspend fun recordLoadAttempt(id: Long, loadedAt: Long, lastError: String)

    @Query("DELETE FROM gguf_models WHERE id = :id")
    suspend fun deleteModel(id: Long)
}

@Dao
interface McpDao {
    @Query("SELECT * FROM mcp_connectors ORDER BY id DESC")
    fun observeConnectors(): Flow<List<McpConnectorEntity>>

    @Query("SELECT * FROM mcp_connectors WHERE isEnabled = 1")
    suspend fun getEnabledConnectorsSnapshot(): List<McpConnectorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConnector(connector: McpConnectorEntity): Long

    @Update
    suspend fun updateConnector(connector: McpConnectorEntity)

    @Query("SELECT COUNT(*) FROM mcp_connectors")
    suspend fun countConnectors(): Int

    @Query("DELETE FROM mcp_connectors WHERE id = :id")
    suspend fun deleteConnector(id: Long)
}

@Dao
interface PromptTemplateDao {
    @Query("SELECT * FROM prompt_templates ORDER BY isPreset ASC, updatedAt DESC, id DESC")
    fun observeTemplates(): Flow<List<PromptTemplateEntity>>

    @Query("SELECT * FROM prompt_templates ORDER BY isPreset ASC, updatedAt DESC, id DESC")
    suspend fun getAllTemplatesSnapshot(): List<PromptTemplateEntity>

    @Query("SELECT COUNT(*) FROM prompt_templates")
    suspend fun countTemplates(): Int

    @Query("SELECT COUNT(*) FROM prompt_templates WHERE isPreset = 1")
    suspend fun countPresets(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: PromptTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<PromptTemplateEntity>)

    @Update
    suspend fun updateTemplate(template: PromptTemplateEntity)

    @Query("DELETE FROM prompt_templates WHERE id = :id")
    suspend fun deleteTemplateById(id: Long)

    @Query("DELETE FROM prompt_templates WHERE isPreset = 1")
    suspend fun deleteAllPresets()
}
