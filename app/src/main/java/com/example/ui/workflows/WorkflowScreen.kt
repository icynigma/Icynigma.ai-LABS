package com.example.ui.workflows

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.McpConnectorEntity
import com.example.domain.CustomCrewPersona
import com.example.domain.WorkflowCodec
import com.example.domain.WorkflowDefinition
import com.example.domain.WorkflowEdge
import com.example.domain.WorkflowGraph
import com.example.domain.WorkflowNode
import com.example.domain.WorkflowNodeConfig
import com.example.domain.WorkflowNodeType
import com.example.domain.WorkflowRunState
import com.example.domain.WorkflowTemplates
import com.example.domain.WorkflowViewport
import com.example.ui.theme.LocalIcynigmaGlassTokens
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun WorkflowScreen(
    workflows: List<WorkflowDefinition>,
    runState: WorkflowRunState,
    connectors: List<McpConnectorEntity>,
    customPersonas: List<CustomCrewPersona>,
    onBack: () -> Unit,
    onSaveWorkflow: (WorkflowDefinition) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    onImportWorkflowJson: (String) -> Unit,
    onRunWorkflow: (WorkflowDefinition, String) -> Unit,
    onCancelRun: () -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glass = LocalIcynigmaGlassTokens.current

    val effectiveWorkflows = remember(workflows) {
        if (workflows.isEmpty()) listOf(WorkflowTemplates.researchAndSaveTemplate()) else workflows
    }

    var activeWorkflowId by remember { mutableStateOf(effectiveWorkflows.first().id) }
    val activeWorkflow = effectiveWorkflows.firstOrNull { it.id == activeWorkflowId }
        ?: effectiveWorkflows.first()

    LaunchedEffect(workflows) {
        if (workflows.isNotEmpty() && workflows.none { it.id == activeWorkflowId }) {
            activeWorkflowId = workflows.first().id
        }
    }

    var selectedNodeId by remember(activeWorkflow.id) { mutableStateOf<String?>(null) }
    var showInspectorSheet by remember { mutableStateOf(false) }
    var showAddNodeDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }
    var showTraceDialog by remember { mutableStateOf(false) }
    var showOutlineView by remember { mutableStateOf(false) }
    var connectDialogState by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingWireSource by remember { mutableStateOf<Pair<String, String>?>(null) }
    var runInputText by remember(activeWorkflow.id) {
        mutableStateOf(
            activeWorkflow.nodes.firstOrNull { it.type == WorkflowNodeType.TRIGGER }
                ?.config?.promptTemplate.orEmpty()
        )
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = WorkflowCodec.exportSingleJson(activeWorkflow)
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open destination file")
                }.onSuccess {
                    onNotify("Exported '${activeWorkflow.name}' JSON (secrets redacted)")
                }.onFailure { err ->
                    onNotify("Export failed: ${err.message ?: "unknown error"}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read selected file")
                }.onSuccess { jsonText ->
                    onImportWorkflowJson(jsonText)
                }.onFailure { err ->
                    onNotify("Import failed: ${err.message ?: "unknown error"}")
                }
            }
        }
    }

    val validation = remember(activeWorkflow, connectors) {
        WorkflowGraph.validate(activeWorkflow, connectors)
    }

    fun mutateActive(transform: (WorkflowDefinition) -> WorkflowDefinition) {
        val next = transform(activeWorkflow).copy(updatedAt = System.currentTimeMillis())
        onSaveWorkflow(next)
    }

    fun tryConnect(sourceNodeId: String, sourcePort: String, targetNodeId: String) {
        if (sourceNodeId == targetNodeId) {
            onNotify("Cannot connect a node to itself.")
            return
        }
        val duplicate = activeWorkflow.edges.any {
            it.sourceNodeId == sourceNodeId && it.sourcePort == sourcePort && it.targetNodeId == targetNodeId
        }
        if (duplicate) {
            onNotify("Those ports are already connected.")
            return
        }
        if (WorkflowGraph.wouldCreateCycle(activeWorkflow, sourceNodeId, targetNodeId)) {
            onNotify("Connection blocked: would create a loop in the workflow.")
            return
        }
        mutateActive { wf ->
            wf.copy(
                edges = wf.edges + WorkflowEdge(
                    id = "e_${UUID.randomUUID().toString().take(8)}",
                    sourceNodeId = sourceNodeId,
                    sourcePort = sourcePort,
                    targetNodeId = targetNodeId,
                    targetPort = "in"
                )
            )
        }
        pendingWireSource = null
        onNotify("Connected nodes successfully.")
    }

    fun addNode(type: WorkflowNodeType) {
        val idx = activeWorkflow.nodes.size
        val col = idx % 3
        val row = idx / 3
        val newNode = WorkflowNode(
            id = "n_${UUID.randomUUID().toString().take(8)}",
            type = type,
            title = when (type) {
                WorkflowNodeType.TRIGGER -> "Input Trigger"
                WorkflowNodeType.AI_AGENT -> "AI Agent ${idx + 1}"
                WorkflowNodeType.TOOL_EVENT -> "Tool Event ${idx + 1}"
                WorkflowNodeType.MCP_CONNECTOR -> "MCP Call ${idx + 1}"
                WorkflowNodeType.CONDITION -> "Condition ${idx + 1}"
                WorkflowNodeType.OUTPUT -> "Final Output"
            },
            x = 60f + col * 240f,
            y = 60f + row * 160f,
            config = WorkflowNodeConfig(
                promptTemplate = if (type == WorkflowNodeType.TRIGGER) "Summarize today's AI updates" else "{{last.output}}"
            )
        )
        mutateActive { it.copy(nodes = it.nodes + newNode) }
        selectedNodeId = newNode.id
        showAddNodeDialog = false
        showInspectorSheet = true
    }

    val selectedNode = activeWorkflow.nodes.firstOrNull { it.id == selectedNodeId }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Studio Header
            Surface(
                color = glass.panelContainerColor,
                border = BorderStroke(1.dp, glass.specularBorderBrush),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("workflows_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeWorkflow.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "${activeWorkflow.nodes.size} nodes • ${activeWorkflow.edges.size} wires • Zoom ${(activeWorkflow.viewport.zoom * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (runState.isRunning) {
                            Button(
                                onClick = onCancelRun,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("workflow_stop_button")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop")
                            }
                        } else {
                            Button(
                                onClick = {
                                    onRunWorkflow(activeWorkflow, runInputText)
                                    showTraceDialog = true
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("workflow_run_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run")
                            }
                        }
                    }

                    // Accessible Toolbar Actions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = { showAddNodeDialog = true },
                            label = { Text("Add Node") },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.height(48.dp).testTag("workflow_add_node_chip")
                        )
                        FilterChip(
                            selected = showOutlineView,
                            onClick = { showOutlineView = !showOutlineView },
                            label = { Text(if (showOutlineView) "Canvas" else "Outline") },
                            leadingIcon = {
                                Icon(
                                    if (showOutlineView) Icons.Default.Hub else Icons.AutoMirrored.Filled.FormatListBulleted,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.height(48.dp).testTag("workflow_outline_toggle")
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showLibraryDialog = true },
                            label = { Text("Library") },
                            leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.height(48.dp).testTag("workflow_library_chip")
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showTraceDialog = true },
                            label = { Text("Trace") },
                            leadingIcon = { Icon(Icons.Default.Timeline, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.height(48.dp).testTag("workflow_trace_chip")
                        )
                        IconButton(
                            onClick = {
                                mutateActive { wf ->
                                    wf.copy(viewport = wf.viewport.copy(zoom = (wf.viewport.zoom - 0.15f).coerceIn(0.5f, 2.0f)))
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("workflow_zoom_out")
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out canvas")
                        }
                        IconButton(
                            onClick = {
                                mutateActive { wf ->
                                    wf.copy(viewport = wf.viewport.copy(zoom = (wf.viewport.zoom + 0.15f).coerceIn(0.5f, 2.0f)))
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("workflow_zoom_in")
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in canvas")
                        }
                        IconButton(
                            onClick = {
                                mutateActive { wf -> wf.copy(viewport = WorkflowViewport(panX = 0f, panY = 0f, zoom = 1.0f)) }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("workflow_fit_canvas")
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset canvas view")
                        }
                        IconButton(
                            onClick = { exportLauncher.launch(WorkflowCodec.suggestedFileName(activeWorkflow)) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("workflow_export_json")
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = "Export workflow JSON")
                        }
                        IconButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("workflow_import_json")
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = "Import workflow JSON")
                        }
                    }

                    // Run Input Prompt Field
                    OutlinedTextField(
                        value = runInputText,
                        onValueChange = { runInputText = it },
                        label = { Text("Run Input ({{input}})") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .testTag("workflow_run_input")
                    )
                }
            }

            // Polite Live Region for TalkBack Run Status & Pending Wire Guidance
            AnimatedVisibility(visible = runState.announcementText.isNotBlank() || pendingWireSource != null || !validation.isValid) {
                val bannerText = when {
                    pendingWireSource != null -> "Tap an input port to complete wire, or tap the armed output port to cancel."
                    !validation.isValid -> validation.errors.first()
                    else -> runState.announcementText
                }
                val bannerColor = if (!validation.isValid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                Surface(
                    color = bannerColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelMedium,
                        color = bannerColor,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Adaptive Main Studio Area (Single-Pane Phone vs Split Canvas + Inspector on Tablet/Expanded)
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isExpanded = maxWidth >= 840.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (showOutlineView) {
                            WorkflowAccessibleOutlineView(
                                workflow = activeWorkflow,
                                orderedNodeIds = validation.orderedNodeIds,
                                runState = runState,
                                selectedNodeId = selectedNodeId,
                                onSelectAndEditNode = { id ->
                                    selectedNodeId = id
                                    showInspectorSheet = true
                                },
                                onRequestConnectDialog = { id, port -> connectDialogState = id to port },
                                onDisconnectEdge = { edgeId ->
                                    mutateActive { wf -> wf.copy(edges = wf.edges.filterNot { it.id == edgeId }) }
                                },
                                onDeleteNode = { id ->
                                    mutateActive { wf ->
                                        wf.copy(
                                            nodes = wf.nodes.filterNot { it.id == id },
                                            edges = wf.edges.filterNot { it.sourceNodeId == id || it.targetNodeId == id }
                                        )
                                    }
                                    if (selectedNodeId == id) selectedNodeId = null
                                }
                            )
                        } else {
                            WorkflowSpatialCanvas(
                                workflow = activeWorkflow,
                                runState = runState,
                                selectedNodeId = selectedNodeId,
                                pendingWireSource = pendingWireSource,
                                onSelectNode = { id ->
                                    selectedNodeId = id
                                    if (!isExpanded) showInspectorSheet = true
                                },
                                onMoveNode = { nodeId, newX, newY ->
                                    mutateActive { wf ->
                                        wf.copy(
                                            nodes = wf.nodes.map { if (it.id == nodeId) it.copy(x = newX, y = newY) else it }
                                        )
                                    }
                                },
                                onUpdateViewport = { vp -> mutateActive { it.copy(viewport = vp) } },
                                onPortTap = { nodeId, port, isInput ->
                                    if (isInput) {
                                        val armed = pendingWireSource
                                        if (armed != null) {
                                            tryConnect(armed.first, armed.second, nodeId)
                                        } else {
                                            onNotify("Tap an output port on another node first, or use Edit → Wire.")
                                        }
                                    } else {
                                        pendingWireSource = if (pendingWireSource == (nodeId to port)) {
                                            null
                                        } else {
                                            nodeId to port
                                        }
                                    }
                                },
                                onRequestConnectDialog = { id, port -> connectDialogState = id to port },
                                onDisconnectEdge = { edgeId ->
                                    mutateActive { wf -> wf.copy(edges = wf.edges.filterNot { it.id == edgeId }) }
                                },
                                onDeleteNode = { id ->
                                    mutateActive { wf ->
                                        wf.copy(
                                            nodes = wf.nodes.filterNot { it.id == id },
                                            edges = wf.edges.filterNot { it.sourceNodeId == id || it.targetNodeId == id }
                                        )
                                    }
                                    if (selectedNodeId == id) selectedNodeId = null
                                },
                                onEditNode = { id ->
                                    selectedNodeId = id
                                    showInspectorSheet = true
                                }
                            )
                        }
                    }

                    if (isExpanded && selectedNode != null) {
                        WorkflowNodeInspectorPanel(
                            node = selectedNode,
                            workflow = activeWorkflow,
                            connectors = connectors,
                            customPersonas = customPersonas,
                            nodeResult = runState.nodeResults[selectedNode.id],
                            onUpdateNode = { updated ->
                                mutateActive { wf ->
                                    wf.copy(nodes = wf.nodes.map { if (it.id == updated.id) updated else it })
                                }
                            },
                            onDeleteNode = { id ->
                                mutateActive { wf ->
                                    wf.copy(
                                        nodes = wf.nodes.filterNot { it.id == id },
                                        edges = wf.edges.filterNot { it.sourceNodeId == id || it.targetNodeId == id }
                                    )
                                }
                                selectedNodeId = null
                            },
                            onRequestConnect = { id, port -> connectDialogState = id to port },
                            onDisconnectEdge = { edgeId ->
                                mutateActive { wf -> wf.copy(edges = wf.edges.filterNot { it.id == edgeId }) }
                            },
                            modifier = Modifier
                                .width(340.dp)
                                .fillMaxHeight()
                                .padding(12.dp)
                        )
                    }
                }

                // Compact-screen Inspector Dialog
                if (!isExpanded && showInspectorSheet && selectedNode != null) {
                    AlertDialog(
                        onDismissRequest = { showInspectorSheet = false },
                        containerColor = glass.panelContainerColor,
                        confirmButton = {
                            TextButton(onClick = { showInspectorSheet = false }) { Text("Done") }
                        },
                        text = {
                            WorkflowNodeInspectorPanel(
                                node = selectedNode,
                                workflow = activeWorkflow,
                                connectors = connectors,
                                customPersonas = customPersonas,
                                nodeResult = runState.nodeResults[selectedNode.id],
                                onUpdateNode = { updated ->
                                    mutateActive { wf ->
                                        wf.copy(nodes = wf.nodes.map { if (it.id == updated.id) updated else it })
                                    }
                                },
                                onDeleteNode = { id ->
                                    mutateActive { wf ->
                                        wf.copy(
                                            nodes = wf.nodes.filterNot { it.id == id },
                                            edges = wf.edges.filterNot { it.sourceNodeId == id || it.targetNodeId == id }
                                        )
                                    }
                                    selectedNodeId = null
                                    showInspectorSheet = false
                                },
                                onRequestConnect = { id, port -> connectDialogState = id to port },
                                onDisconnectEdge = { edgeId ->
                                    mutateActive { wf -> wf.copy(edges = wf.edges.filterNot { it.id == edgeId }) }
                                },
                                onClose = { showInspectorSheet = false }
                            )
                        }
                    )
                }
            }
        }
    }

    if (showAddNodeDialog) {
        AddWorkflowNodeDialog(
            onAddNode = ::addNode,
            onDismiss = { showAddNodeDialog = false }
        )
    }

    connectDialogState?.let { (srcId, srcPort) ->
        val srcNode = activeWorkflow.nodes.firstOrNull { it.id == srcId }
        if (srcNode != null) {
            ConnectNodesDialog(
                sourceNode = srcNode,
                sourcePort = srcPort,
                candidateNodes = activeWorkflow.nodes,
                existingEdges = activeWorkflow.edges,
                onConnect = { sId, sPort, tId -> tryConnect(sId, sPort, tId) },
                onDisconnectEdge = { edgeId ->
                    mutateActive { wf -> wf.copy(edges = wf.edges.filterNot { it.id == edgeId }) }
                },
                onDismiss = { connectDialogState = null }
            )
        }
    }

    if (showLibraryDialog) {
        WorkflowLibraryDialog(
            workflows = effectiveWorkflows,
            activeWorkflowId = activeWorkflow.id,
            onSelectWorkflow = { id ->
                activeWorkflowId = id
                showLibraryDialog = false
            },
            onCreateFromTemplate = { tpl ->
                val fresh = tpl.copy(
                    id = "wf_${UUID.randomUUID().toString().take(8)}",
                    updatedAt = System.currentTimeMillis()
                )
                onSaveWorkflow(fresh)
                activeWorkflowId = fresh.id
                showLibraryDialog = false
            },
            onCreateBlank = {
                val blank = WorkflowDefinition(
                    id = "wf_${UUID.randomUUID().toString().take(8)}",
                    name = "Workflow ${effectiveWorkflows.size + 1}",
                    nodes = listOf(
                        WorkflowNode(
                            id = "trigger_${UUID.randomUUID().toString().take(4)}",
                            type = WorkflowNodeType.TRIGGER,
                            title = "Manual Input",
                            x = 60f,
                            y = 140f,
                            config = WorkflowNodeConfig(promptTemplate = "Hello Icynigma!")
                        )
                    )
                )
                onSaveWorkflow(blank)
                activeWorkflowId = blank.id
                showLibraryDialog = false
            },
            onDuplicateWorkflow = { id ->
                val src = effectiveWorkflows.firstOrNull { it.id == id } ?: return@WorkflowLibraryDialog
                val copy = src.copy(
                    id = "wf_${UUID.randomUUID().toString().take(8)}",
                    name = "${src.name} (Copy)",
                    updatedAt = System.currentTimeMillis()
                )
                onSaveWorkflow(copy)
                activeWorkflowId = copy.id
                showLibraryDialog = false
            },
            onDeleteWorkflow = { id ->
                onDeleteWorkflow(id)
                if (activeWorkflowId == id) {
                    activeWorkflowId = effectiveWorkflows.firstOrNull { it.id != id }?.id ?: ""
                }
            },
            onDismiss = { showLibraryDialog = false }
        )
    }

    if (showTraceDialog) {
        WorkflowRunTraceDialog(
            workflow = activeWorkflow,
            runState = runState,
            onRunAgain = { onRunWorkflow(activeWorkflow, runInputText) },
            onDismiss = { showTraceDialog = false }
        )
    }
}
