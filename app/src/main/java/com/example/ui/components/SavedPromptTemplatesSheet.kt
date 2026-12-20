package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.IcynigmaRepository
import com.example.data.local.PromptTemplateEntity
import com.example.ui.theme.LocalIcynigmaGlassTokens

/**
 * Swipeable Material 3 bottom sheet housing built-in and user-created prompt templates
 * stored offline in Room. Tapping a template fills the Chat prompt bar for quick editing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedPromptTemplatesSheet(
    templates: List<PromptTemplateEntity>,
    onSelectTemplate: (PromptTemplateEntity) -> Unit,
    onSaveNewTemplate: (title: String, category: String, content: String) -> Unit,
    onUpdateTemplate: (existing: PromptTemplateEntity, title: String, category: String, content: String) -> Unit,
    onDeleteTemplate: (PromptTemplateEntity) -> Unit,
    onRestorePresets: () -> Unit,
    onDismiss: () -> Unit,
    isCloudSignedIn: Boolean = false
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var isEditorOpen by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<PromptTemplateEntity?>(null) }
    var templatePendingDelete by remember { mutableStateOf<PromptTemplateEntity?>(null) }

    var draftTitle by remember { mutableStateOf("") }
    var draftCategory by remember { mutableStateOf("Custom") }
    var draftContent by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val editableCategories = remember {
        IcynigmaRepository.templateCategories.filter { it != "All" }
    }

    val filteredTemplates = remember(templates, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        templates.filter { tpl ->
            val matchesCat = selectedCategory == "All" || tpl.category.equals(selectedCategory, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                tpl.title.lowercase().contains(q) ||
                tpl.content.lowercase().contains(q) ||
                tpl.category.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    fun openNewEditor() {
        editingTemplate = null
        draftTitle = ""
        draftCategory = if (selectedCategory != "All") selectedCategory else "Custom"
        draftContent = ""
        validationError = null
        isEditorOpen = true
    }

    fun openEditEditor(tpl: PromptTemplateEntity) {
        editingTemplate = tpl
        draftTitle = tpl.title
        draftCategory = tpl.category.takeIf { it in editableCategories } ?: "Custom"
        draftContent = tpl.content
        validationError = null
        isEditorOpen = true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = cs.primary.copy(alpha = 0.55f))
        },
        containerColor = cs.surface,
        contentColor = cs.onSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .heightIn(max = 560.dp)
                .testTag("prompt_templates_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isEditorOpen) {
                        IconButton(
                            onClick = {
                                isEditorOpen = false
                                validationError = null
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("template_editor_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to templates",
                                tint = cs.onSurface
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = when {
                                isEditorOpen && editingTemplate != null -> "Edit Template"
                                isEditorOpen -> "New Template"
                                else -> "Prompt Templates"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = cs.onSurface
                        )
                        if (!isEditorOpen) {
                            Text(
                                text = if (isCloudSignedIn) {
                                    "Tap a card to fill • Synced with Firebase Cloud"
                                } else {
                                    "Tap a card to fill the prompt bar • Saved offline"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = glassTokens.textMutedColor
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isEditorOpen) {
                        IconButton(
                            onClick = onRestorePresets,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("restore_template_presets_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = "Restore starter presets",
                                tint = cs.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_prompt_templates_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close prompt templates",
                            tint = cs.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = isEditorOpen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "prompt_templates_mode"
            ) { editorVisible ->
                if (editorVisible) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = draftTitle,
                            onValueChange = {
                                draftTitle = it.take(64)
                                validationError = null
                            },
                            label = { Text("Template Title") },
                            placeholder = { Text("e.g., Architecture Review") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = cs.primary,
                                unfocusedBorderColor = cs.outline,
                                focusedLabelColor = cs.primary,
                                cursorColor = cs.primary
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("template_title_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Category",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                editableCategories.forEach { cat ->
                                    val selected = draftCategory.equals(cat, ignoreCase = true)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { draftCategory = cat },
                                        label = { Text(cat) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = cs.surfaceVariant.copy(alpha = 0.65f),
                                            labelColor = cs.onSurfaceVariant,
                                            selectedContainerColor = cs.primary.copy(alpha = 0.20f),
                                            selectedLabelColor = cs.primary
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = cs.outline,
                                            selectedBorderColor = cs.primary
                                        ),
                                        modifier = Modifier.testTag("template_editor_cat_${cat.lowercase()}")
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = draftContent,
                            onValueChange = {
                                draftContent = it.take(2_500)
                                validationError = null
                            },
                            label = { Text("Prompt Text") },
                            placeholder = { Text("Write reusable instructions, using [placeholders] where needed...") },
                            minLines = 4,
                            maxLines = 7,
                            supportingText = {
                                Text(
                                    text = "${draftContent.length} / 2,500 chars",
                                    color = glassTokens.textMutedColor
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = cs.primary,
                                unfocusedBorderColor = cs.outline,
                                focusedLabelColor = cs.primary,
                                cursorColor = cs.primary
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("template_content_input")
                        )

                        if (validationError != null) {
                            Text(
                                text = validationError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.error,
                                modifier = Modifier.testTag("template_validation_error")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isEditorOpen = false
                                    validationError = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("template_cancel_button")
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    val cleanTitle = draftTitle.trim()
                                    val cleanContent = draftContent.trim()
                                    if (cleanTitle.isEmpty() || cleanContent.isEmpty()) {
                                        validationError = "Please enter both a title and prompt text."
                                        return@Button
                                    }
                                    val existing = editingTemplate
                                    if (existing != null) {
                                        onUpdateTemplate(existing, cleanTitle, draftCategory, cleanContent)
                                    } else {
                                        onSaveNewTemplate(cleanTitle, draftCategory, cleanContent)
                                    }
                                    isEditorOpen = false
                                    validationError = null
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = cs.primary,
                                    contentColor = cs.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("template_save_button")
                            ) {
                                Text(if (editingTemplate != null) "Save Changes" else "Save Template")
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Search + New button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search templates...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = cs.primary,
                                    unfocusedBorderColor = cs.outline,
                                    focusedContainerColor = cs.surfaceContainerLowest,
                                    unfocusedContainerColor = cs.surfaceContainerLowest,
                                    cursorColor = cs.primary
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("template_search_input")
                            )
                            Button(
                                onClick = ::openNewEditor,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = cs.primary,
                                    contentColor = cs.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("new_template_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("New")
                            }
                        }

                        // Category Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IcynigmaRepository.templateCategories.forEach { cat ->
                                val selected = selectedCategory.equals(cat, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = cs.surfaceVariant.copy(alpha = 0.65f),
                                        labelColor = cs.onSurfaceVariant,
                                        selectedContainerColor = cs.primary.copy(alpha = 0.20f),
                                        selectedLabelColor = cs.primary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = cs.outline,
                                        selectedBorderColor = cs.primary
                                    ),
                                    modifier = Modifier.testTag("template_filter_cat_${cat.lowercase()}")
                                )
                            }
                        }

                        // List / Empty State
                        if (filteredTemplates.isEmpty()) {
                            Surface(
                                color = cs.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.6f)),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                                    .testTag("templates_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "No matching templates",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = cs.onSurface
                                    )
                                    Text(
                                        text = "Try another filter, create a custom template, or restore starter presets.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glassTokens.textMutedColor
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                items(filteredTemplates, key = { it.id }) { tpl ->
                                    PromptTemplateCard(
                                        template = tpl,
                                        onUse = { onSelectTemplate(tpl) },
                                        onEdit = { openEditEditor(tpl) },
                                        onDelete = { templatePendingDelete = tpl }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    templatePendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { templatePendingDelete = null },
            containerColor = cs.surface,
            titleContentColor = cs.onSurface,
            textContentColor = cs.onSurfaceVariant,
            title = { Text("Delete template?") },
            text = { Text("Remove \"${pending.title}\" from your saved offline templates?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTemplate(pending)
                        templatePendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_template_button")
                ) {
                    Text("Delete", color = cs.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { templatePendingDelete = null },
                    modifier = Modifier.testTag("cancel_delete_template_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PromptTemplateCard(
    template: PromptTemplateEntity,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val cs = MaterialTheme.colorScheme

    Surface(
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.65f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUse)
            .testTag("prompt_template_card_${template.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = template.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = if (template.isPreset) cs.primary.copy(alpha = 0.14f) else cs.secondary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (template.isPreset) template.category else "${template.category} • Custom",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (template.isPreset) cs.primary else cs.secondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_template_button_${template.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit ${template.title}",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_template_button_${template.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete ${template.title}",
                            tint = cs.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Box(modifier = Modifier.padding(end = 8.dp)) {
                Text(
                    text = template.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = glassTokens.textMutedColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
