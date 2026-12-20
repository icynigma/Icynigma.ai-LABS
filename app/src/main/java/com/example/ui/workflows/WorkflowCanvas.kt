package com.example.ui.workflows

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.domain.WorkflowDefinition
import com.example.domain.WorkflowNode
import com.example.domain.WorkflowNodeRunStatus
import com.example.domain.WorkflowNodeType
import com.example.domain.WorkflowRunState
import com.example.domain.WorkflowViewport
import com.example.ui.theme.LocalIcynigmaGlassTokens
import kotlin.math.roundToInt

private val NODE_WIDTH_DP = 210.dp
private val NODE_HEIGHT_DP = 112.dp
private const val NUDGE_STEP_PX = 40f

@Composable
fun nodeAccentColor(type: WorkflowNodeType): Color {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalIcynigmaGlassTokens.current
    return when (type) {
        WorkflowNodeType.TRIGGER -> scheme.primary
        WorkflowNodeType.AI_AGENT -> scheme.tertiary
        WorkflowNodeType.TOOL_EVENT -> glass.statusWarningColor
        WorkflowNodeType.MCP_CONNECTOR -> glass.statusPositiveColor
        WorkflowNodeType.CONDITION -> scheme.secondary
        WorkflowNodeType.OUTPUT -> scheme.onSurface
    }
}

@Composable
fun statusColor(status: WorkflowNodeRunStatus): Color {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalIcynigmaGlassTokens.current
    return when (status) {
        WorkflowNodeRunStatus.IDLE -> scheme.outline
        WorkflowNodeRunStatus.RUNNING -> scheme.primary
        WorkflowNodeRunStatus.SUCCESS -> glass.statusPositiveColor
        WorkflowNodeRunStatus.SKIPPED -> glass.statusWarningColor
        WorkflowNodeRunStatus.ERROR -> scheme.error
    }
}

@Composable
fun WorkflowSpatialCanvas(
    workflow: WorkflowDefinition,
    runState: WorkflowRunState,
    selectedNodeId: String?,
    pendingWireSource: Pair<String, String>?,
    onSelectNode: (String) -> Unit,
    onMoveNode: (nodeId: String, newX: Float, newY: Float) -> Unit,
    onUpdateViewport: (WorkflowViewport) -> Unit,
    onPortTap: (nodeId: String, port: String, isInput: Boolean) -> Unit,
    onRequestConnectDialog: (nodeId: String, port: String) -> Unit,
    onDisconnectEdge: (edgeId: String) -> Unit,
    onDeleteNode: (nodeId: String) -> Unit,
    onEditNode: (nodeId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalIcynigmaGlassTokens.current
    val density = LocalDensity.current
    val nodeWpx = with(density) { NODE_WIDTH_DP.toPx() }
    val nodeHpx = with(density) { NODE_HEIGHT_DP.toPx() }
    val gridStepPx = with(density) { 28.dp.toPx() }

    val pulseTransition = rememberInfiniteTransition(label = "wire_pulse")
    val dashOffset by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 40f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dash_offset"
    )

    val vp = workflow.viewport
    val zoom = vp.zoom.coerceIn(0.5f, 2.0f)
    val nodeById = workflow.nodes.associateBy { it.id }

    val primaryColor = MaterialTheme.colorScheme.primary
    val positiveColor = glass.statusPositiveColor
    val warningColor = glass.statusWarningColor
    val dotColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (glass.isLight) 0.55f else 0.35f)
    val idleWireColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backdropBrush)
            .pointerInput(workflow.id, vp.panX, vp.panY, zoom) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    val nextZoom = (zoom * gestureZoom).coerceIn(0.5f, 2.0f)
                    onUpdateViewport(
                        WorkflowViewport(
                            panX = vp.panX + pan.x,
                            panY = vp.panY + pan.y,
                            zoom = nextZoom
                        )
                    )
                }
            }
            .semantics {
                contentDescription = "Workflow canvas with ${workflow.nodes.size} nodes and ${workflow.edges.size} wires. Zoom ${(zoom * 100).roundToInt()} percent."
            }
            .testTag("workflow_spatial_canvas")
    ) {
        // Dot grid + curved bezier wires
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scaledStep = (gridStepPx * zoom).coerceAtLeast(12f)
            val startX = ((vp.panX % scaledStep) + scaledStep) % scaledStep
            val startY = ((vp.panY % scaledStep) + scaledStep) % scaledStep
            var gx = startX
            while (gx < size.width) {
                var gy = startY
                while (gy < size.height) {
                    drawCircle(
                        color = dotColor,
                        radius = (1.6f * zoom).coerceIn(1f, 3f),
                        center = Offset(gx, gy)
                    )
                    gy += scaledStep
                }
                gx += scaledStep
            }

            workflow.edges.forEach { edge ->
                val src = nodeById[edge.sourceNodeId] ?: return@forEach
                val dst = nodeById[edge.targetNodeId] ?: return@forEach

                val portYFraction = when {
                    src.outputPorts.size == 2 && edge.sourcePort == "true" -> 0.38f
                    src.outputPorts.size == 2 && edge.sourcePort == "false" -> 0.72f
                    else -> 0.55f
                }

                val start = Offset(
                    x = vp.panX + (src.x + nodeWpx) * zoom,
                    y = vp.panY + (src.y + nodeHpx * portYFraction) * zoom
                )
                val end = Offset(
                    x = vp.panX + dst.x * zoom,
                    y = vp.panY + (dst.y + nodeHpx * 0.55f) * zoom
                )
                val controlOffset = ((end.x - start.x).let { kotlin.math.abs(it) } * 0.45f).coerceAtLeast(48f * zoom)
                val path = Path().apply {
                    moveTo(start.x, start.y)
                    cubicTo(
                        start.x + controlOffset, start.y,
                        end.x - controlOffset, end.y,
                        end.x, end.y
                    )
                }
                val srcStatus = runState.nodeResults[src.id]?.status
                val isRunning = runState.activeNodeId == src.id || runState.activeNodeId == dst.id
                val wireColor = when {
                    isRunning -> primaryColor
                    edge.sourcePort == "true" -> positiveColor
                    edge.sourcePort == "false" -> warningColor
                    srcStatus == WorkflowNodeRunStatus.SUCCESS -> positiveColor.copy(alpha = 0.85f)
                    else -> idleWireColor
                }
                drawPath(
                    path = path,
                    color = wireColor,
                    style = Stroke(
                        width = (if (isRunning) 3.5f else 2.2f) * zoom,
                        cap = StrokeCap.Round,
                        pathEffect = if (isRunning) {
                            PathEffect.dashPathEffect(floatArrayOf(12f, 8f), phase = -dashOffset)
                        } else {
                            null
                        }
                    )
                )
            }
        }

        // Draggable, accessible glass node cards
        workflow.nodes.forEach { node ->
            val nodeRes = runState.nodeResults[node.id]
            val nodeStatus = nodeRes?.status ?: WorkflowNodeRunStatus.IDLE
            val isSelected = node.id == selectedNodeId
            val accent = nodeAccentColor(node.type)
            val screenX = (vp.panX + node.x * zoom).roundToInt()
            val screenY = (vp.panY + node.y * zoom).roundToInt()
            val inCount = workflow.edges.count { it.targetNodeId == node.id }
            val outEdges = workflow.edges.filter { it.sourceNodeId == node.id }

            val customA11yActions = buildList {
                add(CustomAccessibilityAction("Edit ${node.title}") { onEditNode(node.id); true })
                node.outputPorts.forEach { port ->
                    add(CustomAccessibilityAction("Connect ${port.uppercase()} output") {
                        onRequestConnectDialog(node.id, port)
                        true
                    })
                }
                outEdges.firstOrNull()?.let { firstEdge ->
                    add(CustomAccessibilityAction("Disconnect outgoing wire") {
                        onDisconnectEdge(firstEdge.id)
                        true
                    })
                }
                add(CustomAccessibilityAction("Move right") { onMoveNode(node.id, node.x + NUDGE_STEP_PX, node.y); true })
                add(CustomAccessibilityAction("Move left") { onMoveNode(node.id, (node.x - NUDGE_STEP_PX).coerceAtLeast(0f), node.y); true })
                add(CustomAccessibilityAction("Move down") { onMoveNode(node.id, node.x, node.y + NUDGE_STEP_PX); true })
                add(CustomAccessibilityAction("Move up") { onMoveNode(node.id, node.x, (node.y - NUDGE_STEP_PX).coerceAtLeast(0f)); true })
                add(CustomAccessibilityAction("Delete ${node.title}") { onDeleteNode(node.id); true })
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(screenX, screenY) }
                    .width(NODE_WIDTH_DP * zoom)
                    .height(NODE_HEIGHT_DP * zoom)
            ) {
                Surface(
                    shape = RoundedCornerShape((16.dp * zoom).coerceAtLeast(10.dp)),
                    color = glass.panelContainerColor.copy(alpha = 0.96f),
                    border = BorderStroke(
                        width = if (isSelected || nodeStatus == WorkflowNodeRunStatus.RUNNING) 2.dp else 1.dp,
                        color = when {
                            nodeStatus == WorkflowNodeRunStatus.RUNNING -> MaterialTheme.colorScheme.primary
                            nodeStatus == WorkflowNodeRunStatus.ERROR -> MaterialTheme.colorScheme.error
                            isSelected -> accent
                            else -> glass.panelBorderColor
                        }
                    ),
                    shadowElevation = if (isSelected) 8.dp else 3.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(node.id, zoom) {
                            detectDragGestures(
                                onDragStart = { onSelectNode(node.id) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onMoveNode(
                                        node.id,
                                        (node.x + dragAmount.x / zoom).coerceAtLeast(0f),
                                        (node.y + dragAmount.y / zoom).coerceAtLeast(0f)
                                    )
                                }
                            )
                        }
                        .clickable { onSelectNode(node.id) }
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            selected = isSelected
                            contentDescription = "${node.type.label}: ${node.title}. $inCount incoming, ${outEdges.size} outgoing wires."
                            stateDescription = nodeStatus.label
                            customActions = customA11yActions
                        }
                        .testTag("workflow_node_${node.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = (12.dp * zoom).coerceAtLeast(8.dp), vertical = (8.dp * zoom).coerceAtLeast(6.dp)),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accent.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = node.type.shortCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusColor(nodeStatus))
                                )
                                Text(
                                    text = nodeStatus.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor(nodeStatus),
                                    maxLines = 1
                                )
                            }
                        }

                        Text(
                            text = node.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val subtitle = when (node.type) {
                            WorkflowNodeType.AI_AGENT -> "Persona: ${node.config.personaId}"
                            WorkflowNodeType.TOOL_EVENT -> node.config.toolAction.label
                            WorkflowNodeType.MCP_CONNECTOR -> node.config.connectorNameHint.ifBlank { node.config.mcpToolName }
                            WorkflowNodeType.CONDITION -> "${node.config.conditionOperator.label} '${node.config.conditionValue.take(14)}'"
                            WorkflowNodeType.TRIGGER -> "Entry point"
                            WorkflowNodeType.OUTPUT -> if (node.config.sendToChat) "Output + Chat" else "Final output"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Input port hit target (48.dp touch area wrapping visual socket)
                if (node.acceptsInput) {
                    val isCandidateTarget = pendingWireSource != null && pendingWireSource.first != node.id
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (-24).dp, y = 4.dp)
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clickable { onPortTap(node.id, "in", true) }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (isCandidateTarget) "Connect wire into ${node.title} input" else "Input port for ${node.title}"
                            }
                            .testTag("port_in_${node.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isCandidateTarget) 16.dp else 12.dp)
                                .clip(CircleShape)
                                .background(if (isCandidateTarget) primaryColor else glass.panelContainerColor)
                                .border(2.dp, if (isCandidateTarget) primaryColor else accent, CircleShape)
                        )
                    }
                }

                // Output port hit target(s)
                node.outputPorts.forEachIndexed { idx, port ->
                    val yOffset = when {
                        node.outputPorts.size == 2 && idx == 0 -> (-18).dp
                        node.outputPorts.size == 2 && idx == 1 -> 20.dp
                        else -> 4.dp
                    }
                    val isArmed = pendingWireSource?.first == node.id && pendingWireSource.second == port
                    val portColor = when (port) {
                        "true" -> positiveColor
                        "false" -> warningColor
                        else -> accent
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = 24.dp, y = yOffset)
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clickable { onPortTap(node.id, port, false) }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (isArmed) {
                                    "Cancel wiring from ${node.title} ${port.uppercase()}"
                                } else {
                                    "Start wiring from ${node.title} ${port.uppercase()} output"
                                }
                            }
                            .testTag("port_out_${node.id}_$port")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isArmed) 16.dp else 12.dp)
                                .clip(CircleShape)
                                .background(if (isArmed) portColor else glass.panelContainerColor)
                                .border(2.dp, portColor, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Accessible linear outline synchronized with the exact same graph state — ideal for TalkBack,
 * Switch Access, keyboard users, or compact phone editing without requiring drag gestures.
 */
@Composable
fun WorkflowAccessibleOutlineView(
    workflow: WorkflowDefinition,
    orderedNodeIds: List<String>,
    runState: WorkflowRunState,
    selectedNodeId: String?,
    onSelectAndEditNode: (String) -> Unit,
    onRequestConnectDialog: (nodeId: String, port: String) -> Unit,
    onDisconnectEdge: (edgeId: String) -> Unit,
    onDeleteNode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalIcynigmaGlassTokens.current
    val nodeById = workflow.nodes.associateBy { it.id }
    val displayList: List<WorkflowNode> = orderedNodeIds
        .mapNotNull { nodeById[it] }
        .ifEmpty { workflow.nodes }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backdropBrush)
            .testTag("workflow_accessible_outline"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(displayList, key = { _, n -> n.id }) { index, node ->
            val res = runState.nodeResults[node.id]
            val st = res?.status ?: WorkflowNodeRunStatus.IDLE
            val outgoing = workflow.edges.filter { it.sourceNodeId == node.id }
            val accent = nodeAccentColor(node.type)
            val isSelected = node.id == selectedNodeId

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = glass.panelContainerColor,
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) accent else glass.panelBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = false) {
                        contentDescription = "Step ${index + 1}: ${node.type.label}, ${node.title}. Status ${st.label}."
                    }
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = 0.2f)) {
                                Text(
                                    text = "${index + 1} • ${node.type.shortCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = node.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = st.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor(st),
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Text(
                        text = node.config.promptTemplate.ifBlank { "(uses upstream input)" }.take(120),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (outgoing.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            outgoing.forEach { edge ->
                                val targetName = nodeById[edge.targetNodeId]?.title ?: edge.targetNodeId
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${edge.sourcePort.uppercase()} → $targetName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onDisconnectEdge(edge.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.LinkOff, contentDescription = "Disconnect wire to $targetName", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onSelectAndEditNode(node.id) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit")
                        }
                        node.outputPorts.forEach { port ->
                            OutlinedButton(
                                onClick = { onRequestConnectDialog(node.id, port) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(port.uppercase())
                            }
                        }
                        IconButton(
                            onClick = { onDeleteNode(node.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${node.title}", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            if (index < displayList.lastIndex) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
