package com.example.data.local

import kotlinx.coroutines.flow.Flow

class IcynigmaRepository(private val db: IcynigmaDatabase) {
    private val accountDao = db.imeAccountDao()
    private val chatDao = db.chatDao()
    private val memoryDao = db.memoryDao()
    private val sessionMemoryDao = db.aiSessionMemoryDao()
    private val userPreferencesDao = db.userPreferencesDao()
    private val ggufDao = db.ggufDao()
    private val mcpDao = db.mcpDao()

    // IME Account (Local Room profile)
    val activeAccount: Flow<ImeAccountEntity?> = accountDao.observeActiveAccount()
    val allAccounts: Flow<List<ImeAccountEntity>> = accountDao.observeAllAccounts()

    suspend fun signInOrCreateAccount(handle: String, displayName: String, avatarId: Int) {
        accountDao.signOutAll()
        accountDao.insertAccount(
            ImeAccountEntity(
                handle = handle.trim().lowercase().ifEmpty { "inomokgoko" },
                displayName = displayName.trim().ifEmpty { "IME Operative" },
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
    val threads: Flow<List<ChatThreadEntity>> = chatDao.observeThreads()

    fun observeMessages(threadId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(threadId)

    suspend fun getMessagesSnapshot(threadId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesSnapshot(threadId)

    suspend fun createThread(title: String = "New R.I Session"): Long =
        chatDao.insertThread(ChatThreadEntity(title = title))

    suspend fun renameThread(threadId: Long, title: String) {
        chatDao.updateThread(threadId, title, System.currentTimeMillis())
    }

    suspend fun deleteThread(threadId: Long) {
        sessionMemoryDao.deleteMemoriesForThread(threadId)
        chatDao.deleteMessagesForThread(threadId)
        chatDao.deleteThread(threadId)
    }

    suspend fun insertMessage(message: ChatMessageEntity): Long =
        chatDao.insertMessage(message)

    suspend fun updateMessage(id: Long, content: String, providerTag: String?, toolTrace: String?) {
        chatDao.updateMessageContent(id, content, providerTag, toolTrace)
    }

    // Persistent Memory Facts (The Vault)
    val memoryFacts: Flow<List<MemoryFactEntity>> = memoryDao.observeAllFacts()

    suspend fun getPinnedFactsSnapshot(): List<MemoryFactEntity> =
        memoryDao.getPinnedFactsSnapshot()

    /**
     * The Vault smart recall: ranks stored facts + session memories by keyword overlap with the
     * user prompt and injects only the Top 5 most relevant memories so small/local models stay sharp.
     */
    suspend fun getTopRelevantVaultMemories(
        query: String,
        threadId: Long,
        limit: Int = 5
    ): List<String> {
        val allFacts = memoryDao.getPinnedFactsSnapshot()
        val sessions = sessionMemoryDao.getSessionMemoriesForPrompt(threadId)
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
                    line = "[Vault #${fact.id} | ${fact.category}] ${fact.title}: ${fact.content}",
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

    // AI Session Memories (Room-backed session summaries & context snapshots)
    val allSessionMemories: Flow<List<AiSessionMemoryEntity>> =
        sessionMemoryDao.observeAllSessionMemories()

    fun observeSessionMemoriesForThread(threadId: Long): Flow<List<AiSessionMemoryEntity>> =
        sessionMemoryDao.observeMemoriesForThread(threadId)

    suspend fun getSessionMemoriesForPrompt(threadId: Long): List<AiSessionMemoryEntity> =
        sessionMemoryDao.getSessionMemoriesForPrompt(threadId)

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

    suspend fun addGgufModel(model: GgufModelEntity): Long = ggufDao.insertModel(model)

    suspend fun setDefaultGguf(id: Long) = ggufDao.setDefaultModel(id)

    suspend fun deleteGguf(id: Long) = ggufDao.deleteModel(id)

    // MCP & REST Connectors
    val mcpConnectors: Flow<List<McpConnectorEntity>> = mcpDao.observeConnectors()

    suspend fun getEnabledConnectorsSnapshot(): List<McpConnectorEntity> =
        mcpDao.getEnabledConnectorsSnapshot()

    suspend fun saveConnector(connector: McpConnectorEntity): Long =
        mcpDao.insertConnector(connector)

    suspend fun updateConnector(connector: McpConnectorEntity) = mcpDao.updateConnector(connector)

    suspend fun deleteConnector(id: Long) = mcpDao.deleteConnector(id)

    suspend fun ensureDefaultSeedData() {
        ensureUserPreferencesRow()
        if (chatDao.countThreads() == 0) {
            val tid = chatDao.insertThread(ChatThreadEntity(title = "R.I Command Session"))
            sessionMemoryDao.insertOrUpdateMemory(
                AiSessionMemoryEntity(
                    threadId = tid,
                    sessionTitle = "R.I Command Session",
                    memoryKey = "boot_context",
                    summary = "Initialized R.I Command Session with inomokgoko/icynigma.ai primary routing and December 2026 temporal anchor.",
                    contextTags = "boot,routing,inomokgoko,2026",
                    importanceScore = 4,
                    isPinned = true
                )
            )
        }
        if (memoryDao.countFacts() == 0) {
            memoryDao.insertFact(
                MemoryFactEntity(
                    category = "Profile",
                    title = "Iconic Media Entertainment (IME) • Iconic.ice",
                    content = "Icynigma.ai [R.I] Systems v2.1 FROSTBITE — built by Inolofatseng Mokgoko (Iconic.ice). Intelligence, gone rogue.",
                    isPinned = true
                )
            )
        }
        if (ggufDao.countModels() == 0) {
            ggufDao.insertModel(
                GgufModelEntity(
                    name = "inomokgoko-icynigma.ai-q4_k_m.gguf",
                    fileUri = "loci://inomokgoko/icynigma.ai",
                    sizeLabel = "2.1 GB (inomokgoko Default)",
                    quantization = "Q4_K_M",
                    isConfiguredDefault = true
                )
            )
        }
        if (mcpDao.countConnectors() == 0) {
            mcpDao.insertConnector(
                McpConnectorEntity(
                    name = "Icynigma Graphify Memory MCP",
                    endpointUrl = "http://127.0.0.1:3001/mcp/graphify",
                    connectorType = "MCP_HTTP",
                    discoveredTools = "graphify_memory_query, vault_fact_sync",
                    isEnabled = true,
                    lastStatus = "Active (Streaming Telemetry)",
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
            mcpDao.insertConnector(
                McpConnectorEntity(
                    name = "Ollama Model Discovery MCP",
                    endpointUrl = "http://127.0.0.1:11434/mcp",
                    connectorType = "MCP_HTTP",
                    discoveredTools = "ollama_model_probe, list_local_tags",
                    isEnabled = true,
                    lastStatus = "Active (Streaming Telemetry)",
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
}
