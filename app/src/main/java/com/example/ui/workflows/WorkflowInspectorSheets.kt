package com.example.ui.workflows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.McpConnectorEntity
import com.example.domain.ConditionOperator
import com.example.domain.CrewMember
import com.example.domain.CustomCrewPersona
import com.example.domain.WorkflowDefinition
import com.example.domain.WorkflowEdge
import com.example.domain.WorkflowNode
import com.example.domain.WorkflowNodeResult
import com.example.domain.WorkflowNodeRunStatus
import com.example.domain.WorkflowNodeType
import com.example.domain.WorkflowRunState
import com.example.domain.WorkflowTemplates
import com.example.domain.WorkflowToolAction
import com.example.ui.theme.LocalIcynigmaGlassTokens

@Composable
fun AddWorkflowNodeDialog(
    onAddNode: (WorkflowNodeType) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalIcynigmaGlassTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.panelContainerColor,
        title = {
            Text(
                text = "Add Workflow Node",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkflowNodeType.entries.forEach { type ->
                    val description = when (type) {
                        WorkflowNodeType.TRIGGER -> "Starts the workflow with manual text or prompt"
                        WorkflowNodeType.AI_AGENT -> "Runs a built-in Mind Mode or custom persona"
                        WorkflowNodeType.TOOL_EVENT -> "Web search, webpage reader, Vault save, SFX, or TTS"
                        WorkflowNodeType.MCP_CONNECTOR -> "Calls a saved MCP JSON-RPC or REST webhook tool"
                        WorkflowNodeType.CONDITION -> "Splits flow into True and False branches"
                        WorkflowNodeType.OUTPUT -> "Captures final output, optional chat post or TTS"
                    }
                    Surface(
                        onClick = { onAddNode(type) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, glass.panelBorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_node_${type.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = nodeAccentColor(type).copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = type.shortCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = nodeAccentColor(type),
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(type.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ConnectNodesDialog(
    sourceNode: WorkflowNode,
    sourcePort: String,
    candidateNodes: List<WorkflowNode>,
    existingEdges: List<WorkflowEdge>,
    onConnect: (sourceNodeId: String, sourcePort: String, targetNodeId: String) -> Unit,
    onDisconnectEdge: (edgeId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalIcynigmaGlassTokens.current
    val outgoingForNode = existingEdges.filter { it.sourceNodeId == sourceNode.id && it.sourcePort == sourcePort }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.panelContainerColor,
        title = {
            Text(
                text = "Wire '${sourceNode.title}' (${sourcePort.uppercase()})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (outgoingForNode.isNotEmpty()) {
                    Text(
                        text = "Current Connections",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    outgoingForNode.forEach { edge ->
                        val targetName = candidateNodes.firstOrNull { it.id == edge.targetNodeId }?.title
                            ?: edge.targetNodeId
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("→ $targetName", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { onDisconnectEdge(edge.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = "Disconnect wire to $targetName")
                            }
                        }
                    }
                }

                Text(
                    text = "Connect To Node",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                val eligible = candidateNodes.filter { it.id != sourceNode.id && it.acceptsInput }
                if (eligible.isEmpty()) {
                    Text(
                        text = "Add another non-Trigger node to connect this output.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    eligible.forEach { target ->
                        val alreadyConnected = outgoingForNode.any { it.targetNodeId == target.id }
                        OutlinedButton(
                            onClick = { onConnect(sourceNode.id, sourcePort, target.id) },
                            enabled = !alreadyConnected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("connect_target_${target.id}")
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (alreadyConnected) "${target.title} (Connected)" else "${target.title} (${target.type.shortCode})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun WorkflowLibraryDialog(
    workflows: List<WorkflowDefinition>,
    activeWorkflowId: String,
    onSelectWorkflow: (String) -> Unit,
    onCreateFromTemplate: (WorkflowDefinition) -> Unit,
    onCreateBlank: () -> Unit,
    onDuplicateWorkflow: (String) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalIcynigmaGlassTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.panelContainerColor,
        title = {
            Text(
                text = "Workflows & Templates",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCreateBlank,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("workflow_create_blank_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Blank Workflow")
                }

                if (workflows.isNotEmpty()) {
                    Text(
                        text = "Saved Locally (${workflows.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    workflows.forEach { wf ->
                        val active = wf.id == activeWorkflowId
                        Surface(
                            onClick = { onSelectWorkflow(wf.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else glass.panelBorderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(wf.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${wf.nodes.size} nodes • ${wf.edges.size} wires",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = { onDuplicateWorkflow(wf.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("Copy")
                                }
                                if (workflows.size > 1) {
                                    IconButton(
                                        onClick = { onDeleteWorkflow(wf.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${wf.name}")
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Starter Templates",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                WorkflowTemplates.all().forEach { tpl ->
                    Surface(
                        onClick = { onCreateFromTemplate(tpl) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, glass.panelBorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workflow_template_${tpl.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                tpl.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkflowNodeInspectorPanel(
    node: WorkflowNode,
    workflow: WorkflowDefinition,
    connectors: List<McpConnectorEntity>,
    customPersonas: List<CustomCrewPersona>,
    nodeResult: WorkflowNodeResult?,
    onUpdateNode: (WorkflowNode) -> Unit,
    onDeleteNode: (String) -> Unit,
    onRequestConnect: (sourceNodeId: String, sourcePort: String) -> Unit,
    onDisconnectEdge: (String) -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalIcynigmaGlassTokens.current
    var title by remember(node.id) { mutableStateOf(node.title) }
    var promptTemplate by remember(node.id) { mutableStateOf(node.config.promptTemplate) }
    var conditionValue by remember(node.id) { mutableStateOf(node.config.conditionValue) }
    var mcpToolName by remember(node.id) { mutableStateOf(node.config.mcpToolName) }
    var memoryTitle by remember(node.id) { mutableStateOf(node.config.memoryTitle) }
    var memoryCategory by remember(node.id) { mutableStateOf(node.config.memoryCategory) }

    val upstreamNodes = workflow.nodes.filter { it.id != node.id }
    val incomingEdges = workflow.edges.filter { it.targetNodeId == node.id }
    val outgoingEdges = workflow.edges.filter { it.sourceNodeId == node.id }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = glass.panelContainerColor.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, glass.specularBorderBrush),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = nodeAccentColor(node.type))
                    Text(
                        text = node.type.label,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Row {
                    IconButton(
                        onClick = { onDeleteNode(node.id) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inspector_delete_node_button")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete node ${node.title}", tint = MaterialTheme.colorScheme.error)
                    }
                    if (onClose != null) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close node inspector")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    onUpdateNode(node.copy(title = it.take(60)))
                },
                label = { Text("Node Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspector_title_input")
            )

            // Type-specific controls
            when (node.type) {
                WorkflowNodeType.AI_AGENT -> {
                    Text("Persona / Mind Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = node.config.personaId == "auto",
                            onClick = { onUpdateNode(node.copy(config = node.config.copy(personaId = "auto"))) },
                            label = { Text("Auto") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        CrewMember.entries.forEach { crew ->
                            val id = crew.name.lowercase()
                            FilterChip(
                                selected = node.config.personaId.equals(id, ignoreCase = true),
                                onClick = { onUpdateNode(node.copy(config = node.config.copy(personaId = id))) },
                                label = { Text(crew.codename) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        customPersonas.forEach { persona ->
                            FilterChip(
                                selected = node.config.personaId == persona.id,
                                onClick = { onUpdateNode(node.copy(config = node.config.copy(personaId = persona.id))) },
                                label = { Text(persona.codename) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                WorkflowNodeType.TOOL_EVENT -> {
                    Text("Tool Action", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        WorkflowToolAction.entries.forEach { action ->
                            FilterChip(
                                selected = node.config.toolAction == action,
                                onClick = { onUpdateNode(node.copy(config = node.config.copy(toolAction = action))) },
                                label = { Text(action.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    if (node.config.toolAction == WorkflowToolAction.SAVE_MEMORY) {
                        OutlinedTextField(
                            value = memoryTitle,
                            onValueChange = {
                                memoryTitle = it
                                onUpdateNode(node.copy(config = node.config.copy(memoryTitle = it)))
                            },
                            label = { Text("Vault Fact Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = memoryCategory,
                            onValueChange = {
                                memoryCategory = it
                                onUpdateNode(node.copy(config = node.config.copy(memoryCategory = it)))
                            },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                WorkflowNodeType.MCP_CONNECTOR -> {
                    Text("MCP / REST Connector", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (connectors.isEmpty()) {
                        Text(
                            text = "No connectors saved yet. Add one in Settings → Connectors & MCP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.statusWarningColor
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            connectors.forEach { conn ->
                                FilterChip(
                                    selected = node.config.connectorId == conn.id,
                                    onClick = {
                                        val firstTool = conn.discoveredTools.split(",").map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "query"
                                        mcpToolName = firstTool
                                        onUpdateNode(
                                            node.copy(
                                                config = node.config.copy(
                                                    connectorId = conn.id,
                                                    connectorNameHint = conn.name,
                                                    mcpToolName = firstTool
                                                )
                                            )
                                        )
                                    },
                                    label = { Text(conn.name) },
                                    leadingIcon = { Icon(Icons.Default.Hub, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = mcpToolName,
                        onValueChange = {
                            mcpToolName = it
                            onUpdateNode(node.copy(config = node.config.copy(mcpToolName = it)))
                        },
                        label = { Text("Tool Name (JSON-RPC)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                WorkflowNodeType.CONDITION -> {
                    Text("Condition Operator", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConditionOperator.entries.forEach { op ->
                            FilterChip(
                                selected = node.config.conditionOperator == op,
                                onClick = { onUpdateNode(node.copy(config = node.config.copy(conditionOperator = op))) },
                                label = { Text(op.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    if (node.config.conditionOperator != ConditionOperator.NOT_EMPTY) {
                        OutlinedTextField(
                            value = conditionValue,
                            onValueChange = {
                                conditionValue = it
                                onUpdateNode(node.copy(config = node.config.copy(conditionValue = it)))
                            },
                            label = { Text("Match Value / Pattern") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                WorkflowNodeType.OUTPUT -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Also post result to Chat", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = node.config.sendToChat,
                            onCheckedChange = { onUpdateNode(node.copy(config = node.config.copy(sendToChat = it))) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Speak output aloud (TTS)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = node.config.speakOutput,
                            onCheckedChange = { onUpdateNode(node.copy(config = node.config.copy(speakOutput = it))) }
                        )
                    }
                }
                WorkflowNodeType.TRIGGER -> Unit
            }

            OutlinedTextField(
                value = promptTemplate,
                onValueChange = {
                    promptTemplate = it
                    onUpdateNode(node.copy(config = node.config.copy(promptTemplate = it)))
                },
                label = {
                    Text(if (node.type == WorkflowNodeType.TRIGGER) "Default Input Text" else "Prompt / Input Template")
                },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspector_prompt_input")
            )

            // Quick variable insertion chips
            if (node.type != WorkflowNodeType.TRIGGER) {
                Text("Insert Variable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tokens = buildList {
                        add("{{input}}")
                        add("{{last.output}}")
                        upstreamNodes.take(5).forEach { add("{{${it.id}.output}}") }
                    }
                    tokens.forEach { token ->
                        Surface(
                            onClick = {
                                val next = if (promptTemplate.isBlank()) token else "$promptTemplate $token"
                                promptTemplate = next
                                onUpdateNode(node.copy(config = node.config.copy(promptTemplate = next)))
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, glass.panelBorderColor),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = token,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Accessible Wire Management
            if (node.outputPorts.isNotEmpty()) {
                Text("Outgoing Wires", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    node.outputPorts.forEach { port ->
                        OutlinedButton(
                            onClick = { onRequestConnect(node.id, port) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Wire ${port.uppercase()}")
                        }
                    }
                }
            }

            if (incomingEdges.isNotEmpty() || outgoingEdges.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    (incomingEdges + outgoingEdges).forEach { edge ->
                        val isOut = edge.sourceNodeId == node.id
                        val peerId = if (isOut) edge.targetNodeId else edge.sourceNodeId
                        val peerTitle = workflow.nodes.firstOrNull { it.id == peerId }?.title ?: peerId
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isOut) "OUT (${edge.sourcePort}) → $peerTitle" else "IN ← $peerTitle (${edge.sourcePort})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDisconnectEdge(edge.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = "Disconnect wire with $peerTitle", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Last Node Result
            if (nodeResult != null && nodeResult.status != WorkflowNodeRunStatus.IDLE) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, statusColor(nodeResult.status).copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${nodeResult.status.label} • ${nodeResult.durationMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor(nodeResult.status),
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = nodeResult.errorMessage ?: nodeResult.outputText.ifBlank { "(empty)" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WorkflowRunTraceDialog(
    workflow: WorkflowDefinition,
    runState: WorkflowRunState,
    onRunAgain: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalIcynigmaGlassTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.panelContainerColor,
        title = {
            Text(
                text = "Execution Trace",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (runState.summaryError != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(runState.summaryError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(workflow.nodes, key = { it.id }) { node ->
                        val res = runState.nodeResults[node.id]
                        val st = res?.status ?: WorkflowNodeRunStatus.IDLE
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, statusColor(st).copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    contentDescription = "${node.title}, ${st.label}, ${res?.durationMs ?: 0} milliseconds"
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val icon = when (st) {
                                        WorkflowNodeRunStatus.SUCCESS -> Icons.Default.CheckCircle
                                        WorkflowNodeRunStatus.ERROR -> Icons.Default.ErrorOutline
                                        WorkflowNodeRunStatus.SKIPPED -> Icons.Default.SkipNext
                                        WorkflowNodeRunStatus.RUNNING -> Icons.Default.Psychology
                                        WorkflowNodeRunStatus.IDLE -> Icons.Default.PlayArrow
                                    }
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = statusColor(st))
                                    Text(node.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text(
                                        text = if (res != null && res.durationMs > 0) "${res.durationMs}ms" else st.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = statusColor(st)
                                    )
                                }
                                val preview = res?.errorMessage ?: res?.outputText
                                if (!preview.isNullOrBlank()) {
                                    Text(
                                        text = preview.take(360),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                onClick = onRunAgain,
                enabled = !runState.isRunning,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Run Again")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
