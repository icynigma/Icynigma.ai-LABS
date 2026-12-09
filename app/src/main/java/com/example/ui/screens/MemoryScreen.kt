package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.ui.theme.LocalIcynigmaGlassTokens
import kotlinx.coroutines.launch

@Composable
fun MemoryScreen(
    state: AppUiState,
    onAddMemoryFact: (category: String, title: String, content: String) -> Unit,
    onTogglePinFact: (MemoryFactEntity) -> Unit,
    onDeleteFact: (Long) -> Unit,
    onAddSessionMemory: (memoryKey: String, summary: String, tags: String) -> Unit,
    onTogglePinSessionMemory: (AiSessionMemoryEntity) -> Unit,
    onDeleteSessionMemory: (Long) -> Unit,
    onSaveRogueFile: (name: String, content: String) -> Unit,
    onReadRogueFile: suspend (name: String) -> Result<String>,
    onDeleteRogueFile: (name: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val secondaryColor = MaterialTheme.colorScheme.secondary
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
    var editingFileName by remember { mutableStateOf<String?>(null) }
    var editingFileContent by remember { mutableStateOf("") }
    var showFileEditor by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "PERSISTENT MEMORY & ROGUE FILES",
                    style = MaterialTheme.typography.headlineMedium,
                    color = onSurfaceColor
                )
                Text(
                    text = "November 2026 [R.I] Knowledge Base & Sandboxed File CRUD",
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
                    text = { Text("Vault (${state.memoryFacts.size})") },
                    modifier = Modifier.testTag("tab_memory_vault")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Sessions (${state.sessionMemories.size})") },
                    modifier = Modifier.testTag("tab_session_memories")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Rogue (${state.rogueFiles.size})") },
                    modifier = Modifier.testTag("tab_rogue_workspace")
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

                    items(state.memoryFacts, key = { it.id }) { fact ->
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
            } else if (selectedTab == 1) {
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

                    items(state.sessionMemories, key = { it.id }) { mem ->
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
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = {
                                editingFileName = ""
                                editingFileContent = ""
                                showFileEditor = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryColor,
                                contentColor = onPrimaryColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_rogue_file_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Create Rogue Workspace File", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    items(state.rogueFiles, key = { it.name }) { file ->
                        Surface(
                            color = surfaceColor,
                            border = BorderStroke(1.dp, outlineColor),
                            shadowElevation = elevation,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        onReadRogueFile(file.name).onSuccess { content ->
                                            editingFileName = file.name
                                            editingFileContent = content
                                            showFileEditor = true
                                        }
                                    }
                                }
                                .testTag("rogue_file_${file.name}")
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
                                    Icon(Icons.Default.Description, contentDescription = null, tint = primaryColor)
                                    Column {
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = onSurfaceColor
                                        )
                                        Text(
                                            text = "${file.sizeBytes} bytes • ${file.preview.replace("\n", " ")}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteRogueFile(file.name) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete workspace file",
                                        tint = secondaryColor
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

    if (showFileEditor) {
        var nameInput by remember(editingFileName) { mutableStateOf(editingFileName.orEmpty()) }
        var bodyInput by remember(editingFileContent) { mutableStateOf(editingFileContent) }
        AlertDialog(
            onDismissRequest = { showFileEditor = false },
            containerColor = surfaceColor,
            title = {
                Text(
                    text = if (editingFileName.isNullOrBlank()) "Create Rogue File" else "Edit ${editingFileName}",
                    color = onSurfaceColor
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Filename (e.g. notes.md)") },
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
                        value = bodyInput,
                        onValueChange = { bodyInput = it },
                        label = { Text("File Content") },
                        minLines = 5,
                        maxLines = 8,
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
                        if (nameInput.isNotBlank()) {
                            onSaveRogueFile(nameInput, bodyInput)
                            showFileEditor = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor)
                ) {
                    Text("Write File")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFileEditor = false }) { Text("Cancel") }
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
