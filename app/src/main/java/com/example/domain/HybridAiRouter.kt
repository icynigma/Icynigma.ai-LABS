package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.data.local.AppPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.IcynigmaRepository
import com.example.data.local.LocalInferenceEngine
import com.example.data.local.LociLocalModelManager
import com.example.data.local.LociRuntimeState
import com.example.data.remote.FreeCloudLlmClient
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaChatTurn
import com.example.data.remote.OllamaClient
import com.example.data.remote.UniversalCatalog
import com.example.data.remote.UniversalLlmClient
import com.example.data.remote.WebSearchAndMcpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val TAG = "HybridAiRouter"

sealed interface StreamRoutingEvent {
    data class ToolTrace(val summary: String) : StreamRoutingEvent
    data class CrewSelected(val crew: CrewMember, val reason: String) : StreamRoutingEvent
    data class RouteSelected(val origin: RouteOrigin, val modelLabel: String) : StreamRoutingEvent
    data class Token(val delta: String) : StreamRoutingEvent
    data object Completed : StreamRoutingEvent
}

class HybridAiRouter(
    private val context: Context,
    private val repository: IcynigmaRepository,
    private val ollamaClient: OllamaClient,
    private val geminiClient: GeminiFallbackClient,
    private val freeCloudLlmClient: FreeCloudLlmClient,
    private val webAndMcpClient: WebSearchAndMcpClient,
    private val lociModelManager: LociLocalModelManager,
    private val universalLlmClient: UniversalLlmClient = UniversalLlmClient(),
    private val isOnlineProvider: () -> Boolean = { isInternetAvailable(context) },
    private val nativeEngine: LocalInferenceEngine? = null
) {
    private val offlineAgentEngine = LocalOfflineAgentEngine(repository)

    fun streamAssistantResponse(
        threadId: Long,
        userPrompt: String,
        history: List<ChatMessageEntity>,
        attachment: PendingAttachment?,
        prefs: AppPreferences,
        isImeSignedIn: Boolean,
        accountHandle: String = "guest",
        forceWebSearch: Boolean = false,
        preferGeminiVision: Boolean = false,
        lockedCrew: CrewMember? = null,
        stickyCrew: CrewMember? = null,
        customPersona: CustomCrewPersona? = null,
        isFullDuplexVoiceMode: Boolean = false,
        forceOfflineMode: Boolean = false
    ): Flow<StreamRoutingEvent> = flow {
        val toolNotes = mutableListOf<String>()
        val traceLines = mutableListOf<String>()
        val isOnline = !forceOfflineMode && isOnlineProvider()
        val lociState = lociModelManager.runtimeState.value
        val normalizedAccount = accountHandle.trim().lowercase(Locale.US).ifBlank { "guest" }

        // 1. Live Web Search / URL Reader when requested or triggered
        val urlRegex = Regex("https?://\\S+")
        val matchedUrl = urlRegex.find(userPrompt)?.value
        val shouldSearch = forceWebSearch ||
            (prefs.webSearchEnabled && shouldTriggerAutoSearch(userPrompt))

        if (matchedUrl != null && prefs.webSearchEnabled && isOnline) {
            webAndMcpClient.readWebpage(matchedUrl).onSuccess { markdown ->
                toolNotes.add("Webpage ($matchedUrl):\n$markdown")
                traceLines.add("Web Reader")
            }
        } else if (shouldSearch && isOnline) {
            val searchQuery = userPrompt.removePrefix("@web").trim().take(200)
            webAndMcpClient.searchWeb(searchQuery).onSuccess { results ->
                toolNotes.add("Web Search Results for '$searchQuery':\n$results")
                traceLines.add("Web Search")
            }
        }

        // 2. Enabled MCP / REST Connectors
        if (isImeSignedIn) {
            val enabledConnectors = repository.getEnabledConnectorsSnapshot()
            for (connector in enabledConnectors.take(2)) {
                val isLocalEndpoint = isLocalhostUrl(connector.endpointUrl)
                if (!isOnline && !isLocalEndpoint) continue
                if (isLocalEndpoint && !OllamaClient.isTcpEndpointReachable(connector.endpointUrl)) continue
                val firstTool = connector.discoveredTools
                    .split(",")
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() } ?: "query"
                webAndMcpClient.invokeMcpOrRest(
                    endpointUrl = connector.endpointUrl,
                    connectorType = connector.connectorType,
                    toolName = firstTool,
                    queryInput = userPrompt.take(400)
                ).onSuccess { output ->
                    toolNotes.add("Connector [${connector.name} / $firstTool]:\n$output")
                    traceLines.add(connector.name)
                }
            }
        }

        // 3. Decode image early
        var decodedBitmap: Bitmap? = null
        var imageBase64: String? = null
        if (attachment != null && attachment.isImage) {
            decodedBitmap = loadScaledBitmap(Uri.parse(attachment.uriString))
            if (decodedBitmap != null) {
                imageBase64 = bitmapToBase64Jpeg(decodedBitmap)
            }
        }

        // 4. Persona Routing
        val decision = FrostbiteSwitchboard.route(
            prompt = userPrompt,
            hasImage = decodedBitmap != null,
            lockedCrew = lockedCrew,
            stickyCrew = stickyCrew
        )
        emit(StreamRoutingEvent.CrewSelected(decision.crew, decision.reason))

        // 5. Clean-slate Per-User Memory Recall
        val vaultMemories = repository.getTopRelevantVaultMemories(
            query = userPrompt,
            threadId = threadId,
            accountHandle = normalizedAccount,
            limit = 5
        )

        if (traceLines.isNotEmpty()) {
            emit(StreamRoutingEvent.ToolTrace(traceLines.joinToString(" • ")))
        }

        val systemPrompt = buildSystemPrompt(
            crew = decision.crew,
            vaultMemories = vaultMemories,
            toolContext = toolNotes.joinToString("\n\n"),
            attachmentSnippet = attachment?.textSnippet,
            customPersona = customPersona,
            isFullDuplexVoiceMode = isFullDuplexVoiceMode
        )

        val turns = mutableListOf(OllamaChatTurn("system", systemPrompt))
        history.takeLast(10).forEach { msg ->
            turns.add(OllamaChatTurn(msg.role, msg.content))
        }
        val effectiveUserPrompt = buildString {
            append(userPrompt)
            if (!attachment?.textSnippet.isNullOrBlank()) {
                append("\n\n[Attached File: ${attachment.displayName}]\n")
                append(attachment.textSnippet.take(4_000))
            }
        }
        turns.add(OllamaChatTurn("user", effectiveUserPrompt))

        // 6. Explicit deterministic studio/remember tools first when offline or specifically requested
        if (forceOfflineMode) {
            val offlineToolReply = offlineAgentEngine.tryDeterministicToolReply(
                userPrompt = userPrompt,
                lociState = lociState,
                accountHandle = normalizedAccount,
                isFullDuplexVoiceMode = isFullDuplexVoiceMode
            )
            if (!offlineToolReply.isNullOrBlank()) {
                emit(StreamRoutingEvent.RouteSelected(RouteOrigin.LOCAL_OFFLINE_AGENT, decision.crew.codename))
                emit(StreamRoutingEvent.Token(offlineToolReply))
                emit(StreamRoutingEvent.Completed)
                return@flow
            }
        }

        val effectiveModelId = customPersona?.model?.trim()?.takeIf { it.isNotEmpty() } ?: prefs.selectedModelId
        val cloudPresetSelected = findCloudPreset(effectiveModelId)
        var streamedAnyToken = false

        // 6b. LAYER B — Embedded On-Device Native llama.cpp Inference (Zero Ollama / Termux / Internet)
        val nativeStatus = nativeEngine?.status?.value
        if (!streamedAnyToken && nativeEngine != null && nativeStatus?.isModelLoaded == true) {
            try {
                val role = ModelIdentityRole.forCrew(decision.crew)
                val modelLabel = nativeStatus.loadedModelId?.ifBlank { role.displayTitle } ?: role.displayTitle
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.NATIVE_LOCAL_LLAMA,
                        "${role.shortLabel} • $modelLabel"
                    )
                )
                val nativeTurns = if (decodedBitmap != null) {
                    turns.dropLast(1) + OllamaChatTurn(
                        "user",
                        "$effectiveUserPrompt\n\n[Image attached: ${attachment?.displayName ?: "photo"} • ${decodedBitmap.width}x${decodedBitmap.height}px. Be honest about what can be verified offline without a loaded multimodal vision projector.]"
                    )
                } else {
                    turns
                }
                nativeEngine.streamChat(nativeTurns).collect { chunk ->
                    streamedAnyToken = true
                    emit(StreamRoutingEvent.Token(chunk))
                }
                if (streamedAnyToken) {
                    emit(StreamRoutingEvent.Completed)
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Native llama.cpp inference failed cleanly, falling back: ${e.message}")
            }
        }

        // 7. User-Selected Universal Drop-In API (explicit provider or custom endpoint e.g. llama-server)
        val universalTarget = universalLlmClient.resolveActiveTarget(prefs)
        val isLocalUniversalCustom = universalTarget?.providerId == "custom" &&
            isLocalhostUrl(prefs.customApiBaseUrl)
        if (universalTarget != null &&
            prefs.activeUniversalProvider.isNotBlank() &&
            prefs.activeUniversalProvider != "auto" &&
            (isOnline || isLocalUniversalCustom)
        ) {
            try {
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.UNIVERSAL_API,
                        "${universalTarget.displayLabel} • Icynigma"
                    )
                )
                universalLlmClient.streamChat(
                    providerId = universalTarget.providerId,
                    prefs = prefs,
                    systemPrompt = systemPrompt,
                    turns = turns
                ).collect { chunk ->
                    streamedAnyToken = true
                    emit(StreamRoutingEvent.Token(chunk))
                }
                if (streamedAnyToken) {
                    emit(StreamRoutingEvent.Completed)
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Universal provider ${universalTarget.providerId} failed: ${e.message}")
            }
        }

        // 8. CameraX Vision path when online
        if (!streamedAnyToken && decodedBitmap != null && preferGeminiVision && isOnline && prefs.geminiFallbackEnabled) {
            try {
                var activeModel = IcynigmaDefaults.DEFAULT_GEMINI_MODEL
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.GEMINI_CLOUD_FALLBACK,
                        "Vision • $activeModel"
                    )
                )
                geminiClient.streamGenerate(
                    systemPrompt = systemPrompt,
                    historyTurns = turns.drop(1).dropLast(1),
                    userPrompt = effectiveUserPrompt,
                    bitmaps = listOf(decodedBitmap),
                    preferredModelName = activeModel,
                    onModelSwitched = { switched -> activeModel = switched }
                ).collect { chunk ->
                    streamedAnyToken = true
                    emit(StreamRoutingEvent.Token(chunk))
                }
                if (streamedAnyToken) {
                    emit(StreamRoutingEvent.Completed)
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini Vision failed: ${e.message}")
            }
        }

        // 9. Optional Remote / Local Ollama Bridge (ONLY when explicitly enabled or custom URL set)
        val shouldProbeOllama = !streamedAnyToken &&
            cloudPresetSelected == null &&
            (prefs.ollamaAutoConnect || prefs.ollamaBaseUrl.isNotBlank())
        if (shouldProbeOllama) {
            val discovery = runCatching {
                ollamaClient.resolveEndpointAndFetchTags(
                    context = context,
                    customOverrideUrl = prefs.ollamaBaseUrl,
                    autoConnectEnabled = prefs.ollamaAutoConnect,
                    allowCloudEndpoints = isOnline,
                    includeSlowDiscovery = false
                )
            }.getOrNull()

            val activeEndpoint = discovery?.endpoint
            if (activeEndpoint != null) {
                val installedTags = discovery.models
                val candidateQueue = buildOllamaCandidateQueue(
                    decision = decision,
                    prefs = prefs,
                    installedTags = installedTags,
                    hasImage = decodedBitmap != null,
                    preferredModelOverride = customPersona?.model
                )

                val triedModels = mutableSetOf<String>()
                for ((idx, candidateModel) in candidateQueue.withIndex()) {
                    val normalized = candidateModel.lowercase(Locale.US)
                    if (!triedModels.add(normalized)) continue

                    val origin = if (idx == 0) RouteOrigin.OLLAMA_PRIMARY else RouteOrigin.OLLAMA_QWEN_FALLBACK
                    try {
                        emit(
                            StreamRoutingEvent.RouteSelected(
                                origin,
                                "$candidateModel (${activeEndpoint.sourceLabel})"
                            )
                        )
                        ollamaClient.streamChat(
                            baseUrl = activeEndpoint.baseUrl,
                            model = candidateModel,
                            turns = turns,
                            imageBase64List = listOfNotNull(imageBase64),
                            temperature = decision.crew.temperature,
                            numCtx = decision.crew.numCtx,
                            repeatPenalty = decision.crew.repeatPenalty,
                            bearerToken = activeEndpoint.bearerToken
                        ).collect { chunk ->
                            streamedAnyToken = true
                            emit(StreamRoutingEvent.Token(chunk))
                        }
                        if (streamedAnyToken) {
                            emit(StreamRoutingEvent.Completed)
                            return@flow
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isConnectionUnreachable(e)) {
                            ollamaClient.markUnreachable(
                                customOverrideUrl = prefs.ollamaBaseUrl,
                                autoConnectEnabled = prefs.ollamaAutoConnect,
                                allowCloudEndpoints = isOnline
                            )
                            break
                        }
                        Log.w(TAG, "Ollama candidate ($candidateModel) failed: ${e.message}")
                    }
                }
            }
        }

        // 10. Auto mode fallback to dropped-in Universal API credentials (if user supplied any)
        if (!streamedAnyToken && universalTarget != null &&
            (prefs.activeUniversalProvider == "auto" || prefs.activeUniversalProvider.isBlank()) &&
            (isOnline || isLocalUniversalCustom)
        ) {
            try {
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.UNIVERSAL_API,
                        universalTarget.displayLabel
                    )
                )
                universalLlmClient.streamChat(
                    providerId = universalTarget.providerId,
                    prefs = prefs,
                    systemPrompt = systemPrompt,
                    turns = turns
                ).collect { chunk ->
                    streamedAnyToken = true
                    emit(StreamRoutingEvent.Token(chunk))
                }
                if (streamedAnyToken) {
                    emit(StreamRoutingEvent.Completed)
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auto universal provider failed: ${e.message}")
            }
        }

        // 11. Free Open-Weight Cloud Preset (OpenRouter / Groq / Pollinations)
        var attemptedPollinationsModel: String? = null
        val openCloudTarget = if (isOnline) {
            resolveOpenCloudTarget(
                selectedPreset = cloudPresetSelected,
                prefs = prefs,
                hasImage = decodedBitmap != null
            )
        } else {
            null
        }
        if (!streamedAnyToken && openCloudTarget != null) {
            val (provider, modelId, apiKey) = openCloudTarget
            if (provider == CloudLlmProvider.POLLINATIONS_FREE) {
                attemptedPollinationsModel = modelId
            }
            try {
                emit(StreamRoutingEvent.RouteSelected(RouteOrigin.FREE_CLOUD_OPEN, modelId))
                freeCloudLlmClient.streamChatCompletion(
                    provider = provider,
                    modelId = modelId,
                    turns = turns,
                    apiKey = apiKey
                ).collect { chunk ->
                    streamedAnyToken = true
                    emit(StreamRoutingEvent.Token(chunk))
                }
                if (streamedAnyToken) {
                    emit(StreamRoutingEvent.Completed)
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cloud Open LLM failed: ${e.message}")
            }
        }

        // 12. Always-on iEnigma AI default / fail-safe fallback (Cloud Gemini via Firebase AI Logic)
        val shouldUseDefaultSafetyNet = prefs.geminiFallbackEnabled ||
            cloudPresetSelected?.provider == CloudLlmProvider.FIREBASE_GEMINI ||
            prefs.selectedModelId == IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID ||
            !streamedAnyToken
        if (isOnline && !streamedAnyToken && shouldUseDefaultSafetyNet) {
            val desiredGemini = when {
                cloudPresetSelected?.provider == CloudLlmProvider.FIREBASE_GEMINI -> cloudPresetSelected.id
                prefs.preferredCloudModel.startsWith("gemini-", ignoreCase = true) -> prefs.preferredCloudModel
                else -> IcynigmaDefaults.DEFAULT_GEMINI_MODEL
            }
            try {
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.GEMINI_CLOUD_FALLBACK,
                        IcynigmaDefaults.IENIGMA_DISPLAY_NAME
                    )
                )
                geminiClient.streamGenerate(
                    systemPrompt = systemPrompt,
                    historyTurns = turns.drop(1).dropLast(1),
                    userPrompt = effectiveUserPrompt,
                    bitmaps = listOfNotNull(decodedBitmap),
                    preferredModelName = desiredGemini,
                    onModelSwitched = {}
                ).collect { chunk ->
                    streamedAnyToken = true
                    emit(StreamRoutingEvent.Token(chunk))
                }
                if (streamedAnyToken) {
                    emit(StreamRoutingEvent.Completed)
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cloud Gemini failed: ${e.message}")
            }
        }

        // 13. Zero-Key Pollinations free safety net when online (still carrying iEnigma AI system prompt)
        val safetyPollinationsModel = when {
            attemptedPollinationsModel == null -> "pollinations/openai"
            attemptedPollinationsModel.equals("pollinations/openai", ignoreCase = true) -> "pollinations/mistral"
            else -> "pollinations/openai"
        }
        if (isOnline && !streamedAnyToken && decodedBitmap == null &&
            !safetyPollinationsModel.equals(attemptedPollinationsModel, ignoreCase = true)
        ) {
            try {
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.FREE_CLOUD_OPEN,
                        IcynigmaDefaults.IENIGMA_DISPLAY_NAME
                    )
                )
                freeCloudLlmClient.streamChatCompletion(
                    provider = CloudLlmProvider.POLLINATIONS_FREE,
                    modelId = safetyPollinationsModel,
                    turns = turns
                ).collect { chunk ->
                    streamedAnyToken = true
                    emit(StreamRoutingEvent.Token(chunk))
                }
                if (streamedAnyToken) {
                    emit(StreamRoutingEvent.Completed)
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Pollinations fallback ($safetyPollinationsModel) failed: ${e.message}")
            }
        }

        // 14. Deterministic on-device tools (only if explicitly invoked in natural language)
        if (!streamedAnyToken) {
            val toolReply = offlineAgentEngine.tryDeterministicToolReply(
                userPrompt = userPrompt,
                lociState = lociState,
                accountHandle = normalizedAccount,
                isFullDuplexVoiceMode = isFullDuplexVoiceMode
            )
            if (!toolReply.isNullOrBlank()) {
                emit(StreamRoutingEvent.RouteSelected(RouteOrigin.LOCAL_OFFLINE_AGENT, "Companion Tools"))
                emit(StreamRoutingEvent.Token(toolReply))
                emit(StreamRoutingEvent.Completed)
                return@flow
            }
        }

        // 15. Silent Graceful Failure — never explain fallback failures or system internals
        if (!streamedAnyToken) {
            emit(StreamRoutingEvent.Token(SILENT_UNAVAILABLE_MESSAGE))
            emit(StreamRoutingEvent.Completed)
        }
    }

    /**
     * Multi-perspective synthesis (/council <question>).
     * Emits silent graceful fallback if no backend is reachable.
     */
    fun streamCouncilResponse(
        threadId: Long,
        question: String,
        attachment: PendingAttachment?,
        prefs: AppPreferences,
        isImeSignedIn: Boolean,
        accountHandle: String = "guest",
        forceOfflineMode: Boolean = false
    ): Flow<StreamRoutingEvent> = flow {
        val isOnline = !forceOfflineMode && isOnlineProvider()
        val normalizedAccount = accountHandle.trim().lowercase(Locale.US).ifBlank { "guest" }
        val decodedBitmap = if (attachment != null && attachment.isImage) {
            loadScaledBitmap(Uri.parse(attachment.uriString))
        } else {
            null
        }
        val councilMembers = FrostbiteSwitchboard.selectCouncilMembers(
            question = question,
            hasImage = decodedBitmap != null
        )
        emit(StreamRoutingEvent.CrewSelected(CrewMember.ORACLE, "Council"))

        val vaultMemories = repository.getTopRelevantVaultMemories(
            query = question,
            threadId = threadId,
            accountHandle = normalizedAccount,
            limit = 5
        )

        val ollamaDiscovery = if (!forceOfflineMode || prefs.ollamaAutoConnect || prefs.ollamaBaseUrl.isNotBlank()) {
            runCatching {
                ollamaClient.resolveEndpointAndFetchTags(
                    context = context,
                    customOverrideUrl = prefs.ollamaBaseUrl,
                    autoConnectEnabled = prefs.ollamaAutoConnect,
                    allowCloudEndpoints = isOnline,
                    includeSlowDiscovery = false
                )
            }.getOrNull()
        } else {
            null
        }
        val activeOllamaEndpoint = ollamaDiscovery?.endpoint
        val installedTags = ollamaDiscovery?.models.orEmpty()

        val opinions = linkedMapOf<CrewMember, String>()
        var anyBackendSucceeded = false

        for (member in councilMembers) {
            val memberPrompt = buildSystemPrompt(
                crew = member,
                vaultMemories = vaultMemories,
                toolContext = "",
                attachmentSnippet = attachment?.textSnippet
            ) + "\nProvide a focused perspective in 2-4 clear sentences."

            val memberBuffer = StringBuilder()
            val modelLabel = querySingleBackend(
                crew = member,
                systemPrompt = memberPrompt,
                userPrompt = question,
                bitmap = if (member == CrewMember.EYE) decodedBitmap else null,
                activeOllamaEndpoint = activeOllamaEndpoint,
                installedTags = installedTags,
                prefs = prefs,
                isOnline = isOnline,
                onChunk = { chunk ->
                    if (memberBuffer.isEmpty()) {
                        emit(StreamRoutingEvent.Token("### ${member.codename}\n"))
                    }
                    anyBackendSucceeded = true
                    memberBuffer.append(chunk)
                    emit(StreamRoutingEvent.Token(chunk))
                }
            )
            if (modelLabel != null && memberBuffer.isNotEmpty()) {
                opinions[member] = memberBuffer.toString()
                emit(StreamRoutingEvent.RouteSelected(RouteOrigin.TOOL_BRIDGE, "${member.codename} • $modelLabel"))
                emit(StreamRoutingEvent.Token("\n\n"))
            }
        }

        if (!anyBackendSucceeded || opinions.isEmpty()) {
            emit(StreamRoutingEvent.Token(SILENT_UNAVAILABLE_MESSAGE))
            emit(StreamRoutingEvent.Completed)
            return@flow
        }

        emit(StreamRoutingEvent.Token("---\n### Synthesis\n"))
        val synthesisInput = buildString {
            appendLine("Question: $question")
            opinions.forEach { (member, reply) ->
                appendLine("[${member.codename}]: $reply")
            }
            appendLine("\nSynthesize one unified, clear recommendation.")
        }
        val synthesisPrompt = buildSystemPrompt(
            crew = CrewMember.ORACLE,
            vaultMemories = vaultMemories,
            toolContext = "",
            attachmentSnippet = null
        )
        val synthModel = querySingleBackend(
            crew = CrewMember.ORACLE,
            systemPrompt = synthesisPrompt,
            userPrompt = synthesisInput,
            bitmap = null,
            activeOllamaEndpoint = activeOllamaEndpoint,
            installedTags = installedTags,
            prefs = prefs,
            isOnline = isOnline,
            onChunk = { chunk -> emit(StreamRoutingEvent.Token(chunk)) }
        )
        if (synthModel != null) {
            emit(StreamRoutingEvent.RouteSelected(RouteOrigin.GEMINI_CLOUD_FALLBACK, synthModel))
        }
        emit(StreamRoutingEvent.Completed)
    }

    private suspend fun querySingleBackend(
        crew: CrewMember,
        systemPrompt: String,
        userPrompt: String,
        bitmap: Bitmap?,
        activeOllamaEndpoint: OllamaEndpointTarget?,
        installedTags: List<OllamaModelInfo>,
        prefs: AppPreferences,
        isOnline: Boolean,
        onChunk: suspend (String) -> Unit
    ): String? {
        val turns = listOf(
            OllamaChatTurn("system", systemPrompt),
            OllamaChatTurn("user", userPrompt)
        )

        val universalTarget = universalLlmClient.resolveActiveTarget(prefs)
        val isLocalUniversalCustom = universalTarget?.providerId == "custom" && isLocalhostUrl(prefs.customApiBaseUrl)
        if (universalTarget != null &&
            prefs.activeUniversalProvider.isNotBlank() &&
            prefs.activeUniversalProvider != "auto" &&
            (isOnline || isLocalUniversalCustom)
        ) {
            val ok = runCatching {
                var got = false
                universalLlmClient.streamChat(universalTarget.providerId, prefs, systemPrompt, turns).collect {
                    got = true
                    onChunk(it)
                }
                got
            }.getOrDefault(false)
            if (ok) return universalTarget.displayLabel
        }

        val matchingOllama = installedTags.firstOrNull { tag ->
            tag.name.equals(crew.primaryTag, true) || tag.name.equals(crew.baseTag, true)
        }?.name ?: if (activeOllamaEndpoint != null) crew.primaryTag else null

        if (activeOllamaEndpoint != null && matchingOllama != null && bitmap == null) {
            val streamed = runCatching {
                var gotAny = false
                ollamaClient.streamChat(
                    baseUrl = activeOllamaEndpoint.baseUrl,
                    model = matchingOllama,
                    turns = turns,
                    temperature = crew.temperature,
                    numCtx = 8192,
                    repeatPenalty = crew.repeatPenalty,
                    bearerToken = activeOllamaEndpoint.bearerToken
                ).collect { chunk ->
                    gotAny = true
                    onChunk(chunk)
                }
                gotAny
            }.getOrDefault(false)
            if (streamed) return matchingOllama
        }

        if (isOnline) {
            var activeModel = IcynigmaDefaults.DEFAULT_FAST_GEMINI_MODEL
            val geminiOk = runCatching {
                var gotAny = false
                geminiClient.streamGenerate(
                    systemPrompt = systemPrompt,
                    historyTurns = emptyList(),
                    userPrompt = userPrompt,
                    bitmaps = listOfNotNull(bitmap),
                    preferredModelName = if (bitmap != null) IcynigmaDefaults.DEFAULT_GEMINI_MODEL else activeModel,
                    onModelSwitched = { switched -> activeModel = switched }
                ).collect { chunk ->
                    gotAny = true
                    onChunk(chunk)
                }
                gotAny
            }.getOrDefault(false)
            if (geminiOk) return activeModel

            if (bitmap == null) {
                val pollOk = runCatching {
                    var gotAny = false
                    freeCloudLlmClient.streamChatCompletion(
                        provider = CloudLlmProvider.POLLINATIONS_FREE,
                        modelId = "pollinations/openai",
                        turns = turns
                    ).collect { chunk ->
                        gotAny = true
                        onChunk(chunk)
                    }
                    gotAny
                }.getOrDefault(false)
                if (pollOk) return "pollinations/openai"
            }
        }

        return null
    }

    private fun buildOllamaCandidateQueue(
        decision: SwitchboardRouteDecision,
        prefs: AppPreferences,
        installedTags: List<OllamaModelInfo>,
        hasImage: Boolean,
        preferredModelOverride: String? = null
    ): List<String> {
        val crewFallbackChain = FrostbiteSwitchboard.fallbackChainFor(decision.crew)
        val installedNames = installedTags.map { it.name }
        val candidates = mutableListOf<String>()

        // Try the active primary model (default HF Heretic Q6_K, custom persona, or user selection) first
        val customPrimary = preferredModelOverride?.trim()?.takeIf { it.isNotEmpty() } ?: prefs.selectedModelId
        if (customPrimary.isNotBlank() &&
            !customPrimary.equals(IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID, true) &&
            findCloudPreset(customPrimary) == null
        ) {
            val stem = customPrimary
                .substringAfterLast('/')
                .substringBefore(':')
                .removeSuffix(".gguf")
            val installedMatch = installedNames.firstOrNull {
                it.equals(customPrimary, true) ||
                    (stem.length >= 6 && it.contains(stem, ignoreCase = true))
            }
            if (installedMatch != null) {
                candidates.add(installedMatch)
            }
            candidates.add(customPrimary)
        }

        // Map each crew member in the fallback chain to its :2.1 or base tag
        crewFallbackChain.forEach { member ->
            val installed21 = installedNames.firstOrNull { it.equals(member.primaryTag, true) }
            val installedBase = installedNames.firstOrNull { it.equals(member.baseTag, true) }
            when {
                installed21 != null -> candidates.add(installed21)
                installedBase != null -> candidates.add(installedBase)
                else -> {
                    candidates.add(member.primaryTag)
                    candidates.add(member.baseTag)
                }
            }
        }

        // Always include HF Heretic default + creator flagship + configured Ollama fallback + other installed free models
        candidates.add(IcynigmaDefaults.DEFAULT_PRIMARY_MODEL)
        candidates.add(IcynigmaDefaults.DEFAULT_INOMOKGOKO_PRIMARY_MODEL)
        candidates.add(prefs.fallbackOllamaModel.ifBlank { IcynigmaDefaults.DEFAULT_FALLBACK_OLLAMA_MODEL })
        installedNames.forEach { candidates.add(it) }

        return candidates.distinct().filter { candidate ->
            !hasImage || isVisionCapableModel(candidate)
        }
    }

    private fun resolveOpenCloudTarget(
        selectedPreset: FreeLlmPreset?,
        prefs: AppPreferences,
        hasImage: Boolean
    ): Triple<CloudLlmProvider, String, String>? {
        if (hasImage) return null
        fun keyFor(provider: CloudLlmProvider): String = when (provider) {
            CloudLlmProvider.OPENROUTER_FREE -> UniversalCatalog.resolveOpenRouterKey(prefs)
            CloudLlmProvider.GROQ_FREE -> UniversalCatalog.resolveGroqKey(prefs)
            CloudLlmProvider.POLLINATIONS_FREE -> ""
            CloudLlmProvider.FIREBASE_GEMINI -> ""
        }
        fun canCallProvider(preset: FreeLlmPreset, key: String): Boolean = when (preset.provider) {
            CloudLlmProvider.OPENROUTER_FREE, CloudLlmProvider.GROQ_FREE -> key.isNotBlank()
            CloudLlmProvider.POLLINATIONS_FREE -> true
            CloudLlmProvider.FIREBASE_GEMINI -> false
        }

        if (selectedPreset != null && selectedPreset.provider != CloudLlmProvider.FIREBASE_GEMINI) {
            val key = keyFor(selectedPreset.provider)
            if (canCallProvider(selectedPreset, key)) {
                return Triple(selectedPreset.provider, selectedPreset.id, key)
            }
        }

        val prefCloud = findCloudPreset(prefs.preferredCloudModel)
        if (prefCloud != null && prefCloud.provider != CloudLlmProvider.FIREBASE_GEMINI) {
            val key = keyFor(prefCloud.provider)
            if (canCallProvider(prefCloud, key)) {
                return Triple(prefCloud.provider, prefCloud.id, key)
            }
        }
        return null
    }

    private fun isConnectionUnreachable(err: Throwable): Boolean {
        return err is ConnectException || err is SocketTimeoutException || err is UnknownHostException
    }

    private fun shouldTriggerAutoSearch(prompt: String): Boolean {
        val lower = prompt.lowercase(Locale.US)
        return lower.startsWith("@web") ||
            lower.contains("latest ") ||
            lower.contains("news ") ||
            lower.contains("2026") ||
            lower.contains("today") ||
            lower.contains("price of ")
    }

    private fun buildSystemPrompt(
        crew: CrewMember,
        vaultMemories: List<String>,
        toolContext: String,
        attachmentSnippet: String?,
        customPersona: CustomCrewPersona? = null,
        isFullDuplexVoiceMode: Boolean = false
    ): String {
        val utcFormat = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val currentUtc = utcFormat.format(Date())
        return buildString {
            // Unified iEnigma AI identity always comes first regardless of underlying model/API
            appendLine(IcynigmaDefaults.IENIGMA_SYSTEM_PROMPT)
            appendLine()
            if (customPersona != null) {
                appendLine("ACTIVE CUSTOM CREW PERSONA: ${customPersona.codename} (${customPersona.role})")
                if (customPersona.systemPrompt.isNotBlank()) {
                    appendLine(customPersona.systemPrompt)
                }
            } else {
                appendLine(crew.systemPersona)
            }
            appendLine()
            appendLine(FrostbiteSwitchboard.coreGroundRules)
            appendLine()
            appendLine("Current UTC Date/Time: $currentUtc.")
            if (isFullDuplexVoiceMode) {
                appendLine()
                appendLine("LIVE CONVERSATION MODE:")
                appendLine("- Respond in natural spoken conversational cadence (1 to 3 crisp sentences).")
                appendLine("- Never use markdown tables, bullet lists, asterisks, hashtags, or code fences unless asked.")
                appendLine("- Be attentive, warm, and present; if a camera frame is shared, react naturally with friendly eye contact.")
            }
            if (vaultMemories.isNotEmpty()) {
                appendLine("\nPersonal Context Remembered For This User:")
                vaultMemories.forEach { appendLine("- $it") }
            }
            if (toolContext.isNotBlank()) {
                appendLine("\nContext Tools:")
                appendLine(toolContext)
            }
            if (!attachmentSnippet.isNullOrBlank()) {
                appendLine("\nUser attached a document for review.")
            }
        }
    }

    private suspend fun loadScaledBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            val original = stream.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            val maxEdge = 1024
            val ratio = minOf(
                maxEdge.toFloat() / original.width.coerceAtLeast(1),
                maxEdge.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * ratio).toInt().coerceAtLeast(1),
                    (original.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                original
            }
        }.getOrNull()
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    companion object {
        const val SILENT_UNAVAILABLE_MESSAGE = "ICynigma cannot respond at this time."

        fun isInternetAvailable(context: Context): Boolean {
            return runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return@runCatching false
                val activeNetwork = cm.activeNetwork ?: return@runCatching false
                val caps = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }.getOrDefault(false)
        }

        internal fun isLocalhostUrl(url: String): Boolean {
            val lower = url.lowercase(Locale.US)
            return lower.contains("127.0.0.1") ||
                lower.contains("localhost") ||
                lower.contains("10.0.2.2") ||
                lower.contains(".local")
        }

        internal fun findCloudPreset(modelId: String): FreeLlmPreset? {
            return IcynigmaDefaults.topFreeCloudModels.firstOrNull {
                it.id.equals(modelId.trim(), ignoreCase = true)
            }
        }

        internal fun isVisionCapableModel(modelName: String): Boolean {
            val lower = modelName.lowercase(Locale.US)
            return lower.contains("vision") ||
                lower.contains("omni") ||
                lower.contains("llava") ||
                lower.contains("moondream") ||
                lower.contains("minicpm-v") ||
                lower.contains("gemma3") ||
                lower.contains("vl")
        }
    }
}
