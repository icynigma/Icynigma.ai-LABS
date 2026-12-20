package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.domain.CustomCrewPersona
import com.example.domain.IcynigmaDefaults
import com.example.domain.PersonaColorTags
import com.example.ui.base.ObsidianPanel
import com.example.ui.base.ObsidianSectionHeader
import com.example.ui.theme.LocalIcynigmaGlassTokens
import kotlin.math.roundToInt

@Composable
fun AudioSettingsPanel(
    preferences: AppPreferences,
    panelMaxWidth: Dp,
    onToggleSoundEffects: (Boolean) -> Unit,
    onUpdateSfxVolume: (Float) -> Unit,
    onUpdateTtsVolume: (Float) -> Unit,
    onToggleSendMessageSfx: (Boolean) -> Unit,
    onToggleToolEventsSfx: (Boolean) -> Unit,
    onToggleRouteSwitchSfx: (Boolean) -> Unit,
    onPreviewSfx: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    ObsidianPanel(maxWidth = panelMaxWidth) {
        ObsidianSectionHeader(
            title = "Audio & Sound Effects",
            subtitle = "Granular volume sliders and synthesized UI event toggles"
        )

        AudioToggleRow(
            title = "Master UI Sound Effects",
            subtitle = "Enable synthesized chimes across navigation and chat",
            checked = preferences.soundEffectsEnabled,
            onCheckedChange = onToggleSoundEffects,
            testTag = "audio_master_sfx_switch"
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "SFX Volume",
                        style = MaterialTheme.typography.labelLarge,
                        color = onSurfaceColor
                    )
                }
                Text(
                    text = "${(preferences.sfxMasterVolume * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = primaryColor
                )
            }
            Slider(
                value = preferences.sfxMasterVolume,
                onValueChange = onUpdateSfxVolume,
                valueRange = 0f..1f,
                enabled = preferences.soundEffectsEnabled,
                colors = SliderDefaults.colors(
                    thumbColor = primaryColor,
                    activeTrackColor = primaryColor,
                    inactiveTrackColor = outlineColor
                ),
                modifier = Modifier.testTag("sfx_volume_slider")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "TTS Voice Volume",
                        style = MaterialTheme.typography.labelLarge,
                        color = onSurfaceColor
                    )
                }
                Text(
                    text = "${(preferences.ttsVolume * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = primaryColor
                )
            }
            Slider(
                value = preferences.ttsVolume,
                onValueChange = onUpdateTtsVolume,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = primaryColor,
                    activeTrackColor = primaryColor,
                    inactiveTrackColor = outlineColor
                ),
                modifier = Modifier.testTag("tts_volume_slider")
            )
        }

        AudioToggleRow(
            title = "Message Sent Chime",
            subtitle = "Play a crisp cue when sending a prompt in Chat",
            checked = preferences.sfxSendMessageEnabled,
            enabled = preferences.soundEffectsEnabled,
            onCheckedChange = onToggleSendMessageSfx,
            testTag = "sfx_send_message_switch"
        )

        AudioToggleRow(
            title = "Tool & Terminal Event Chimes",
            subtitle = "Audio feedback for slash commands, connectors, and shell runs",
            checked = preferences.sfxToolEventsEnabled,
            enabled = preferences.soundEffectsEnabled,
            onCheckedChange = onToggleToolEventsSfx,
            testTag = "sfx_tool_events_switch"
        )

        AudioToggleRow(
            title = "Tab & Route Switch Chime",
            subtitle = "Subtle tone when moving between workspace screens",
            checked = preferences.sfxRouteSwitchEnabled,
            enabled = preferences.soundEffectsEnabled,
            onCheckedChange = onToggleRouteSwitchSfx,
            testTag = "sfx_route_switch_switch"
        )

        Button(
            onClick = onPreviewSfx,
            enabled = preferences.soundEffectsEnabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = primaryColor,
                contentColor = onPrimaryColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("preview_sfx_button")
        ) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Preview Sound Cue", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) onSurfaceColor else onSurfaceVariantColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = onSurfaceVariantColor
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = primaryColor,
                uncheckedBorderColor = outlineColor
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun CustomPersonaBuilderPanel(
    personas: List<CustomCrewPersona>,
    activePersonaId: String,
    availableModels: List<String>,
    panelMaxWidth: Dp,
    onSavePersona: (CustomCrewPersona) -> Unit,
    onDeletePersona: (String) -> Unit,
    onSelectPersona: (String?) -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val glassTokens = LocalIcynigmaGlassTokens.current

    var editingPersona by remember { mutableStateOf<CustomCrewPersona?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    ObsidianPanel(maxWidth = panelMaxWidth) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CUSTOM CREW PERSONAS",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryColor
                )
                Text(
                    text = "Build AI agents with custom prompts, models & color tags",
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurfaceVariantColor
                )
            }
            Button(
                onClick = {
                    editingPersona = null
                    showDialog = true
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = primaryColor,
                    contentColor = onPrimaryColor
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("create_persona_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("New", fontWeight = FontWeight.SemiBold)
            }
        }

        if (personas.isEmpty()) {
            Surface(
                color = surfaceVariantColor.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "No custom agents yet. Create one to lock a custom system prompt, free uncensored model, and color tag in Chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariantColor
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                personas.forEach { persona ->
                    val isActive = activePersonaId == persona.id
                    val tagColor = Color(PersonaColorTags.toColorLong(persona.colorHex))
                    Surface(
                        color = if (isActive) tagColor.copy(alpha = 0.14f) else surfaceVariantColor.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) tagColor else glassTokens.panelBorderColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(tagColor)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = persona.codename,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = onSurfaceColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${persona.role} • ${persona.model}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingPersona = persona
                                            showDialog = true
                                        },
                                        modifier = Modifier.testTag("edit_persona_${persona.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit ${persona.codename}",
                                            tint = primaryColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeletePersona(persona.id) },
                                        modifier = Modifier.testTag("delete_persona_${persona.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete ${persona.codename}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (persona.systemPrompt.isNotBlank()) {
                                Text(
                                    text = persona.systemPrompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onSurfaceVariantColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onSelectPersona(if (isActive) null else persona.id) },
                                border = BorderStroke(1.dp, if (isActive) tagColor else outlineColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("toggle_persona_${persona.id}")
                            ) {
                                if (isActive) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = tagColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Active in Chat (Tap to Release)", color = onSurfaceColor)
                                } else {
                                    Text("Use ${persona.codename} in Chat", color = primaryColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        PersonaEditorDialog(
            initial = editingPersona,
            availableModels = availableModels,
            onDismiss = { showDialog = false },
            onSave = { persona ->
                onSavePersona(persona)
                showDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonaEditorDialog(
    initial: CustomCrewPersona?,
    availableModels: List<String>,
    onDismiss: () -> Unit,
    onSave: (CustomCrewPersona) -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface

    val modelSuggestions = remember(availableModels) {
        (
            IcynigmaDefaults.topFreeCloudModels.map { it.id } +
                IcynigmaDefaults.knownInomokgokoModels +
                availableModels +
                listOf(IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID)
            ).distinct()
    }

    var codename by remember(initial) { mutableStateOf(initial?.codename.orEmpty()) }
    var role by remember(initial) { mutableStateOf(initial?.role ?: "Specialist Agent") }
    var model by remember(initial) {
        mutableStateOf(initial?.model ?: "cognitivecomputations/dolphin-mistral-24b-venice-edition:free")
    }
    var systemPrompt by remember(initial) { mutableStateOf(initial?.systemPrompt.orEmpty()) }
    var colorHex by remember(initial) { mutableStateOf(initial?.colorHex ?: PersonaColorTags.DEFAULT_HEX) }
    var modelMenuOpen by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = onSurfaceColor,
        unfocusedTextColor = onSurfaceColor,
        focusedBorderColor = primaryColor,
        unfocusedBorderColor = outlineColor,
        focusedLabelColor = primaryColor,
        unfocusedLabelColor = onSurfaceVariantColor
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        title = {
            Text(
                text = if (initial == null) "Create Custom Persona" else "Edit ${initial.codename}",
                color = onSurfaceColor,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = codename,
                    onValueChange = { codename = it.take(32) },
                    label = { Text("Agent Codename") },
                    placeholder = { Text("e.g. Cipher, Muse, Architect") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("persona_codename_input")
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it.take(64) },
                    label = { Text("Role Summary") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("persona_role_input")
                )
                ExposedDropdownMenuBox(
                    expanded = modelMenuOpen,
                    onExpandedChange = { modelMenuOpen = !modelMenuOpen }
                ) {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it.take(128) },
                        label = { Text("Model ID (Free Uncensored / Ollama)") },
                        singleLine = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuOpen) },
                        colors = fieldColors,
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryEditable)
                            .fillMaxWidth()
                            .testTag("persona_model_input")
                    )
                    ExposedDropdownMenu(
                        expanded = modelMenuOpen,
                        onDismissRequest = { modelMenuOpen = false },
                        containerColor = surfaceColor
                    ) {
                        modelSuggestions.take(16).forEach { suggestion ->
                            DropdownMenuItem(
                                text = { Text(suggestion, color = onSurfaceColor, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    model = suggestion
                                    modelMenuOpen = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it.take(2400) },
                    label = { Text("System Prompt Instructions") },
                    placeholder = { Text("Define tone, expertise, and behavior...") },
                    minLines = 3,
                    maxLines = 5,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("persona_prompt_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Color Tag", style = MaterialTheme.typography.labelLarge, color = onSurfaceColor)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PersonaColorTags.palette.forEach { (label, hex) ->
                            val swatch = Color(PersonaColorTags.toColorLong(hex))
                            val selected = colorHex.equals(hex, ignoreCase = true)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) onSurfaceColor else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { colorHex = hex }
                                    .semantics { contentDescription = "Color tag $label" }
                                    .testTag("persona_color_${label.lowercase()}")
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = codename.trim()
                    if (cleanName.isNotEmpty()) {
                        onSave(
                            CustomCrewPersona(
                                id = initial?.id ?: CustomCrewPersona(codename = cleanName, role = role, systemPrompt = systemPrompt, model = model).id,
                                codename = cleanName,
                                role = role.trim().ifBlank { "Custom Agent" },
                                systemPrompt = systemPrompt.trim(),
                                model = model.trim().ifBlank { IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID },
                                colorHex = colorHex,
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                },
                enabled = codename.isNotBlank(),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_persona_button")
            ) {
                Text("Save Agent")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel", color = onSurfaceVariantColor)
            }
        }
    )
}

@Composable
fun WorkspaceExportPanel(
    threadsCount: Int,
    memoriesCount: Int,
    promptsCount: Int,
    personasCount: Int,
    panelMaxWidth: Dp,
    onExportJson: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

    ObsidianPanel(maxWidth = panelMaxWidth) {
        ObsidianSectionHeader(
            title = "Workspace Backup & Export",
            subtitle = "Download threads, messages, memories, prompt templates, custom personas, and settings as JSON"
        )
        Text(
            text = "$threadsCount threads • $memoriesCount memories • $promptsCount prompts • $personasCount custom personas. Secret API keys are automatically redacted.",
            style = MaterialTheme.typography.bodySmall,
            color = onSurfaceVariantColor
        )
        Button(
            onClick = onExportJson,
            colors = ButtonDefaults.buttonColors(
                containerColor = primaryColor,
                contentColor = onPrimaryColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("export_workspace_json_button")
        ) {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Export Workspace JSON", fontWeight = FontWeight.SemiBold)
        }
    }
}
