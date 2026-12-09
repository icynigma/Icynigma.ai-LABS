package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AvatarSpec
import com.example.domain.CyberAvatars
import com.example.ui.theme.LocalIcynigmaGlassTokens

enum class AvatarGenderFilter(val label: String) {
    ALL("All (8)"),
    MALE("Male (4)"),
    FEMALE("Female (4)")
}

/**
 * Reusable 4-theme Liquid Glass 3D container for the 8 avatar states:
 * 4 Male (Astral Susanoo, Xenon Sovereign, Chronos Arcanist, Valkyrie-09 Commander)
 * and 4 Female (Amaterasu Nova, Nebula Empress, Seraphim Susanoo, Aether Oracle).
 */
@Composable
fun AvatarStatesContainer(
    selectedAvatarId: Int,
    onSelectAvatar: (AvatarSpec) -> Unit,
    modifier: Modifier = Modifier,
    showActiveBanner: Boolean = true
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    var filter by remember { mutableStateOf(AvatarGenderFilter.ALL) }
    val activeAvatar = remember(selectedAvatarId) { CyberAvatars.byId(selectedAvatarId) }
    val visibleAvatars = remember(filter) {
        when (filter) {
            AvatarGenderFilter.ALL -> CyberAvatars.all
            AvatarGenderFilter.MALE -> CyberAvatars.all.filter { it.gender == "Male" }
            AvatarGenderFilter.FEMALE -> CyberAvatars.all.filter { it.gender == "Female" }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("avatar_states_container"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showActiveBanner) {
            AnimatedContent(
                targetState = activeAvatar,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically(
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f)
                    ) { -it / 4 }) togetherWith (fadeOut(tween(180)) + slideOutVertically { it / 4 })
                },
                label = "active_avatar_banner_transition"
            ) { currentAvatar ->
                val accentForText = if (glassTokens.isLight) primaryColor else currentAvatar.primaryColor
                Surface(
                    color = surfaceVariantColor,
                    border = BorderStroke(1.dp, accentForText.copy(alpha = 0.55f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CyberAvatarPortrait(
                            avatarId = currentAvatar.id,
                            modifier = Modifier.size(52.dp),
                            isSelected = true
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentAvatar.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = accentForText.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = currentAvatar.gender.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentForText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "STATE #0${currentAvatar.id} • ${currentAvatar.archetype}",
                                style = MaterialTheme.typography.labelSmall,
                                color = onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Gender / State Filter Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AvatarGenderFilter.entries.forEach { option ->
                val isSelected = filter == option
                FilterChip(
                    selected = isSelected,
                    onClick = { filter = option },
                    label = {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = surfaceVariantColor.copy(alpha = 0.72f),
                        labelColor = onSurfaceVariantColor,
                        selectedContainerColor = primaryColor.copy(alpha = 0.18f),
                        selectedLabelColor = primaryColor
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = outlineColor,
                        selectedBorderColor = primaryColor.copy(alpha = 0.75f)
                    ),
                    modifier = Modifier.testTag("avatar_filter_${option.name.lowercase()}")
                )
            }
        }

        // Adaptive non-nested grid layout for the 8 avatar states (safe inside LazyColumn or ModalBottomSheet)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 340.dp) 2 else 4
            val rows = visibleAvatars.chunked(columns)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { avatar ->
                            AvatarStateTile(
                                avatar = avatar,
                                isSelected = avatar.id == selectedAvatarId,
                                onClick = { onSelectAvatar(avatar) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarStateTile(
    avatar: AvatarSpec,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = glassTokens.panelContainerColor
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val selectionAccent = if (glassTokens.isLight) primaryColor else avatar.primaryColor

    val tileTransition = updateTransition(
        targetState = isSelected,
        label = "avatar_tile_transition_${avatar.id}"
    )

    val scale by tileTransition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.65f, stiffness = 420f) },
        label = "avatar_tile_scale"
    ) { selected -> if (selected) 1.03f else 1f }

    val borderColor by tileTransition.animateColor(
        transitionSpec = { tween(durationMillis = 260) },
        label = "avatar_tile_border"
    ) { selected -> if (selected) selectionAccent else outlineColor }

    val borderWidth by tileTransition.animateDp(
        transitionSpec = { spring(stiffness = 400f) },
        label = "avatar_tile_border_width"
    ) { selected -> if (selected) 1.8.dp else 1.dp }

    val glowAlpha by tileTransition.animateFloat(
        transitionSpec = { tween(durationMillis = 260) },
        label = "avatar_tile_glow_alpha"
    ) { selected -> if (selected) 0.22f else 0f }

    Box(
        modifier = modifier
            .scale(scale)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (glowAlpha > 0.01f) {
                    Brush.verticalGradient(
                        colors = listOf(
                            selectionAccent.copy(alpha = glowAlpha),
                            surfaceColor
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(surfaceVariantColor, surfaceColor)
                    )
                }
            )
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp)
            .testTag("avatar_option_${avatar.id}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box {
                CyberAvatarPortrait(
                    avatarId = avatar.id,
                    modifier = Modifier.size(46.dp),
                    isSelected = isSelected
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelected,
                    enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = 450f)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(surfaceColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "${avatar.name} active",
                            tint = selectionAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = avatar.name,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) selectionAccent else onSurfaceColor,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = avatar.archetype.substringBefore(" /"),
                style = MaterialTheme.typography.labelSmall,
                color = if (avatar.gender == "Female") secondaryColor.copy(alpha = 0.88f) else onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
