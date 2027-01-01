package com.example.data.local

import com.example.firebase.CloudMemoryFact
import com.example.firebase.CloudPromptTemplate
import com.example.firebase.FirestoreCloudSchema
import kotlinx.coroutines.flow.Flow
import java.util.Locale

class IcynigmaRepository(private val db: IcynigmaDatabase) {
    private val accountDao = db.imeAccountDao()
    private val chatDao = db.chatDao()
    private val memoryDao = db.memoryDao()
    private val sessionMemoryDao = db.aiSessionMemoryDao()
    private val userPreferencesDao = db.userPreferencesDao()
    private val ggufDao = db.ggufDao()
    private val mcpDao = db.mcpDao()
    private val promptTemplateDao = db.promptTemplateDao()

    // IME Account (Local Room profile)
    val activeAccount: Flow<ImeAccountEntity?> = accountDao.observeActiveAccount()
    val allAccounts: Flow<List<ImeAccountEntity>> = accountDao.observeAllAccounts()

    suspend fun signInOrCreateAccount(handle: String, displayName: String, avatarId: Int) {
        accountDao.signOutAll()
        accountDao.insertAccount(
            ImeAccountEntity(
                handle = handle.trim().lowercase().ifEmpty { "guest" },
                displayName = displayName.trim().ifEmpty { "Companion User" },
                avatarId = avatarId.coerceIn(1, 8),
                isSignedIn = true
            )
        )
        userPreferencesDao.updatePreferredAvatar(avatarId.coerceIn(1, 8))
    }

    suspend fun switchAccount(accountId: Long) {
        accountDao.signOutAll()
        accountDao.signInById(accountId)
    }

    suspend fun updateAvatar(accountId: Long, avatarId: Int) {
        val safeAvatar = avatarId.coerceIn(1, 8)
        accountDao.updateAvatar(accountId, safeAvatar)
        userPreferencesDao.updatePreferredAvatar(safeAvatar)
    }

    suspend fun signOutToGuest() {
        accountDao.signOutAll()
    }

    // Chat Threads & Messages
    fun observeThreads(accountHandle: String): Flow<List<ChatThreadEntity>> =
        chatDao.observeThreads(normalizeAccountHandle(accountHandle))

    fun observeMessages(threadId: Long, accountHandle: String = "guest"): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(threadId, normalizeAccountHandle(accountHandle))

    suspend fun getMessagesSnapshot(threadId: Long, accountHandle: String = "guest"): List<ChatMessageEntity> =
        chatDao.getMessagesSnapshot(threadId, normalizeAccountHandle(accountHandle))

    suspend fun createThread(title: String = "New Session", accountHandle: String = "guest"): Long =
        chatDao.insertThread(
            ChatThreadEntity(title = title, accountHandle = normalizeAccountHandle(accountHandle))
        )

    suspend fun renameThread(threadId: Long, title: String, accountHandle: String = "guest") {
        chatDao.updateThread(
            threadId,
            normalizeAccountHandle(accountHandle),
            title,
            System.currentTimeMillis()
        )
    }

    suspend fun deleteThread(threadId: Long, accountHandle: String = "guest") {
        val normalizedHandle = normalizeAccountHandle(accountHandle)
        if (!chatDao.threadBelongsToAccount(threadId, normalizedHandle)) return
        sessionMemoryDao.deleteMemoriesForThread(threadId, normalizedHandle)
        chatDao.deleteMessagesForThread(threadId, normalizedHandle)
        chatDao.deleteThread(threadId, normalizedHandle)
    }

    suspend fun insertMessage(message: ChatMessageEntity, accountHandle: String = "guest"): Long {
        check(chatDao.threadBelongsToAccount(message.threadId, normalizeAccountHandle(accountHandle))) {
            "Cannot add a message to a conversation owned by another account."
        }
        return chatDao.insertMessage(message)
    }

    suspend fun updateMessage(
        id: Long,
        content: String,
        providerTag: String?,
        toolTrace: String?,
        accountHandle: String = "guest"
    ) {
        chatDao.updateMessageContent(
            id,
            content,
            providerTag,
            toolTrace,
            normalizeAccountHandle(accountHandle)
        )
    }

    // Persistent Memory Facts (Per-User Personal Vault)
    val memoryFacts: Flow<List<MemoryFactEntity>> = memoryDao.observeAllFacts()

    fun observeMemoryFactsForAccount(accountHandle: String): Flow<List<MemoryFactEntity>> =
        memoryDao.observeFactsForAccount(accountHandle.trim().lowercase().ifBlank { "guest" })

    suspend fun getPinnedFactsSnapshot(accountHandle: String = "guest"): List<MemoryFactEntity> =
        memoryDao.getPinnedFactsForAccountSnapshot(accountHandle.trim().lowercase().ifBlank { "guest" })

    suspend fun findFactForAccount(
        accountHandle: String,
        category: String,
        title: String
    ): MemoryFactEntity? = memoryDao.findFactForAccountByCategoryAndTitle(
        accountHandle = accountHandle.trim().lowercase().ifBlank { "guest" },
        category = category,
        title = title
    )

    /**
     * Per-user smart recall: ranks stored facts + session memories for this account only.
     */
    suspend fun getTopRelevantVaultMemories(
        query: String,
        threadId: Long,
        accountHandle: String = "guest",
        limit: Int = 5
    ): List<String> {
        val normalizedHandle = accountHandle.trim().lowercase().ifBlank { "guest" }
        val allFacts = memoryDao.getPinnedFactsForAccountSnapshot(normalizedHandle)
        val sessions = sessionMemoryDao.getSessionMemoriesForPromptForAccount(normalizedHandle, threadId)
        val queryWords = query.lowercase(java.util.Locale.US)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .toSet()

        data class ScoredMemory(val line: String, val score: Int, val timestamp: Long)

        val candidates = mutableListOf<ScoredMemory>()
        allFacts.forEach { fact ->
            val haystack = "${fact.category} ${fact.title} ${fact.content}".lowercase(java.util.Locale.US)
            val hits = queryWords.count { haystack.contains(it) }
            val priority = (hits * 10) + if (fact.isPinned) 3 else 0
            candidates.add(
                ScoredMemory(
                    line = "[${fact.category}] ${fact.title}: ${fact.content}",
                    score = priority,
                    timestamp = fact.updatedAt
                )
            )
        }
        sessions.forEach { mem ->
            val haystack = "${mem.memoryKey} ${mem.summary} ${mem.contextTags}".lowercase(java.util.Locale.US)
            val hits = queryWords.count { haystack.contains(it) }
            val priority = (hits * 10) + mem.importanceScore
            candidates.add(
                ScoredMemory(
                    line = "[Session:${mem.memoryKey}] ${mem.summary}",
                    score = priority,
                    timestamp = mem.updatedAt
                )
            )
        }

        return candidates
            .sortedWith(compareByDescending<ScoredMemory> { it.score }.thenByDescending { it.timestamp })
            .take(limit)
            .map { it.line }
    }

    suspend fun saveMemoryFact(fact: MemoryFactEntity): Long = memoryDao.insertFact(fact)

    suspend fun updateMemoryFact(fact: MemoryFactEntity) = memoryDao.updateFact(fact)

    suspend fun deleteMemoryFact(id: Long) = memoryDao.deleteFact(id)

    suspend fun getFactsForAccountSnapshot(accountHandle: String = "guest"): List<MemoryFactEntity> =
        memoryDao.getAllFactsForAccountSnapshot(accountHandle.trim().lowercase().ifBlank { "guest" })

    suspend fun mergeCloudMemories(
        accountHandle: String,
        cloudMemories: List<CloudMemoryFact>
    ): Int {
        val normalizedHandle = accountHandle.trim().lowercase().ifBlank { "guest" }
        val existingByKey = memoryDao.getAllFactsForAccountSnapshot(normalizedHandle)
            .associateBy { "${it.category.trim().lowercase()}::${it.title.trim().lowercase()}" }
            .toMutableMap()
        var mergedCount = 0
        cloudMemories.forEach { cloud ->
            val cleanCategory = cloud.category.trim().ifBlank { "Vault" }.take(40)
            val cleanTitle = cloud.title.trim().take(120)
            val cleanContent = cloud.content.trim().take(4000)
            if (cleanTitle.isBlank() || cleanContent.isBlank()) return@forEach
            val key = "${cleanCategory.lowercase()}::${cleanTitle.lowercase()}"
            val existing = existingByKey[key]
            val now = System.currentTimeMillis()
            if (existing == null) {
                val created = MemoryFactEntity(
                    cloudDocumentId = cloud.id,
                    accountHandle = normalizedHandle,
                    category = cleanCategory,
                    title = cleanTitle,
                    content = cleanContent,
                    isPinned = cloud.isPinned,
                    updatedAt = now
                )
                val insertedId = memoryDao.insertFact(created)
                existingByKey[key] = created.copy(id = insertedId)
                mergedCount++
            } else if (
                existing.content != cleanContent ||
                existing.isPinned != cloud.isPinned ||
                (cloud.id.isNotBlank() && existing.cloudDocumentId != cloud.id)
            ) {
                val updated = existing.copy(
                    cloudDocumentId = cloud.id.ifBlank { existing.cloudDocumentId },
                    category = cleanCategory,
                    content = cleanContent,
                    isPinned = cloud.isPinned,
                    updatedAt = now
                )
                memoryDao.updateFact(updated)
                existingByKey[key] = updated
                mergedCount++
            }
        }
        return mergedCount
    }

    // AI Session Memories (Room-backed session summaries & context snapshots)
    val allSessionMemories: Flow<List<AiSessionMemoryEntity>> =
        sessionMemoryDao.observeAllSessionMemories()

    fun observeSessionMemoriesForAccount(accountHandle: String): Flow<List<AiSessionMemoryEntity>> =
        sessionMemoryDao.observeSessionMemoriesForAccount(accountHandle.trim().lowercase().ifBlank { "guest" })

    fun observeSessionMemoriesForThread(threadId: Long): Flow<List<AiSessionMemoryEntity>> =
        sessionMemoryDao.observeMemoriesForThread(threadId)

    suspend fun getSessionMemoriesForPrompt(
        threadId: Long,
        accountHandle: String = "guest"
    ): List<AiSessionMemoryEntity> =
        sessionMemoryDao.getSessionMemoriesForPromptForAccount(
            accountHandle = accountHandle.trim().lowercase().ifBlank { "guest" },
            threadId = threadId
        )

    suspend fun saveSessionMemory(memory: AiSessionMemoryEntity): Long =
        sessionMemoryDao.insertOrUpdateMemory(memory)

    suspend fun togglePinSessionMemory(id: Long, currentlyPinned: Boolean) {
        sessionMemoryDao.setPinned(id, !currentlyPinned)
    }

    suspend fun deleteSessionMemory(id: Long) {
        sessionMemoryDao.deleteMemoryById(id)
    }

    // Room-Persisted User Preferences
    val roomUserPreferences: Flow<UserPreferencesEntity?> =
        userPreferencesDao.observePreferences()

    suspend fun ensureUserPreferencesRow(): UserPreferencesEntity {
        return userPreferencesDao.getPreferencesSnapshot() ?: UserPreferencesEntity().also {
            userPreferencesDao.upsertPreferences(it)
        }
    }

    suspend fun saveUserPreferences(preferences: UserPreferencesEntity) {
        userPreferencesDao.upsertPreferences(
            preferences.copy(id = 1, updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun syncPreferencesFromAppPrefs(prefs: AppPreferences, preferredAvatarId: Int? = null) {
        val existing = ensureUserPreferencesRow()
        userPreferencesDao.upsertPreferences(
            existing.copy(
                id = 1,
                ollamaBaseUrl = prefs.ollamaBaseUrl,
                selectedModelId = prefs.selectedModelId,
                fallbackOllamaModel = prefs.fallbackOllamaModel,
                geminiFallbackEnabled = prefs.geminiFallbackEnabled,
                webSearchEnabled = prefs.webSearchEnabled,
                voiceAutoSpeak = prefs.voiceAutoSpeak,
                elevenLabsVoiceId = prefs.elevenLabsVoiceId,
                preferredAvatarId = preferredAvatarId ?: existing.preferredAvatarId,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // GGUF Model Registry
    val ggufModels: Flow<List<GgufModelEntity>> = ggufDao.observeModels()

    suspend fun getGgufModelsSnapshot(): List<GgufModelEntity> = ggufDao.getAllModelsSnapshot()

    suspend fun addGgufModel(model: GgufModelEntity): Long = ggufDao.insertModel(model)

    suspend fun setDefaultGguf(id: Long) = ggufDao.setDefaultModel(id)

    suspend fun updateGgufIdentityRole(id: Long, role: String) =
        ggufDao.updateIdentityRole(id, role.uppercase())

    suspend fun updateGgufIntegrity(
        id: Long,
        sha256: String,
        ggufVersion: Int,
        tensorCount: Long,
        fileSizeBytes: Long,
        isVerified: Boolean,
        lastError: String = ""
    ) = ggufDao.updateIntegrity(
        id = id,
        sha256 = sha256,
        ggufVersion = ggufVersion,
        tensorCount = tensorCount,
        fileSizeBytes = fileSizeBytes,
        isVerified = isVerified,
        lastError = lastError
    )

    suspend fun recordGgufLoadAttempt(id: Long, loadedAt: Long, lastError: String = "") =
        ggufDao.recordLoadAttempt(id, loadedAt, lastError)

    suspend fun deleteGguf(id: Long) = ggufDao.deleteModel(id)

    // MCP & REST Connectors
    val mcpConnectors: Flow<List<McpConnectorEntity>> = mcpDao.observeConnectors()

    suspend fun getEnabledConnectorsSnapshot(): List<McpConnectorEntity> =
        mcpDao.getEnabledConnectorsSnapshot()

    suspend fun saveConnector(connector: McpConnectorEntity): Long =
        mcpDao.insertConnector(connector)

    suspend fun updateConnector(connector: McpConnectorEntity) = mcpDao.updateConnector(connector)

    suspend fun deleteConnector(id: Long) = mcpDao.deleteConnector(id)

    // Saved Prompt Templates (Offline Room-backed)
    val promptTemplates: Flow<List<PromptTemplateEntity>> = promptTemplateDao.observeTemplates()

    suspend fun getAllTemplatesSnapshot(): List<PromptTemplateEntity> =
        promptTemplateDao.getAllTemplatesSnapshot()

    suspend fun savePromptTemplate(title: String, category: String, content: String): Long {
        val now = System.currentTimeMillis()
        return promptTemplateDao.insertTemplate(
            PromptTemplateEntity(
                title = title.trim(),
                category = category.trim().ifBlank { "Custom" },
                content = content.trim(),
                isPreset = false,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updatePromptTemplate(template: PromptTemplateEntity, title: String, category: String, content: String) {
        promptTemplateDao.updateTemplate(
            template.copy(
                title = title.trim(),
                category = category.trim().ifBlank { "Custom" },
                content = content.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePromptTemplate(id: Long) = promptTemplateDao.deleteTemplateById(id)

    suspend fun restoreStarterPromptTemplates() {
        promptTemplateDao.deleteAllPresets()
        promptTemplateDao.insertTemplates(defaultPromptTemplates())
    }

    suspend fun mergeCloudPromptTemplates(cloudTemplates: List<CloudPromptTemplate>): Int {
        val existingByKey = promptTemplateDao.getAllTemplatesSnapshot()
            .associateBy { "${it.category.trim().lowercase()}::${it.title.trim().lowercase()}" }
            .toMutableMap()
        var mergedCount = 0
        cloudTemplates.forEach { cloud ->
            if (cloud.isPreset) return@forEach
            val cleanCategory = FirestoreCloudSchema.sanitizeTemplateCategory(cloud.category)
            val cleanTitle = cloud.title.trim().take(64)
            val cleanContent = cloud.content.trim().take(2500)
            if (cleanTitle.isBlank() || cleanContent.isBlank()) return@forEach
            val key = "${cleanCategory.lowercase()}::${cleanTitle.lowercase()}"
            val existing = existingByKey[key]
            val now = System.currentTimeMillis()
            if (existing == null) {
                val created = PromptTemplateEntity(
                    cloudDocumentId = cloud.id,
                    title = cleanTitle,
                    category = cleanCategory,
                    content = cleanContent,
                    isPreset = false,
                    createdAt = now,
                    updatedAt = now
                )
                val insertedId = promptTemplateDao.insertTemplate(created)
                existingByKey[key] = created.copy(id = insertedId)
                mergedCount++
            } else if (
                !existing.isPreset &&
                (
                    existing.content != cleanContent ||
                    existing.category != cleanCategory ||
                    (cloud.id.isNotBlank() && existing.cloudDocumentId != cloud.id)
                )
            ) {
                val updated = existing.copy(
                    cloudDocumentId = cloud.id.ifBlank { existing.cloudDocumentId },
                    category = cleanCategory,
                    content = cleanContent,
                    updatedAt = now
                )
                promptTemplateDao.updateTemplate(updated)
                existingByKey[key] = updated
                mergedCount++
            }
        }
        return mergedCount
    }

    suspend fun ensureDefaultSeedData() {
        ensureUserPreferencesRow()
        if (chatDao.countThreads("guest") == 0) {
            chatDao.insertThread(ChatThreadEntity(title = "Welcome", accountHandle = "guest"))
        }
        if (promptTemplateDao.countTemplates() == 0) {
            promptTemplateDao.insertTemplates(defaultPromptTemplates())
        }
        if (ggufDao.countModels() == 0) {
            ggufDao.insertModel(
                GgufModelEntity(
                    name = com.example.domain.IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_FILENAME,
                    fileUri = com.example.domain.IcynigmaDefaults.DEFAULT_HF_HERETIC_GGUF_URL,
                    sizeLabel = "3.56 GB (HF Uncensored Q6_K Default)",
                    quantization = "Q6_K",
                    isConfiguredDefault = true
                )
            )
        }
        if (mcpDao.countConnectors() == 0) {
            mcpDao.insertConnector(
                McpConnectorEntity(
                    name = "Personal Memory MCP (Optional)",
                    endpointUrl = "http://127.0.0.1:3001/mcp/memory",
                    connectorType = "MCP_HTTP",
                    discoveredTools = "personal_memory_query, vault_fact_sync",
                    isEnabled = false,
                    lastStatus = "Optional • Local Vault runs natively without MCP",
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
            mcpDao.insertConnector(
                McpConnectorEntity(
                    name = "Ollama Bridge MCP (Optional)",
                    endpointUrl = "http://127.0.0.1:11434/mcp",
                    connectorType = "MCP_HTTP",
                    discoveredTools = "ollama_model_probe, list_local_tags",
                    isEnabled = false,
                    lastStatus = "Optional • Disabled (native llama.cpp default)",
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
            mcpDao.insertConnector(
                McpConnectorEntity(
                    name = "Web Search & Scraper MCP",
                    endpointUrl = "https://mcp.icynigma.ai/web-search",
                    connectorType = "REST_WEBHOOK",
                    discoveredTools = "web_search_duckduckgo, jina_reader_extract",
                    isEnabled = false,
                    lastStatus = "Standby (Ready)",
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
        }
    }

    companion object {
        val templateCategories = listOf("All", "Coding", "Writing", "Strategy", "Creative", "Custom")

        fun normalizeAccountHandle(accountHandle: String): String =
            accountHandle.trim().lowercase(Locale.US).ifBlank { "guest" }

        fun defaultPromptTemplates(now: Long = System.currentTimeMillis()): List<PromptTemplateEntity> = listOf(
            PromptTemplateEntity(
                title = "Debug Root Cause",
                category = "Coding",
                content = "Find the root cause of this bug, explain it plainly, and give me the smallest clean fix:\n\n[paste code or error]",
                isPreset = true,
                createdAt = now,
                updatedAt = now
            ),
            PromptTemplateEntity(
                title = "Code Review Checklist",
                category = "Coding",
                content = "Review this code for bugs, security risks, edge cases, and readability improvements. Prioritize actionable fixes:\n\n[paste snippet]",
                isPreset = true,
                createdAt = now - 1000L,
                updatedAt = now - 1000L
            ),
            PromptTemplateEntity(
                title = "Sharpen & Rewrite",
                category = "Writing",
                content = "Rewrite the text below so it is sharper, clearer, and more natural while keeping my voice and meaning:\n\n[paste draft]",
                isPreset = true,
                createdAt = now - 2000L,
                updatedAt = now - 2000L
            ),
            PromptTemplateEntity(
                title = "Pros, Cons & Decision",
                category = "Strategy",
                content = "Help me decide between [option A] and [option B]. Compare real trade-offs, hidden risks, and give a clear recommendation.",
                isPreset = true,
                createdAt = now - 3000L,
                updatedAt = now - 3000L
            ),
            PromptTemplateEntity(
                title = "Explain Like a Mentor",
                category = "Strategy",
                content = "Explain [topic] step by step from first principles using a vivid everyday analogy, then give me one practical takeaway.",
                isPreset = true,
                createdAt = now - 4000L,
                updatedAt = now - 4000L
            ),
            PromptTemplateEntity(
                title = "Wild Idea Generator",
                category = "Creative",
                content = "Give me 5 original, bold concepts for [project or story idea] that avoid clichés and stand out immediately.",
                isPreset = true,
                createdAt = now - 5000L,
                updatedAt = now - 5000L
            )
        )
    }
}
