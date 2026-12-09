package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DuplexExpression
import com.example.domain.FaceGenUiState
import com.example.domain.InteractionPersonaDigest
import com.example.domain.NigmaLiveState
import com.example.ui.theme.AbyssalObsidian
import com.example.ui.theme.LocalIcynigmaGlassTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceEvolutionSheet(
    activeCustomFacePath: String,
    activeFaceTitle: String,
    savedSelfPrompt: String,
    savedReflection: String,
    digest: InteractionPersonaDigest,
    faceGenState: FaceGenUiState,
    savedGeneratedFacePaths: List<String>,
    onGenerateFromUsage: (anchorToDefaultLikeness: Boolean) -> Unit,
    onSelectSavedFace: (path: String, title: String) -> Unit,
    onResetToDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val surfaceColor = glassTokens.panelContainerColor
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val surfaceLowColor = MaterialTheme.colorScheme.surfaceContainerLow
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val positiveColor = glassTokens.statusPositiveColor

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var anchorToDefaultLikeness by remember { mutableStateOf(true) }

    val isBusy = faceGenState is FaceGenUiState.SelfPrompting ||
        faceGenState is FaceGenUiState.GeneratingImage

    val shimmerTransition = rememberInfiniteTransition(label = "face_gen_shimmer")
    val shimmerAlpha by shimmerTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_alpha"
    )

    val displayedSpec = when (faceGenState) {
        is FaceGenUiState.GeneratingImage -> faceGenState.spec
        is FaceGenUiState.Success -> faceGenState.spec
        is FaceGenUiState.Error -> faceGenState.spec
        else -> null
    }

    val previewPath = when (faceGenState) {
        is FaceGenUiState.Success -> faceGenState.savedPath
        else -> activeCustomFacePath
    }.ifBlank { null }

    val statusBorder by animateColorAsState(
        targetValue = when (faceGenState) {
            is FaceGenUiState.Error -> errorColor
            is FaceGenUiState.Success -> positiveColor
            is FaceGenUiState.GeneratingImage, is FaceGenUiState.SelfPrompting -> tertiaryColor
            FaceGenUiState.Idle -> primaryColor
        },
        label = "face_sheet_border"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = surfaceColor,
        contentColor = onSurfaceColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Living3DIcynigmaPortrait(
                    liveState = if (isBusy) NigmaLiveState.THINKING else NigmaLiveState.SPEAKING,
                    rmsLevel = if (isBusy) shimmerAlpha else 0.28f,
                    stateAccent = statusBorder,
                    crestAccent = tertiaryColor,
                    expression = DuplexExpression.CURIOUS_BROW,
                    customFacePath = previewPath,
                    modifier = Modifier
                        .size(92.dp)
                        .testTag("evolve_face_preview_portrait")
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "AI SELF-PROMPTING 3D FACE",
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (previewPath == null) "Icynigma.ai Default 3D" else activeFaceTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Icynigma reads your conversation history, prompts itself to describe how your interactions shaped it, and synthesizes a new 3D face.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariantColor
                    )
                }
            }

            // Interaction Fingerprint Card
            Surface(
                color = surfaceVariantColor,
                border = BorderStroke(1.dp, outlineColor),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "INTERACTION FINGERPRINT",
                        style = MaterialTheme.typography.labelSmall,
                        color = tertiaryColor
                    )
                    Text(
                        text = "${digest.totalUserTurns} prompts • ${digest.duplexTurns} voice turns • ${digest.vaultCount} Vault facts",
                        style = MaterialTheme.typography.labelMedium,
                        color = onSurfaceColor
                    )
                    Text(
                        text = "Lead Crew: ${digest.dominantCrew.codename} • Style: ${digest.communicationStyle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = primaryColor
                    )
                    Text(
                        text = "Themes: ${digest.topThemes.joinToString(" · ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariantColor
                    )
                }
            }

            // AI Self-Authored Reflection & Visual Prompt
            val reflectionToShow = displayedSpec?.personalityReflection ?: savedReflection
            val promptToShow = displayedSpec?.visualImagePrompt ?: savedSelfPrompt
            if (reflectionToShow.isNotBlank() || promptToShow.isNotBlank()) {
                Surface(
                    color = surfaceLowColor,
                    border = BorderStroke(1.dp, tertiaryColor.copy(alpha = 0.45f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("evolve_face_self_prompt_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "ICYNIGMA'S SELF-PROMPT (${displayedSpec?.archetypeTitle ?: activeFaceTitle})",
                            style = MaterialTheme.typography.labelSmall,
                            color = positiveColor
                        )
                        if (reflectionToShow.isNotBlank()) {
                            Text(
                                text = reflectionToShow,
                                style = MaterialTheme.typography.bodyMedium,
                                color = onSurfaceColor
                            )
                        }
                        if (promptToShow.isNotBlank()) {
                            Text(
                                text = "Self-Prompt: \"$promptToShow\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariantColor,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Live Generation Shimmer / Progress or Error Banner
            when (faceGenState) {
                is FaceGenUiState.SelfPrompting -> {
                    Surface(
                        color = tertiaryColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tertiaryColor.copy(alpha = shimmerAlpha)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = primaryColor,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "Analyzing your prompts & writing AI self-prompt...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = onSurfaceColor
                            )
                        }
                    }
                }
                is FaceGenUiState.GeneratingImage -> {
                    Surface(
                        color = primaryColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = shimmerAlpha)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = primaryColor,
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp
                            )
                            Column {
                                Text(
                                    text = "Synthesizing 3D Face: ${faceGenState.spec.archetypeTitle}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primaryColor
                                )
                                Text(
                                    text = "Rendering via Gemini Nano Banana (30-60s)...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onSurfaceVariantColor
                                )
                            }
                        }
                    }
                }
                is FaceGenUiState.Error -> {
                    Surface(
                        color = errorColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, errorColor.copy(alpha = 0.65f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("evolve_face_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Generation error",
                                tint = errorColor
                            )
                            Text(
                                text = faceGenState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceColor
                            )
                        }
                    }
                }
                is FaceGenUiState.Success -> {
                    Surface(
                        color = positiveColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, positiveColor.copy(alpha = 0.55f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Evolved 3D face applied: ${faceGenState.spec.archetypeTitle}",
                            style = MaterialTheme.typography.labelMedium,
                            color = positiveColor,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                FaceGenUiState.Idle -> Unit
            }

            // Anchor Likeness Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Keep Default 3D Likeness",
                        style = MaterialTheme.typography.titleSmall,
                        color = onSurfaceColor
                    )
                    Text(
                        text = "Evolve Icynigma's glasses, aura & outfit while preserving core likeness",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariantColor
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = anchorToDefaultLikeness,
                    onCheckedChange = { anchorToDefaultLikeness = it },
                    enabled = !isBusy,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = onPrimaryColor,
                        checkedTrackColor = primaryColor
                    )
                )
            }

            // Saved Faces Strip (allows instant toggle between Default & any previously evolved face)
            if (savedGeneratedFacePaths.isNotEmpty()) {
                Text(
                    text = "EVOLVED PORTRAITS",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariantColor
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    item {
                        val isDefault = activeCustomFacePath.isBlank()
                        Surface(
                            color = if (isDefault) primaryColor.copy(alpha = 0.18f) else surfaceVariantColor,
                            border = BorderStroke(
                                width = if (isDefault) 1.5.dp else 1.dp,
                                color = if (isDefault) primaryColor else outlineColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isBusy) { onResetToDefault() }
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Face,
                                    contentDescription = "Default 3D face",
                                    tint = primaryColor,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text("Default 3D", style = MaterialTheme.typography.labelSmall, color = onSurfaceColor)
                            }
                        }
                    }
                    items(savedGeneratedFacePaths, key = { it }) { path ->
                        val isSelected = activeCustomFacePath == path
                        SavedFaceThumbnailCard(
                            path = path,
                            isSelected = isSelected,
                            onClick = {
                                if (!isBusy) {
                                    val label = File(path).nameWithoutExtension
                                        .removePrefix("face_")
                                        .substringBeforeLast('_')
                                        .replace('_', ' ')
                                        .replaceFirstChar { c -> c.uppercase() }
                                        .ifBlank { "Evolved Persona" }
                                    onSelectSavedFace(path, label)
                                }
                            }
                        )
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onResetToDefault,
                    enabled = !isBusy && activeCustomFacePath.isNotBlank(),
                    border = BorderStroke(1.dp, outlineColor),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("evolve_face_reset_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Default 3D")
                }

                Button(
                    onClick = { onGenerateFromUsage(anchorToDefaultLikeness) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = onPrimaryColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("evolve_face_generate_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isBusy) "Evolving..." else "Generate From Usage",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SavedFaceThumbnailCard(
    path: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f), AbyssalObsidian)
                )
            )
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) glassTokens.statusPositiveColor else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val image = bmp
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "Saved evolved 3D portrait",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}
