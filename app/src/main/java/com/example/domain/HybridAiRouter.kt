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
import com.example.data.local.LociLocalModelManager
import com.example.data.local.LociRuntimeState
import com.example.data.remote.FreeCloudLlmClient
import com.example.data.remote.GeminiFallbackClient
import com.example.data.remote.OllamaChatTurn
import com.example.data.remote.OllamaClient
import com.example.data.remote.RogueWorkspaceManager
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
    private val rogueWorkspace: RogueWorkspaceManager,
    private val lociModelManager: LociLocalModelManager
) {
    private val offlineAgentEngine = LocalOfflineAgentEngine(repository, rogueWorkspace)

    fun streamAssistantResponse(
        threadId: Long,
        userPrompt: String,
        history: List<ChatMessageEntity>,
        attachment: PendingAttachment?,
        prefs: AppPreferences,
        isImeSignedIn: Boolean,
        forceWebSearch: Boolean,
        preferGeminiVision: Boolean = false,
        lockedCrew: CrewMember? = null,
        stickyCrew: CrewMember? = null,
        isFullDuplexVoiceMode: Boolean = false,
        forceOfflineMode: Boolean = false
    ): Flow<StreamRoutingEvent> = flow {
        val toolNotes = mutableListOf<String>()
        val traceLines = mutableListOf<String>()
        val isOnline = !forceOfflineMode && isInternetAvailable(context)
        val lociState = lociModelManager.runtimeState.value
        if (!isOnline) {
            traceLines.add("Offline Mode • Loci (${lociState.loadedModelId})")
        }

        // 1. Live Web Search / URL Reader when requested or explicitly triggered (skip cleanly when offline)
        val urlRegex = Regex("https?://\\S+")
        val matchedUrl = urlRegex.find(userPrompt)?.value
        val shouldSearch = forceWebSearch ||
            (prefs.webSearchEnabled && shouldTriggerAutoSearch(userPrompt))

        if (matchedUrl != null && prefs.webSearchEnabled) {
            if (isOnline) {
                val pageRes = webAndMcpClient.readWebpage(matchedUrl)
                pageRes.onSuccess { markdown ->
                    toolNotes.add("Live Webpage Reader ($matchedUrl):\n$markdown")
                    traceLines.add("Web Reader: $matchedUrl")
                }.onFailure { err ->
                    traceLines.add("Web Reader skipped (${err.message})")
                }
            } else {
                traceLines.add("Web Reader skipped (Offline)")
            }
        } else if (shouldSearch) {
            if (isOnline) {
                val searchQuery = userPrompt.removePrefix("@web").trim().take(200)
                val searchRes = webAndMcpClient.searchWeb(searchQuery)
                searchRes.onSuccess { results ->
                    toolNotes.add("Live 2026 Web Search Results for '$searchQuery':\n$results")
                    traceLines.add("Web Search: '$searchQuery'")
                }.onFailure { err ->
                    traceLines.add("Web Search unavailable (${err.message})")
                }
            } else {
                traceLines.add("Web Search skipped (Offline)")
            }
        }

        // 2. Enabled MCP / REST Connectors (signed-in IME users; allow localhost endpoints even offline)
        if (isImeSignedIn) {
            val enabledConnectors = repository.getEnabledConnectorsSnapshot()
            for (connector in enabledConnectors.take(2)) {
                val isLocalEndpoint = isLocalhostUrl(connector.endpointUrl)
                if (!isOnline && !isLocalEndpoint) {
                    traceLines.add("MCP ${connector.name} skipped (Offline)")
                    continue
                }
                val firstTool = connector.discoveredTools
                    .split(",")
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() } ?: "query"
                val callRes = webAndMcpClient.invokeMcpOrRest(
                    endpointUrl = connector.endpointUrl,
                    connectorType = connector.connectorType,
                    toolName = firstTool,
                    queryInput = userPrompt.take(400)
                )
                callRes.onSuccess { output ->
                    toolNotes.add("MCP Connector [${connector.name} / $firstTool]:\n$output")
                    traceLines.add("MCP: ${connector.name} -> $firstTool")
                }.onFailure { err ->
                    traceLines.add("MCP ${connector.name}: ${err.message}")
                }
            }
        }

        // 3. Sandboxed Rogue Workspace context if user mentions workspace/files/journal
        if (isImeSignedIn && (
                userPrompt.contains("rogue", true) ||
                    userPrompt.contains("workspace", true) ||
                    userPrompt.contains("journal", true)
                )
        ) {
            val files = rogueWorkspace.listFiles()
            if (files.isNotEmpty()) {
                val listing = files.take(15).joinToString("\n") { "- ${it.name} (${it.sizeBytes} bytes)" }
                toolNotes.add("Rogue-Core Workspace & Journal Files:\n$listing")
                traceLines.add("Rogue Workspace: ${files.size} files")
            }
        }

        // 4. Decode image early so Switchboard routes images straight to THE EYE
        var decodedBitmap: Bitmap? = null
        var imageBase64: String? = null
        if (attachment != null && attachment.isImage) {
            decodedBitmap = loadScaledBitmap(Uri.parse(attachment.uriString))
            if (decodedBitmap != null) {
                imageBase64 = bitmapToBase64Jpeg(decodedBitmap)
            }
        }

        // 5. v2.1 FROSTBITE Switchboard (5-Crew Sticky Auto-Routing)
        val decision = FrostbiteSwitchboard.route(
            prompt = userPrompt,
            hasImage = decodedBitmap != null,
            lockedCrew = lockedCrew,
            stickyCrew = stickyCrew
        )
        emit(StreamRoutingEvent.CrewSelected(decision.crew, decision.reason))
        traceLines.add("${decision.crew.codename}: ${decision.reason}")

        // 6. The Vault Smart Top-5 Keyword Memory Recall (signed-in IME users)
        val vaultMemories = if (isImeSignedIn) {
            repository.getTopRelevantVaultMemories(
                query = userPrompt,
                threadId = threadId,
                limit = 5
            )
        } else {
            emptyList()
        }
        if (vaultMemories.isNotEmpty()) {
            traceLines.add("Vault: ${vaultMemories.size} recalled")
        }

        if (traceLines.isNotEmpty()) {
            emit(StreamRoutingEvent.ToolTrace(traceLines.joinToString(" • ")))
        }

        val systemPrompt = buildSystemPrompt(
            crew = decision.crew,
            isImeSignedIn = isImeSignedIn,
            vaultMemories = vaultMemories,
            toolContext = toolNotes.joinToString("\n\n"),
            attachmentSnippet = attachment?.textSnippet,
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

        val cloudPresetSelected = findCloudPreset(prefs.selectedModelId)

        var streamedAnyToken = false
        var lastError: Throwable? = null

        // Direct CameraX -> Gemini Vision path when online & enabled; falls through gracefully to Local/Offline THE EYE
        if (decodedBitmap != null && preferGeminiVision && isOnline && prefs.geminiFallbackEnabled) {
            try {
                var activeModel = IcynigmaDefaults.DEFAULT_GEMINI_MODEL
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.GEMINI_CLOUD_FALLBACK,
                        "${CrewMember.EYE.codename} • $activeModel"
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
                lastError = e
                Log.w(TAG, "Gemini Vision failed, falling back locally: ${e.message}")
            }
        }

        // 7. Zero-URL Ollama v2.1 FROSTBITE Crew (Cloud API / Shared Host / LAN / Localhost)
        if (!streamedAnyToken && cloudPresetSelected == null && (!forceOfflineMode || prefs.ollamaAutoConnect || prefs.ollamaBaseUrl.isNotBlank())) {
            val discovery = runCatching {
                ollamaClient.resolveEndpointAndFetchTags(
                    context = context,
                    customOverrideUrl = prefs.ollamaBaseUrl,
                    autoConnectEnabled = prefs.ollamaAutoConnect,
                    allowCloudEndpoints = isOnline
                )
            }.getOrNull()

            val activeEndpoint = discovery?.endpoint
            if (activeEndpoint != null) {
                val installedTags = discovery.models
                emit(StreamRoutingEvent.ToolTrace("Ollama Auto-Route: ${activeEndpoint.sourceLabel}"))

                val candidateQueue = buildOllamaCandidateQueue(
                    decision = decision,
                    prefs = prefs,
                    installedTags = installedTags,
                    hasImage = decodedBitmap != null
                )

                val triedModels = mutableSetOf<String>()
                for ((idx, candidateModel) in candidateQueue.withIndex()) {
                    val normalized = candidateModel.lowercase(Locale.US)
                    if (!triedModels.add(normalized)) continue // loop guard

                    val origin = if (idx == 0) RouteOrigin.OLLAMA_PRIMARY else RouteOrigin.OLLAMA_QWEN_FALLBACK
                    try {
                        emit(
                            StreamRoutingEvent.RouteSelected(
                                origin,
                                "${decision.crew.codename} • ${activeEndpoint.sourceLabel} • $candidateModel"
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
                        lastError = e
                        if (isConnectionUnreachable(e)) {
                            break
                        }
                        Log.w(TAG, "Ollama candidate ($candidateModel on ${activeEndpoint.sourceLabel}) failed: ${e.message}")
                    }
                }
            }
        }

        // 8. Cloud Free Open-Weight LLM Tier (when online & selected or configured with free API key)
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
            try {
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.FREE_CLOUD_OPEN,
                        "${decision.crew.codename} • $modelId"
                    )
                )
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
                lastError = e
                Log.w(TAG, "Free Cloud Open LLM ($modelId) failed: ${e.message}")
            }
        }

        // 9. Cloud Free-Tier Gemini via Firebase AI Logic (gemini-3.8-flash -> gemini-3.5-flash-lite fallback)
        if (isOnline && !streamedAnyToken && (prefs.geminiFallbackEnabled || cloudPresetSelected?.provider == CloudLlmProvider.FIREBASE_GEMINI)) {
            val desiredGemini = when {
                cloudPresetSelected?.provider == CloudLlmProvider.FIREBASE_GEMINI -> cloudPresetSelected.id
                prefs.preferredCloudModel.startsWith("gemini-", ignoreCase = true) -> prefs.preferredCloudModel
                else -> IcynigmaDefaults.DEFAULT_GEMINI_MODEL
            }
            try {
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.GEMINI_CLOUD_FALLBACK,
                        "${decision.crew.codename} • $desiredGemini"
                    )
                )
                geminiClient.streamGenerate(
                    systemPrompt = systemPrompt,
                    historyTurns = turns.drop(1).dropLast(1),
                    userPrompt = effectiveUserPrompt,
                    bitmaps = listOfNotNull(decodedBitmap),
                    preferredModelName = desiredGemini,
                    onModelSwitched = { switched ->
                        Log.i(TAG, "Switched Gemini fallback model to $switched")
                    }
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
                lastError = e
                Log.e(TAG, "Cloud Gemini Free Tier failed: ${e.message}")
            }
        }

        // 10. Zero-Key Pollinations Free Open-Weight Cloud Safety Net (when online)
        if (isOnline && !streamedAnyToken && decodedBitmap == null &&
            cloudPresetSelected?.provider != CloudLlmProvider.POLLINATIONS_FREE
        ) {
            try {
                emit(
                    StreamRoutingEvent.RouteSelected(
                        RouteOrigin.FREE_CLOUD_OPEN,
                        "${decision.crew.codename} • pollinations/openai"
                    )
                )
                freeCloudLlmClient.streamChatCompletion(
                    provider = CloudLlmProvider.POLLINATIONS_FREE,
                    modelId = "pollinations/openai",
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
                Log.w(TAG, "Final zero-key cloud fallback failed: ${e.message}")
                if (lastError == null) lastError = e
            }
        }

        // 11. Loci Offline Local AI Agent (100% Offline Guarantee using inomokgoko/* local core + tools)
        if (!streamedAnyToken) {
            emit(
                StreamRoutingEvent.RouteSelected(
                    RouteOrigin.LOCAL_OFFLINE_AGENT,
                    "${decision.crew.codename} • ${lociState.loadedModelLabel}"
                )
            )
            offlineAgentEngine.streamOfflineAgentResponse(
                crew = decision.crew,
                userPrompt = userPrompt,
                lociState = lociState,
                vaultMemories = vaultMemories,
                attachment = attachment,
                isImeSignedIn = isImeSignedIn,
                isFullDuplexVoiceMode = isFullDuplexVoiceMode
            ).collect { chunk ->
                streamedAnyToken = true
                emit(StreamRoutingEvent.Token(chunk))
            }
            emit(StreamRoutingEvent.Completed)
            return@flow
        }
    }

    /**
     * The Council (/council <question>):
     * Collects concise independent perspectives from 2-4 crew minds (Oracle + Rogue + Forge/Pulse),
     * deduplicates fallback models so no duplicate backend runs twice unnecessarily, and lets
     * THE ORACLE synthesize a single combined answer highlighting disagreements.
     */
    fun streamCouncilResponse(
        threadId: Long,
        question: String,
        attachment: PendingAttachment?,
        prefs: AppPreferences,
        isImeSignedIn: Boolean,
        forceOfflineMode: Boolean = false
    ): Flow<StreamRoutingEvent> = flow {
        val isOnline = !forceOfflineMode && isInternetAvailable(context)
        val lociState = lociModelManager.runtimeState.value
        val decodedBitmap = if (attachment != null && attachment.isImage) {
            loadScaledBitmap(Uri.parse(attachment.uriString))
        } else {
            null
        }
        val councilMembers = FrostbiteSwitchboard.selectCouncilMembers(
            question = question,
            hasImage = decodedBitmap != null
        )
        emit(StreamRoutingEvent.CrewSelected(CrewMember.ORACLE, "Council (${councilMembers.joinToString { it.codename }})"))
        emit(
            StreamRoutingEvent.ToolTrace(
                if (isOnline) {
                    "THE COUNCIL • Convening ${councilMembers.joinToString(" + ") { it.codename }}"
                } else {
                    "THE COUNCIL (Offline Loci) • ${councilMembers.joinToString(" + ") { it.codename }}"
                }
            )
        )

        val vaultMemories = if (isImeSignedIn) {
            repository.getTopRelevantVaultMemories(query = question, threadId = threadId, limit = 5)
        } else {
            emptyList()
        }

        val ollamaDiscovery = runCatching {
            ollamaClient.resolveEndpointAndFetchTags(
                context = context,
                customOverrideUrl = prefs.ollamaBaseUrl,
                autoConnectEnabled = prefs.ollamaAutoConnect,
                allowCloudEndpoints = isOnline
            )
        }.getOrNull()
        val activeOllamaEndpoint = ollamaDiscovery?.endpoint
        val installedTags = ollamaDiscovery?.models.orEmpty()

        val opinions = linkedMapOf<CrewMember, String>()
        for (member in councilMembers) {
            emit(StreamRoutingEvent.Token("### ${member.codename}\n"))
            val memberPrompt = buildSystemPrompt(
                crew = member,
                isImeSignedIn = isImeSignedIn,
                vaultMemories = vaultMemories,
                toolContext = "",
                attachmentSnippet = attachment?.textSnippet
            ) + "\nCouncil Mode: Give your sharp, focused perspective in 2-4 concise sentences or bullets."

            val memberBuffer = StringBuilder()
            val modelLabel = querySingleBackend(
                crew = member,
                systemPrompt = memberPrompt,
                userPrompt = question,
                bitmap = if (member == CrewMember.EYE) decodedBitmap else null,
                activeOllamaEndpoint = activeOllamaEndpoint,
                installedTags = installedTags,
                isOnline = isOnline,
                lociState = lociState,
                vaultMemories = vaultMemories,
                attachment = attachment,
                isImeSignedIn = isImeSignedIn,
                onChunk = { chunk ->
                    memberBuffer.append(chunk)
                    emit(StreamRoutingEvent.Token(chunk))
                }
            )
            val routeOrigin = if (modelLabel.contains("Loci Offline", ignoreCase = true)) {
                RouteOrigin.LOCAL_OFFLINE_AGENT
            } else {
                RouteOrigin.TOOL_BRIDGE
            }
            emit(StreamRoutingEvent.RouteSelected(routeOrigin, "COUNCIL • ${member.codename} ($modelLabel)"))
            opinions[member] = memberBuffer.toString().ifBlank { "No response." }
            emit(StreamRoutingEvent.Token("\n\n"))
        }

        // Final Synthesis by THE ORACLE highlighting consensus and disagreements
        emit(StreamRoutingEvent.Token("---\n### THE ORACLE — COUNCIL SYNTHESIS\n"))
        val synthesisInput = buildString {
            appendLine("Original question: $question")
            appendLine("\nCrew responses:")
            opinions.forEach { (member, reply) ->
                appendLine("[${member.codename}]: $reply")
            }
            appendLine("\nSynthesize one clear unified recommendation and explicitly list any points where crew members disagreed.")
        }
        val synthesisPrompt = buildSystemPrompt(
            crew = CrewMember.ORACLE,
            isImeSignedIn = isImeSignedIn,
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
            isOnline = isOnline,
            lociState = lociState,
            vaultMemories = vaultMemories,
            attachment = null,
            isImeSignedIn = isImeSignedIn,
            onChunk = { chunk -> emit(StreamRoutingEvent.Token(chunk)) }
        )
        val synthOrigin = if (synthModel.contains("Loci Offline", ignoreCase = true)) {
            RouteOrigin.LOCAL_OFFLINE_AGENT
        } else {
            RouteOrigin.GEMINI_CLOUD_FALLBACK
        }
        emit(StreamRoutingEvent.RouteSelected(synthOrigin, "COUNCIL SYNTHESIS • $synthModel"))
        emit(StreamRoutingEvent.Completed)
    }

    private suspend fun querySingleBackend(
        crew: CrewMember,
        systemPrompt: String,
        userPrompt: String,
        bitmap: Bitmap?,
        activeOllamaEndpoint: OllamaEndpointTarget?,
        installedTags: List<OllamaModelInfo>,
        isOnline: Boolean,
        lociState: LociRuntimeState,
        vaultMemories: List<String>,
        attachment: PendingAttachment?,
        isImeSignedIn: Boolean,
        onChunk: suspend (String) -> Unit
    ): String {
        val turns = listOf(
            OllamaChatTurn("system", systemPrompt),
            OllamaChatTurn("user", userPrompt)
        )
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
            if (streamed) return "$matchingOllama (${activeOllamaEndpoint.sourceLabel})"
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

        // Offline / Fallback: Loci Local AI Agent response so Council always delivers full crew perspectives + synthesis
        val offlineReply = offlineAgentEngine.executeOfflineAgentTurn(
            crew = crew,
            userPrompt = userPrompt,
            lociState = lociState,
            vaultMemories = vaultMemories,
            attachment = attachment,
            isImeSignedIn = isImeSignedIn,
            isFullDuplexVoiceMode = false
        )
        onChunk(offlineReply)
        return "${lociState.loadedModelId} (Loci Offline)"
    }

    private fun buildOllamaCandidateQueue(
        decision: SwitchboardRouteDecision,
        prefs: AppPreferences,
        installedTags: List<OllamaModelInfo>,
        hasImage: Boolean
    ): List<String> {
        val crewFallbackChain = FrostbiteSwitchboard.fallbackChainFor(decision.crew)
        val installedNames = installedTags.map { it.name }
        val candidates = mutableListOf<String>()

        // If user selected a specific local Ollama model explicitly (not default primary), try it first
        val customPrimary = prefs.selectedModelId
        if (!customPrimary.equals(IcynigmaDefaults.DEFAULT_PRIMARY_MODEL, true) &&
            findCloudPreset(customPrimary) == null
        ) {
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

        // Always include creator flagship + configured Ollama fallback + other installed free models
        candidates.add(IcynigmaDefaults.DEFAULT_PRIMARY_MODEL)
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
        if (selectedPreset != null && selectedPreset.provider != CloudLlmProvider.FIREBASE_GEMINI) {
            val key = when (selectedPreset.provider) {
                CloudLlmProvider.OPENROUTER_FREE -> prefs.openRouterApiKey
                CloudLlmProvider.GROQ_FREE -> prefs.groqApiKey
                CloudLlmProvider.POLLINATIONS_FREE -> ""
                CloudLlmProvider.FIREBASE_GEMINI -> ""
            }
            if (!selectedPreset.requiresOptionalKey || key.isNotBlank()) {
                return Triple(selectedPreset.provider, selectedPreset.id, key)
            }
        }

        val prefCloud = findCloudPreset(prefs.preferredCloudModel)
        if (prefCloud != null && prefCloud.provider != CloudLlmProvider.FIREBASE_GEMINI) {
            val key = when (prefCloud.provider) {
                CloudLlmProvider.OPENROUTER_FREE -> prefs.openRouterApiKey
                CloudLlmProvider.GROQ_FREE -> prefs.groqApiKey
                CloudLlmProvider.POLLINATIONS_FREE -> ""
                CloudLlmProvider.FIREBASE_GEMINI -> ""
            }
            if (!prefCloud.requiresOptionalKey || key.isNotBlank()) {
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
        isImeSignedIn: Boolean,
        vaultMemories: List<String>,
        toolContext: String,
        attachmentSnippet: String?,
        isFullDuplexVoiceMode: Boolean = false
    ): String {
        val utcFormat = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val currentUtc = utcFormat.format(Date())
        return buildString {
            appendLine(crew.systemPersona)
            appendLine()
            appendLine(FrostbiteSwitchboard.coreGroundRules)
            appendLine()
            appendLine("Active System: Icynigma.ai [R.I] Systems — v2.1 FROSTBITE")
            appendLine("Current UTC Date/Time: $currentUtc.")
            appendLine("Account Mode: ${if (isImeSignedIn) "Signed-in IME Operative (Full Multimodal, Vault Memory, Council, Journal & MCP Tools)" else "Guest Mode (Text-only, 7,000-char limit)"}.")
            if (isFullDuplexVoiceMode) {
                appendLine()
                appendLine("ICYNIGMA FLOW FULL-DUPLEX VOICE MODE:")
                appendLine("- Respond in natural spoken conversational cadence (1 to 3 crisp sentences).")
                appendLine("- Never use markdown tables, bullet lists, asterisks, hashtags, or code fences unless explicitly asked.")
                appendLine("- Be sharp, warm, perceptive, and low-latency; if a live camera frame is attached, reference what you see naturally as a live face-to-face companion.")
            }
            if (vaultMemories.isNotEmpty()) {
                appendLine("\nThe Vault (Top ${vaultMemories.size} Relevant Persistent Memories):")
                vaultMemories.forEach { appendLine("- $it") }
            }
            if (toolContext.isNotBlank()) {
                appendLine("\nLive Tool & Web Context:")
                appendLine(toolContext)
            }
            if (!attachmentSnippet.isNullOrBlank()) {
                appendLine("\nUser attached a text document for analysis.")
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
