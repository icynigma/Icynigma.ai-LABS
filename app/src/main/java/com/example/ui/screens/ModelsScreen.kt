package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GgufModelEntity
import com.example.data.remote.UniversalCatalog
import com.example.domain.CrewMember
import com.example.domain.IcynigmaDefaults
import com.example.domain.LociModelStatus
import com.example.domain.ModelIdentityRole
import com.example.domain.OllamaModelInfo
import com.example.ui.AppUiState
import com.example.ui.base.adaptiveGridItems
import com.example.ui.base.adaptiveItemPair
import com.example.ui.components.ModelIdentityRoleCard
import com.example.ui.components.ThreeLayerReadinessCard
import com.example.ui.components.subtleNeonGlow
import com.example.ui.theme.LocalIcynigmaGlassTokens

@Composable
fun ModelsScreen(
    state: AppUiState,
    onScanOllama: () -> Unit,
    onSelectModel: (String) -> Unit,
    onPullOllamaModel: (String) -> Unit,
    onSelectPreferredCloudModel: (String) -> Unit,
    onSelectCrewLock: (CrewMember?) -> Unit,
    onOpenTerminal: () -> Unit = {},
    onToggleGeminiFallback: (Boolean) -> Unit,
    onImportGguf: (Uri) -> Unit,
    onSetDefaultGguf: (Long) -> Unit,
    onDeleteGguf: (Long) -> Unit,
    onLoadLociModel: (String) -> Unit = {},
    onDownloadLociModel: (String) -> Unit = {},
    onCancelLociDownload: () -> Unit = {},
    onDeleteLociModel: (String) -> Unit = {},
    onToggleForceOfflineMode: (Boolean) -> Unit = {},
    onRefreshReadiness: () -> Unit = {},
    onUnloadNativeModel: () -> Unit = {},
    onLoadRegisteredGguf: (GgufModelEntity) -> Unit = {},
    onVerifyRegisteredGguf: (GgufModelEntity) -> Unit = {},
    onUpdateGgufIdentityRole: (Long, ModelIdentityRole) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val surfaceColor = glassTokens.panelContainerColor
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val positiveColor = glassTokens.statusPositiveColor
    val warningColor = glassTokens.statusWarningColor
    val elevation = if (glassTokens.isLight) 4.dp else 1.dp

    val ggufPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onImportGguf) }
    )

    // Merge live discovered tags with core inomokgoko & top-rated free local open-weight models
    val discoveredNames = state.discoveredOllamaModels.map { it.name }.toSet()
    val mergedModels = buildList {
        addAll(state.discoveredOllamaModels)
        IcynigmaDefaults.knownInomokgokoModels.forEach { preset ->
            if (discoveredNames.none { it.equals(preset, ignoreCase = true) }) {
                add(OllamaModelInfo(name = preset, family = "preset"))
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 760.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 1160.dp else 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "AI BRAIN & LOCAL ARM64 RUNTIME",
                    style = MaterialTheme.typography.headlineMedium,
                    color = onSurfaceColor
                )
                Text(
                    text = "Independent embedded ARM64 llama.cpp + GGUF models • Optional cloud & Ollama bridges",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurfaceVariantColor
                )
            }

            item {
                ThreeLayerReadinessCard(
                    readiness = state.systemReadiness,
                    nativeStatus = state.nativeEngineStatus,
                    onRefreshReadiness = onRefreshReadiness,
                    onUnloadNativeModel = onUnloadNativeModel
                )
            }

            item {
                Text(
                    text = "ROGUE INTELLIGENCE [R.I] IDENTITIES",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryColor,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            adaptiveGridItems(ModelIdentityRole.entries, isWide = isWide, keySelector = { "identity_${it.id}" }) { role ->
                val assigned = state.ggufModels.filter {
                    ModelIdentityRole.fromId(it.identityRole) == role
                }
                ModelIdentityRoleCard(
                    role = role,
                    isActive = state.systemReadiness.activeIdentityRole == role,
                    assignedModels = assigned,
                    onSelectIdentity = { onSelectCrewLock(role.defaultCrew) }
                )
            }

            adaptiveItemPair(
                isWide = isWide,
                keyPrefix = "models_primary_pair",
                first = {
                    val isDefaultSelected = state.preferences.selectedModelId == IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID
                    Surface(
                        color = if (isDefaultSelected) primaryColor.copy(alpha = 0.14f) else surfaceColor,
                        border = BorderStroke(
                            width = if (isDefaultSelected) 1.5.dp else 1.dp,
                            color = if (isDefaultSelected) primaryColor else outlineColor
                        ),
                        shadowElevation = elevation,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("models_default_ienigma_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "${IcynigmaDefaults.IENIGMA_DISPLAY_NAME} • Always-On Default",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isDefaultSelected) primaryColor else onSurfaceColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Free cloud & built-in fail-safe using the unified iEnigma AI persona. Automatically catches failed APIs or connectors.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onSurfaceVariantColor
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { onSelectModel(IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID) },
                                enabled = !isDefaultSelected,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = primaryColor,
                                    contentColor = onPrimaryColor
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .subtleNeonGlow(
                                        glowColor = primaryColor,
                                        cornerRadius = 24.dp,
                                        enabled = !isDefaultSelected,
                                        maxSpreadDp = 5.dp,
                                        minAlpha = 0.08f,
                                        maxAlpha = 0.28f
                                    )
                                    .testTag("models_use_default_ienigma_button")
                            ) {
                                Text(if (isDefaultSelected) "Active" else "Use Default")
                            }
                        }
                    }
                },
                second = {
                    Surface(
                        color = surfaceColor,
                        border = BorderStroke(
                            1.dp,
                            if (state.isOllamaReachable) positiveColor.copy(alpha = 0.55f) else outlineColor
                        ),
                        shadowElevation = elevation,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Optional Remote Ollama Bridge (Not Required)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primaryColor
                                )
                                Text(
                                    text = state.ollamaStatusMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (state.isOllamaReachable) positiveColor else onSurfaceVariantColor
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Button(
                                onClick = onScanOllama,
                                enabled = !state.isScanningOllama,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = primaryColor,
                                    contentColor = onPrimaryColor
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .subtleNeonGlow(
                                        glowColor = primaryColor,
                                        cornerRadius = 24.dp,
                                        enabled = !state.isScanningOllama,
                                        maxSpreadDp = 5.dp,
                                        minAlpha = 0.08f,
                                        maxAlpha = 0.28f
                                    )
                                    .testTag("scan_ollama_button")
                            ) {
                                if (state.isScanningOllama) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = onPrimaryColor,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scan", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            )

            adaptiveItemPair(
                isWide = isWide,
                keyPrefix = "models_fallback_loci_pair",
                first = {
                    Surface(
                        color = surfaceColor,
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.35f)),
                        shadowElevation = elevation,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, tint = primaryColor)
                                Column {
                                    Text(
                                        text = "Cloud Free Tier Auto-Fallback",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = onSurfaceColor
                                    )
                                    Text(
                                        text = "Routes to Gemini & free cloud gateways when Ollama is offline",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = onSurfaceVariantColor
                                    )
                                }
                            }
                            Switch(
                                checked = state.preferences.geminiFallbackEnabled,
                                onCheckedChange = onToggleGeminiFallback,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = onPrimaryColor,
                                    checkedTrackColor = primaryColor
                                ),
                                modifier = Modifier.testTag("gemini_fallback_switch")
                            )
                        }
                    }
                },
                second = {
                    val loci = state.lociRuntime
                    val hw = loci.hardware
                    Surface(
                        color = surfaceColor,
                        border = BorderStroke(
                            1.dp,
                            if (state.forceOfflineMode) primaryColor else positiveColor.copy(alpha = 0.45f)
                        ),
                        shadowElevation = elevation,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "LOCI LOCAL AI AGENT • HF HERETIC DEFAULT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = positiveColor
                                    )
                                    Text(
                                        text = loci.loadedModelLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${hw.availableRamMb}/${hw.totalRamMb} MB RAM • ${hw.cpuCores} Cores • Rec ${hw.recommendedQuant} • ${loci.loadedThreads} Threads",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = onSurfaceVariantColor
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Offline Only",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.forceOfflineMode) primaryColor else onSurfaceVariantColor
                                    )
                                    Switch(
                                        checked = state.forceOfflineMode,
                                        onCheckedChange = onToggleForceOfflineMode,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = onPrimaryColor,
                                            checkedTrackColor = primaryColor
                                        ),
                                        modifier = Modifier.testTag("force_offline_switch")
                                    )
                                }
                            }
                            Text(
                                text = loci.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = primaryColor
                            )
                        }
                    }
                }
            )

            // Companion Focus & Linux Terminal Launcher
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COMPANION MODES",
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryColor
                    )
                    if (state.preferences.isDeveloperUnlocked) {
                        OutlinedButton(
                            onClick = onOpenTerminal,
                            border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("models_open_terminal_button")
                        ) {
                            Text("Linux Terminal", color = primaryColor)
                        }
                    }
                }
            }

            adaptiveGridItems(CrewMember.entries, isWide = isWide, keySelector = { it.id }) { member ->
                val isLocked = state.lockedCrew == member
                val isInstalled = discoveredNames.any {
                    it.equals(member.primaryTag, true) || it.equals(member.baseTag, true)
                }
                Surface(
                    color = if (isLocked) tertiaryColor.copy(alpha = 0.16f) else surfaceColor,
                    border = BorderStroke(
                        1.dp,
                        if (isLocked) primaryColor else outlineColor
                    ),
                    shadowElevation = elevation,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCrewLock(if (isLocked) null else member) }
                        .testTag("crew_model_card_${member.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${member.codename} • ${member.primaryTag}",
                                style = MaterialTheme.typography.titleMedium,
                                color = onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = member.roleSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = onSurfaceVariantColor
                            )
                            Text(
                                text = "${if (isInstalled) "[ok] Ollama Installed" else "Cloud/Fallback Ready"} • Temp ${member.temperature} • ${member.inputCaps}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isInstalled) positiveColor else primaryColor
                            )
                        }
                        if (isLocked) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Locked crew member",
                                tint = primaryColor
                            )
                        }
                    }
                }
            }

            // Top 5 Public Free Apache 2.0 LLMs Section
            item {
                Text(
                    text = "TOP 5 PUBLIC FREE APACHE 2.0 LLMS",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryColor,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            adaptiveGridItems(IcynigmaDefaults.topFreeCloudModels, isWide = isWide, keySelector = { it.id }) { preset ->
                val isSelectedPrimary = state.preferences.selectedModelId.equals(preset.id, ignoreCase = true)
                val isSelectedFallback = state.preferences.preferredCloudModel.equals(preset.id, ignoreCase = true)
                val hasOptionalKey = when (preset.provider) {
                    com.example.domain.CloudLlmProvider.OPENROUTER_FREE -> UniversalCatalog.resolveOpenRouterKey(state.preferences).isNotBlank()
                    com.example.domain.CloudLlmProvider.GROQ_FREE -> UniversalCatalog.resolveGroqKey(state.preferences).isNotBlank()
                    else -> true
                }

                Surface(
                    color = if (isSelectedPrimary) primaryColor.copy(alpha = 0.14f) else surfaceColor,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isSelectedPrimary -> primaryColor
                            isSelectedFallback -> positiveColor.copy(alpha = 0.55f)
                            else -> outlineColor
                        }
                    ),
                    shadowElevation = elevation,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectPreferredCloudModel(preset.id)
                            onSelectModel(preset.id)
                        }
                        .testTag("cloud_model_card_${preset.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = if (hasOptionalKey) primaryColor else warningColor
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val statusSuffix = when {
                                    !preset.requiresOptionalKey -> "Ready (No Key Required)"
                                    hasOptionalKey -> "Key Ready"
                                    else -> "Optional Free Key in Settings"
                                }
                                Text(
                                    text = "${preset.tierBadge} • $statusSuffix",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasOptionalKey) positiveColor else warningColor
                                )
                            }
                        }
                        if (isSelectedPrimary || isSelectedFallback) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Selected free cloud model",
                                tint = if (isSelectedPrimary) primaryColor else positiveColor
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "OPTIONAL REMOTE OLLAMA MODELS (NOT REQUIRED)",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariantColor,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            adaptiveGridItems(mergedModels, isWide = isWide, keySelector = { it.name }) { model ->
                val isSelected = state.preferences.selectedModelId.equals(model.name, ignoreCase = true)
                val isPulled = discoveredNames.any { it.equals(model.name, ignoreCase = true) }
                val isPullingThis = state.isPullingOllamaModel.equals(model.name, ignoreCase = true)

                Surface(
                    color = if (isSelected) primaryColor.copy(alpha = 0.12f) else surfaceColor,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) primaryColor else outlineColor
                    ),
                    shadowElevation = elevation,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectModel(model.name) }
                        .testTag("model_card_${model.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Memory,
                                contentDescription = null,
                                tint = if (model.isInomokgokoSeries) primaryColor else tertiaryColor
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = model.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val badge = buildString {
                                    append(
                                        when {
                                            isPulled && state.activeOllamaIsCloud -> "Ready on Ollama Cloud"
                                            isPulled -> "Installed on Ollama"
                                            model.isFreeHfUncensored -> "HF Free Uncensored Q6_K (Default)"
                                            model.isInomokgokoSeries -> "Creator Model (Zero-URL Auto-Route)"
                                            else -> "Free Open-Weight Preset"
                                        }
                                    )
                                    if (model.isVisionCapable) append(" • Vision")
                                    if (model.name.startsWith("qwen2.5", true)) append(" • Auto Fallback")
                                    if (model.name.startsWith("deepseek-r1", true)) append(" • Reasoning")
                                }
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPulled) positiveColor else warningColor
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.isOllamaReachable && !state.activeOllamaIsCloud && !isPulled) {
                                OutlinedButton(
                                    onClick = { onPullOllamaModel(model.name) },
                                    enabled = state.isPullingOllamaModel == null,
                                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("pull_model_${model.name}")
                                ) {
                                    if (isPullingThis) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = primaryColor,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text("Pull", color = primaryColor)
                                    }
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Selected primary model",
                                    tint = primaryColor
                                )
                            }
                        }
                    }
                }
            }

            // Loci Inomokgoko Local Model Loader & GGUF Registry
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LOCI LOCAL LOADER & .GGUF REGISTRY",
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryColor
                    )
                    OutlinedButton(
                        onClick = { ggufPickerLauncher.launch(arrayOf("*/*")) },
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("import_gguf_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = primaryColor, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Register GGUF", color = primaryColor)
                    }
                }
            }

            adaptiveGridItems(state.lociRuntime.models, isWide = isWide, keySelector = { "loci_${it.spec.id}" }) { item ->
                val isLoaded = item.status == LociModelStatus.LOADED
                val isDownloading = item.status == LociModelStatus.DOWNLOADING
                val isOnDisk = item.localFilePath != null

                Surface(
                    color = if (isLoaded) primaryColor.copy(alpha = 0.14f) else surfaceVariantColor,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isLoaded -> positiveColor.copy(alpha = 0.8f)
                            isOnDisk -> primaryColor.copy(alpha = 0.5f)
                            else -> outlineColor
                        }
                    ),
                    shadowElevation = elevation,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loci_model_card_${item.spec.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.spec.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.spec.id} • ${item.spec.quantization} • ${item.spec.estimatedSizeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.spec.isInomokgokoDefault) primaryColor else onSurfaceVariantColor
                                )
                                val statusText = when {
                                    isDownloading -> "Downloading ${(item.downloadProgress * 100).toInt()}%..."
                                    isLoaded && item.ggufVerified -> "ACTIVE LOADED • ${item.ggufSummary ?: "GGUF Verified"}"
                                    isLoaded -> "ACTIVE DEFAULT • Offline Agent Ready"
                                    isOnDisk && item.ggufVerified -> "READY ON DISK • ${item.ggufSummary ?: "GGUF Verified"}"
                                    isOnDisk -> "READY ON DISK • ${(item.sizeOnDiskBytes / 1024).coerceAtLeast(1)} KB"
                                    else -> "${item.spec.crewCodename} • Min RAM ${item.spec.minRamMb} MB"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLoaded || isOnDisk) positiveColor else onSurfaceVariantColor
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isDownloading) {
                                    OutlinedButton(
                                        onClick = onCancelLociDownload,
                                        border = BorderStroke(1.dp, warningColor),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("loci_cancel_${item.spec.id}")
                                    ) {
                                        Text("Cancel", color = warningColor)
                                    }
                                } else {
                                    if (!isOnDisk) {
                                        OutlinedButton(
                                            onClick = { onDownloadLociModel(item.spec.id) },
                                            border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("loci_download_${item.spec.id}")
                                        ) {
                                            Text("Get GGUF", color = primaryColor)
                                        }
                                    }
                                    Button(
                                        onClick = { onLoadLociModel(item.spec.id) },
                                        enabled = !isLoaded,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isLoaded) positiveColor.copy(alpha = 0.25f) else primaryColor,
                                            contentColor = onPrimaryColor,
                                            disabledContainerColor = positiveColor.copy(alpha = 0.2f),
                                            disabledContentColor = positiveColor
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("loci_load_${item.spec.id}")
                                    ) {
                                        Text(
                                            text = if (isLoaded) "Loaded" else "Load",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (isOnDisk) {
                                        IconButton(
                                            onClick = { onDeleteLociModel(item.spec.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("loci_delete_${item.spec.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Delete downloaded weights",
                                                tint = onSurfaceVariantColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (isDownloading) {
                            LinearProgressIndicator(
                                progress = { item.downloadProgress.coerceIn(0f, 1f) },
                                color = primaryColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            adaptiveGridItems(state.ggufModels, isWide = isWide, keySelector = { it.id }) { gguf ->
                val isCatalogOnly = gguf.fileUri.startsWith("catalog://")
                val currentRole = ModelIdentityRole.fromId(gguf.identityRole)
                val isLoadedInNative = state.nativeEngineStatus.isModelLoaded &&
                    state.nativeEngineStatus.loadedModelId == gguf.name
                Surface(
                    color = surfaceVariantColor,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isLoadedInNative -> positiveColor.copy(alpha = 0.85f)
                            gguf.isConfiguredDefault -> positiveColor.copy(alpha = 0.6f)
                            else -> outlineColor
                        }
                    ),
                    shadowElevation = elevation,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSetDefaultGguf(gguf.id) }
                        .testTag("gguf_model_card_${gguf.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (gguf.isVerified) Icons.Default.VerifiedUser else Icons.Default.Storage,
                                    contentDescription = if (gguf.isVerified) "Verified GGUF" else "GGUF model",
                                    tint = if (gguf.isVerified || isLoadedInNative) positiveColor else primaryColor
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = gguf.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${gguf.quantization} • ${gguf.sizeLabel} • ${currentRole.shortLabel}")
                                            if (gguf.ggufVersion > 0) append(" • GGUF v${gguf.ggufVersion}")
                                            if (gguf.isVerified) append(" • SHA-256 OK")
                                            if (isLoadedInNative) append(" • LOADED")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (gguf.isVerified || isLoadedInNative) positiveColor else onSurfaceVariantColor
                                    )
                                    if (!gguf.sha256.isNullOrBlank()) {
                                        Text(
                                            text = "sha256: ${gguf.sha256.take(16)}…",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onSurfaceVariantColor
                                        )
                                    }
                                    if (!gguf.lastError.isNullOrBlank()) {
                                        Text(
                                            text = "Last error: ${gguf.lastError}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (!isCatalogOnly) {
                                IconButton(
                                    onClick = { onDeleteGguf(gguf.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("gguf_delete_${gguf.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove GGUF", tint = onSurfaceVariantColor)
                                }
                            }
                        }

                        // Identity Role selector pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ModelIdentityRole.entries.forEach { role ->
                                val selected = role == currentRole
                                Surface(
                                    color = if (selected) primaryColor.copy(alpha = 0.2f) else surfaceColor,
                                    border = BorderStroke(1.dp, if (selected) primaryColor else outlineColor),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onUpdateGgufIdentityRole(gguf.id, role) }
                                        .testTag("gguf_role_${gguf.id}_${role.id.lowercase()}")
                                ) {
                                    Text(
                                        text = role.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) primaryColor else onSurfaceVariantColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        if (!isCatalogOnly) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onVerifyRegisteredGguf(gguf) },
                                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("gguf_verify_${gguf.id}")
                                ) {
                                    Text("Verify SHA-256", color = primaryColor, style = MaterialTheme.typography.labelMedium)
                                }
                                Button(
                                    onClick = { onLoadRegisteredGguf(gguf) },
                                    enabled = !isLoadedInNative && !state.nativeEngineStatus.isLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primaryColor,
                                        contentColor = onPrimaryColor
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("gguf_load_${gguf.id}")
                                ) {
                                    Text(
                                        text = if (isLoadedInNative) "Loaded" else "Load Native",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
