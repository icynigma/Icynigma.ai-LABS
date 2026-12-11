package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.terminal.DaemonKind
import com.example.terminal.TerminalUiState
import com.example.ui.theme.LocalIcynigmaGlassTokens

@Composable
fun TerminalScreen(
    terminalState: TerminalUiState,
    torRoutingEnabled: Boolean,
    torSocksPort: Int,
    onBack: () -> Unit,
    onRunCommand: (String) -> Unit,
    onClearOutput: () -> Unit,
    onStartDaemon: (DaemonKind) -> Unit,
    onStopDaemon: (DaemonKind) -> Unit,
    onRefreshPorts: () -> Unit,
    onBindOllama: () -> Unit,
    onBindLlamaServer: (Int) -> Unit,
    onToggleTorRouting: (Boolean, Int) -> Unit,
    onSendOutputToAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val glassTokens = LocalIcynigmaGlassTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val surfaceColor = glassTokens.panelContainerColor
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val positiveColor = glassTokens.statusPositiveColor
    val errorColor = MaterialTheme.colorScheme.error

    var commandInput by rememberSaveable { mutableStateOf("") }
    val consoleListState = rememberLazyListState()

    LaunchedEffect(terminalState.lines.size) {
        if (terminalState.lines.isNotEmpty()) {
            consoleListState.animateScrollToItem(terminalState.lines.lastIndex)
        }
    }

    val quickCommands = listOf(
        "uname -a",
        "ls -la",
        "env",
        "status",
        "ollama serve",
        "llama-server --host 127.0.0.1 --port 8080",
        "tor --SocksPort 9050"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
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
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("terminal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = onSurfaceColor
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = primaryColor
                    )
                    Column {
                        Text(
                            text = "Linux Terminal",
                            style = MaterialTheme.typography.titleLarge,
                            color = onSurfaceColor
                        )
                        Text(
                            text = terminalState.cwd.ifBlank { "~/linux_home" },
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariantColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onSendOutputToAi,
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("terminal_send_to_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Ask AI", color = primaryColor, style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(
                        onClick = onRefreshPorts,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh daemon ports", tint = primaryColor)
                    }
                    IconButton(
                        onClick = onClearOutput,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("terminal_clear_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear terminal output", tint = onSurfaceVariantColor)
                    }
                }
            }

            // Direct App Bridges & Daemon Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                terminalState.daemons.forEach { daemon ->
                    val active = daemon.portOpen || daemon.isRunning
                    Surface(
                        color = surfaceColor,
                        border = BorderStroke(
                            1.dp,
                            if (active) positiveColor.copy(alpha = 0.7f) else outlineColor
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.width(240.dp)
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
                                Text(
                                    text = daemon.kind.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = onSurfaceColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (daemon.portOpen) ":${daemon.kind.defaultPort} OPEN" else if (daemon.isRunning) "RUNNING" else "IDLE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) positiveColor else onSurfaceVariantColor
                                )
                            }
                            Text(
                                text = daemon.lastMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (daemon.isRunning) onStopDaemon(daemon.kind) else onStartDaemon(daemon.kind)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("daemon_toggle_${daemon.kind.id}")
                                ) {
                                    Icon(
                                        imageVector = if (daemon.isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = if (daemon.isRunning) errorColor else primaryColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (daemon.isRunning) "Stop" else "Start",
                                        color = if (daemon.isRunning) errorColor else primaryColor,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                when (daemon.kind) {
                                    DaemonKind.OLLAMA -> {
                                        Button(
                                            onClick = onBindOllama,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = primaryColor,
                                                contentColor = onPrimaryColor
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier
                                                .height(40.dp)
                                                .testTag("terminal_bind_ollama_button")
                                        ) {
                                            Text("Bind App", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    DaemonKind.LLAMA_SERVER -> {
                                        Button(
                                            onClick = { onBindLlamaServer(8080) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = primaryColor,
                                                contentColor = onPrimaryColor
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier
                                                .height(40.dp)
                                                .testTag("terminal_bind_llama_button")
                                        ) {
                                            Text("Bind App", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    DaemonKind.TOR -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Security,
                                                contentDescription = null,
                                                tint = if (torRoutingEnabled) positiveColor else onSurfaceVariantColor,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Switch(
                                                checked = torRoutingEnabled,
                                                onCheckedChange = { enabled -> onToggleTorRouting(enabled, torSocksPort) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = onPrimaryColor,
                                                    checkedTrackColor = positiveColor
                                                ),
                                                modifier = Modifier.testTag("terminal_tor_switch")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Command Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickCommands.forEach { preset ->
                    AssistChip(
                        onClick = { onRunCommand(preset) },
                        label = {
                            Text(
                                text = preset,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }

            // Monospace Terminal Output Console
            Surface(
                color = Color(0xFF07090E),
                border = BorderStroke(1.dp, glassTokens.specularBorderBrush),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("terminal_output_list")
            ) {
                LazyColumn(
                    state = consoleListState,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(terminalState.lines, key = { it.id }) { line ->
                        Text(
                            text = line.text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (line.isError) Color(0xFFFF7A85) else Color(0xFFDCE7F7)
                        )
                    }
                }
            }

            // Bottom Command Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = {
                        Text(
                            text = "Enter Linux command (e.g. ollama serve, tor, ls -la)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (commandInput.isNotBlank()) {
                                onRunCommand(commandInput)
                                commandInput = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = onSurfaceColor,
                        unfocusedTextColor = onSurfaceColor,
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = outlineColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_command_input")
                )

                Button(
                    onClick = {
                        if (commandInput.isNotBlank()) {
                            onRunCommand(commandInput)
                            commandInput = ""
                        }
                    },
                    enabled = commandInput.isNotBlank() && !terminalState.isRunningCommand,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = onPrimaryColor
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("terminal_run_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run command", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
