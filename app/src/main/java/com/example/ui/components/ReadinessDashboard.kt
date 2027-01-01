package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GgufModelEntity
import com.example.data.local.NativeEngineStatus
import com.example.domain.LayerReadiness
import com.example.domain.ModelIdentityRole
import com.example.domain.SystemReadinessState
import com.example.ui.theme.LocalIcynigmaGlassTokens
import java.util.Locale

@Composable
fun ThreeLayerReadinessCard(
    readiness: SystemReadinessState,
    nativeStatus: NativeEngineStatus,
    onRefreshReadiness: () -> Unit,
    onUnloadNativeModel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = glassTokens.panelContainerColor
    val positiveColor = glassTokens.statusPositiveColor
    val warningColor = glassTokens.statusWarningColor
    val errorColor = MaterialTheme.colorScheme.error
    val elevation = if (glassTokens.isLight) 4.dp else 1.dp

    fun colorFor(layer: LayerReadiness): Color = when (layer) {
        LayerReadiness.READY -> positiveColor
        LayerReadiness.INITIALIZING -> primaryColor
        LayerReadiness.DEGRADED -> warningColor
        LayerReadiness.UNAVAILABLE -> onSurfaceVariantColor
    }

    val res = readiness.resources
    val freeGb = String.format(Locale.US, "%.1f", res.freeStorageMb / 1024.0)
    val totalGb = String.format(Locale.US, "%.1f", res.totalStorageMb / 1024.0)

    Surface(
        color = surfaceColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (readiness.isFullyOfflineAiReady) positiveColor.copy(alpha = 0.65f) else outlineColor
        ),
        shadowElevation = elevation,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .testTag("readiness_dashboard_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (readiness.isFullyOfflineAiReady) positiveColor else primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "3-LAYER SYSTEM READINESS",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor
                        )
                        Text(
                            text = if (readiness.isFullyOfflineAiReady) {
                                "Standalone Offline AI Active"
                            } else {
                                "Independent Core Ready • No Ollama Required"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (nativeStatus.isModelLoaded) {
                        OutlinedButton(
                            onClick = onUnloadNativeModel,
                            border = BorderStroke(1.dp, warningColor.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = warningColor),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("unload_native_model_button")
                        ) {
                            Icon(Icons.Default.Eject, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Unload", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = onRefreshReadiness,
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("refresh_readiness_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = primaryColor, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh", color = primaryColor, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Layer rows
            LayerStatusRow(
                layerBadge = "LAYER A",
                title = "Core App & Local Memory",
                detail = "UI, Room v6 DB, Settings, Memory & Model Manager always available offline",
                status = readiness.coreAppStatus,
                statusColor = colorFor(readiness.coreAppStatus)
            )
            LayerStatusRow(
                layerBadge = "LAYER B",
                title = "Embedded ARM64 Engine & Model",
                detail = "${readiness.nativeEngineDetail} • ${readiness.localModelDetail}",
                status = if (readiness.nativeEngineStatus == LayerReadiness.READY) {
                    readiness.localModelStatus
                } else {
                    readiness.nativeEngineStatus
                },
                statusColor = colorFor(
                    if (readiness.nativeEngineStatus == LayerReadiness.READY) {
                        readiness.localModelStatus
                    } else {
                        readiness.nativeEngineStatus
                    }
                )
            )
            LayerStatusRow(
                layerBadge = "LAYER C",
                title = "Optional Online & Remote Bridges",
                detail = "${readiness.onlineServicesDetail} • Ollama: ${readiness.optionalOllamaStatus.label}",
                status = readiness.onlineServicesStatus,
                statusColor = colorFor(readiness.onlineServicesStatus)
            )

            // Real hardware telemetry strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HardwareTelemetryPill(
                    label = "RAM ${res.availableRamMb}/${res.totalRamMb} MB",
                    icon = Icons.Default.Memory,
                    tint = if (res.availableRamMb >= 2048L) positiveColor else warningColor
                )
                HardwareTelemetryPill(
                    label = "Disk $freeGb/$totalGb GB free",
                    icon = null,
                    tint = if (res.freeStorageMb >= 2048L) primaryColor else warningColor
                )
                HardwareTelemetryPill(
                    label = "${res.primaryAbi} • ${res.cpuCores}c (${res.recommendedThreads}t)",
                    icon = null,
                    tint = if (res.isArm64) positiveColor else onSurfaceVariantColor
                )
                HardwareTelemetryPill(
                    label = "Thermal: ${res.thermalStatusLabel}",
                    icon = Icons.Default.Thermostat,
                    tint = if (res.isThermallyThrottled) errorColor else positiveColor
                )
                HardwareTelemetryPill(
                    label = "Rec: ${res.recommendedQuant}",
                    icon = null,
                    tint = primaryColor
                )
                if (nativeStatus.lastTokensPerSecond > 0f) {
                    HardwareTelemetryPill(
                        label = String.format(Locale.US, "%.1f tok/s", nativeStatus.lastTokensPerSecond),
                        icon = null,
                        tint = positiveColor
                    )
                }
            }
        }
    }
}

@Composable
private fun LayerStatusRow(
    layerBadge: String,
    title: String,
    detail: String,
    status: LayerReadiness,
    statusColor: Color
) {
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = layerBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurfaceVariantColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                color = statusColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun HardwareTelemetryPill(
    label: String,
    icon: ImageVector?,
    tint: Color
) {
    Surface(
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ModelIdentityRoleCard(
    role: ModelIdentityRole,
    isActive: Boolean,
    assignedModels: List<GgufModelEntity>,
    onSelectIdentity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val positiveColor = glassTokens.statusPositiveColor
    val surfaceColor = if (isActive) primaryColor.copy(alpha = 0.14f) else glassTokens.panelContainerColor
    val icon = when (role) {
        ModelIdentityRole.GENERAL -> Icons.Default.Psychology
        ModelIdentityRole.CODER -> Icons.Default.Code
        ModelIdentityRole.VISION -> Icons.Default.RemoveRedEye
    }
    val verifiedCount = assignedModels.count { it.isVerified || !it.fileUri.startsWith("catalog://") }

    Surface(
        color = surfaceColor,
        border = BorderStroke(1.dp, if (isActive) primaryColor else outlineColor),
        shadowElevation = if (glassTokens.isLight) 4.dp else 1.dp,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onSelectIdentity)
            .testTag("identity_role_card_${role.id.lowercase(Locale.US)}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) primaryColor else onSurfaceVariantColor,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = role.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = role.roleDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariantColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("Temp ${role.recommendedTemp} • ctx ${role.recommendedCtx}")
                            if (assignedModels.isNotEmpty()) {
                                append(" • ${assignedModels.size} assigned")
                                if (verifiedCount > 0) append(" ($verifiedCount local)")
                            } else {
                                append(" • Fallback-ready")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (assignedModels.isNotEmpty()) positiveColor else primaryColor
                    )
                }
            }
            if (isActive) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Active identity",
                    tint = primaryColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
