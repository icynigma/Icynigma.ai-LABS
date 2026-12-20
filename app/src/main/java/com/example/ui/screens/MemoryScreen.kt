package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AiSessionMemoryEntity
import com.example.data.local.MemoryFactEntity
import com.example.ui.AppUiState
import com.example.ui.base.adaptiveGridItems
import com.example.ui.theme.LocalIcynigmaGlassTokens

@Composable
fun MemoryScreen(
    state: AppUiState,
    onAddMemoryFact: (category: String, title: String, content: String) -> Unit,
    onTogglePinFact: (MemoryFactEntity) -> Unit,
    onDeleteFact: (Long) -> Unit,
    onAddSessionMemory: (memoryKey: String, summary: String, tags: String) -> Unit,
    onTogglePinSessionMemory: (AiSessionMemoryEntity) -> Unit,
    onDeleteSessionMemory: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val surfaceColor = glassTokens.panelContainerColor
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val positiveColor = glassTokens.statusPositiveColor
    val elevation = if (glassTokens.isLight) 4.dp else 1.dp

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddFactDialog by remember { mutableStateOf(false) }
    var showAddSessionMemoryDialog by remember { mutableStateOf(false) }
    val showPinned = state.preferences.isDeveloperUnlocked
    val visibleFacts = remember(state.memoryFacts, showPinned) {
        if (showPinned) state.memoryFacts else state.memoryFacts.filter { !it.isPinned }
    }
    val visibleSessionMemories = remember(state.sessionMemories, showPinned) {
        if (showPinned) state.sessionMemories else state.sessionMemories.filter { !it.isPinned }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 760.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 1160.dp else 760.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "PERSONAL MEMORY & KNOWLEDGE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = onSurfaceColor
                )
                Text(
                    text = "Personal notes, facts, and conversation memories that adapt to you",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurfaceVariantColor
                )
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = surfaceColor,
                contentColor = primaryColor,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = primaryColor
                        )
                    }
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Vault (${visibleFacts.size})") },
                    modifier = Modifier.testTag("tab_memory_vault")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Sessions (${visibleSessionMemories.size})") },
                    modifier = Modifier.testTag("tab_session_memories")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = { showAddFactDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryColor,
                                contentColor = onPrimaryColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_memory_fact_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Add Persistent Memory Fact", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (visibleFacts.isEmpty()) {
                        item {
                            Surface(
                                color = surfaceColor,
                                border = BorderStroke(1.dp, outlineColor),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.testTag("memory_facts_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Clean Slate Memory",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = onSurfaceColor
                                    )
                                    Text(
                                        text = "Icynigma starts fresh for each profile and naturally learns your preferences, style, and goals as you talk — or you can add facts here directly.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    }

                    adaptiveGridItems(visibleFacts, isWide = isWide, keySelector = { it.id }) { fact ->
                        Surface(
                            color = surfaceColor,
                            border = BorderStroke(
                                1.dp,
                                if (fact.isPinned) primaryColor.copy(alpha = 0.45f) else outlineColor
                            ),
                            shadowElevation = elevation,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = surfaceVariantColor,
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = fact.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = primaryColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Row {
                                        if (showPinned) {
                                            IconButton(
                                                onClick = { onTogglePinFact(fact) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    Icons.Default.PushPin,
                                                    contentDescription = "Pin memory fact",
                                                    tint = if (fact.isPinned) positiveColor else onSurfaceVariantColor
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteFact(fact.id) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Delete memory fact",
                                                tint = onSurfaceVariantColor
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = fact.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onSurfaceColor
                                )
                                Text(
                                    text = fact.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = onSurfaceVariantColor
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = { showAddSessionMemoryDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryColor,
                                contentColor = onPrimaryColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_session_memory_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Save AI Session Memory", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (visibleSessionMemories.isEmpty()) {
                        item {
                            Surface(
                                color = surfaceColor,
                                border = BorderStroke(1.dp, outlineColor),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.testTag("session_memories_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No Saved Conversation Memories Yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = onSurfaceColor
                                    )
                                    Text(
                                        text = "Session digests and `/remember` highlights will appear here exclusively for your profile.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    }

                    adaptiveGridItems(visibleSessionMemories, isWide = isWide, keySelector = { it.id }) { mem ->
                        Surface(
                            color = surfaceColor,
                            border = BorderStroke(
                                1.dp,
                                if (mem.isPinned) primaryColor.copy(alpha = 0.5f) else outlineColor
                            ),
                            shadowElevation = elevation,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = surfaceVariantColor,
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = "${mem.sessionTitle} • P${mem.importanceScore}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = primaryColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Row {
                                        if (showPinned) {
                                            IconButton(
                                                onClick = { onTogglePinSessionMemory(mem) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    Icons.Default.PushPin,
                                                    contentDescription = "Pin session memory",
                                                    tint = if (mem.isPinned) positiveColor else onSurfaceVariantColor
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteSessionMemory(mem.id) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Delete session memory",
                                                tint = onSurfaceVariantColor
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = mem.memoryKey,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onSurfaceColor
                                )
                                Text(
                                    text = mem.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = onSurfaceVariantColor
                                )
                                if (mem.contextTags.isNotBlank()) {
                                    Text(
                                        text = mem.contextTags,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = positiveColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddFactDialog) {
        var category by remember { mutableStateOf("User Memory") }
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFactDialog = false },
            containerColor = surfaceColor,
            title = { Text("New Memory Fact", color = onSurfaceColor) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        )
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        )
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Memory Content") },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMemoryFact(category, title, content)
                        showAddFactDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFactDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddSessionMemoryDialog) {
        var keyInput by remember { mutableStateOf("") }
        var summaryInput by remember { mutableStateOf("") }
        var tagsInput by remember { mutableStateOf("session,context") }
        AlertDialog(
            onDismissRequest = { showAddSessionMemoryDialog = false },
            containerColor = surfaceColor,
            title = { Text("Save AI Session Memory", color = onSurfaceColor) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Memory Key") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        )
                    )
                    OutlinedTextField(
                        value = summaryInput,
                        onValueChange = { summaryInput = it },
                        label = { Text("Session Summary") },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        )
                    )
                    OutlinedTextField(
                        value = tagsInput,
                        onValueChange = { tagsInput = it },
                        label = { Text("Context Tags") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = outlineColor,
                            focusedLabelColor = primaryColor,
                            unfocusedLabelColor = onSurfaceVariantColor
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSessionMemory(keyInput, summaryInput, tagsInput)
                        showAddSessionMemoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSessionMemoryDialog = false }) { Text("Cancel") }
            }
        )
    }
}
