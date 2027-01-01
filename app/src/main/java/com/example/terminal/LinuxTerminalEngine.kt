package com.example.terminal

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

enum class DaemonKind(
    val id: String,
    val label: String,
    val defaultPort: Int,
    val defaultCommand: String
) {
    OLLAMA(
        id = "ollama",
        label = "Ollama Server",
        defaultPort = 11434,
        defaultCommand = "ollama serve"
    ),
    LLAMA_SERVER(
        id = "llama_server",
        label = "llama-server",
        defaultPort = 8080,
        defaultCommand = "llama-server -m models/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic.Q6_K.gguf --host 127.0.0.1 --port 8080 -c 4096"
    ),
    TOR(
        id = "tor",
        label = "Tor SOCKS5 Proxy",
        defaultPort = 9050,
        defaultCommand = "tor --SocksPort 9050"
    )
}

data class TerminalLine(
    val id: Long,
    val text: String,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class DaemonStatus(
    val kind: DaemonKind,
    val isRunning: Boolean = false,
    val portOpen: Boolean = false,
    val pidLabel: String = "",
    val lastMessage: String = "Stopped"
)

data class TerminalUiState(
    val cwd: String = "",
    val envVars: Map<String, String> = emptyMap(),
    val lines: List<TerminalLine> = emptyList(),
    val isRunningCommand: Boolean = false,
    val daemons: List<DaemonStatus> = DaemonKind.entries.map { DaemonStatus(kind = it) }
)

/**
 * Interactive Linux shell & daemon host running inside the app's private workspace.
 * Supports persistent cwd, env vars, interactive sh commands, background daemons
 * (ollama serve, llama-server, tor), loopback port probing, and direct AI integration.
 */
class LinuxTerminalEngine(context: Context) {
    private val appContext = context.applicationContext
    private val workspaceRoot = File(appContext.filesDir, "linux_home").apply { mkdirs() }
    private val binDir = File(workspaceRoot, "bin").apply { mkdirs() }
    private val scriptsDir = File(workspaceRoot, "scripts").apply { mkdirs() }
    private val modelsDir = File(workspaceRoot, "models").apply { mkdirs() }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lineIdGen = AtomicLong(1L)
    private val daemonProcesses = ConcurrentHashMap<DaemonKind, Process>()
    private var currentDir: File = workspaceRoot

    private val envMap = mutableMapOf(
        "HOME" to workspaceRoot.absolutePath,
        "PWD" to workspaceRoot.absolutePath,
        "TERM" to "xterm-256color",
        "OLLAMA_HOST" to "127.0.0.1:11434",
        "LLAMA_ARG_PORT" to "8080",
        "TOR_SOCKS_PORT" to "9050",
        "PATH" to "${binDir.absolutePath}:/data/data/com.termux/files/usr/bin:${System.getenv("PATH") ?: "/system/bin:/system/xbin"}"
    )

    private val _state = MutableStateFlow(
        TerminalUiState(
            cwd = currentDir.absolutePath,
            envVars = envMap.toMap(),
            lines = listOf(
                newLine("Icynigma Linux Environment ready."),
                newLine("Home: ${workspaceRoot.absolutePath}"),
                newLine("Direct bridges: Bind Ollama (:11434) • Bind llama-server (:8080) • Tor SOCKS5 (:9050)"),
                newLine("Type 'help' for built-in commands or run any shell command.")
            )
        )
    )
    val state: StateFlow<TerminalUiState> = _state.asStateFlow()

    private var portMonitorJob: Job? = null

    init {
        refreshDaemonPortsAsync()
    }

    private fun newLine(text: String, isError: Boolean = false): TerminalLine = TerminalLine(
        id = lineIdGen.getAndIncrement(),
        text = text,
        isError = isError
    )

    private fun appendLines(newLines: List<TerminalLine>) {
        if (newLines.isEmpty()) return
        _state.update { current ->
            val combined = (current.lines + newLines).takeLast(320)
            current.copy(lines = combined)
        }
    }

    fun clearOutput() {
        _state.update { it.copy(lines = listOf(newLine("Console cleared. cwd: ${currentDir.absolutePath}"))) }
    }

    fun latestTranscriptForAi(): String {
        return _state.value.lines.takeLast(35).joinToString("\n") { line ->
            if (line.isError) "[err] ${line.text}" else line.text
        }
    }

    suspend fun runCommand(rawCommand: String): String = withContext(Dispatchers.IO) {
        val command = rawCommand.trim()
        if (command.isEmpty()) return@withContext ""

        appendLines(listOf(newLine("${shortCwd()}$ $command")))

        // Built-ins that mutate in-app terminal state directly
        when {
            command == "clear" -> {
                clearOutput()
                return@withContext "Console cleared."
            }
            command == "pwd" -> {
                val path = currentDir.absolutePath
                appendLines(listOf(newLine(path)))
                return@withContext path
            }
            command == "help" -> {
                val helpLines = listOf(
                    "Built-ins: cd <dir>, pwd, export KEY=VAL, status, clear, help",
                    "Bridge hints: ollama serve | ollama run hf.co/mradermacher/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic-GGUF:Q6_K | llama-server -m models/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic.Q6_K.gguf --host 127.0.0.1 --port 8080 | tor --SocksPort 9050 | tailscale status",
                    "Workspace subdirs: bin/  scripts/  models/"
                )
                appendLines(helpLines.map { newLine(it) })
                return@withContext helpLines.joinToString("\n")
            }
            command == "status" -> {
                refreshDaemonPorts()
                val reportLines = _state.value.daemons.map { d ->
                    val stateLabel = when {
                        d.portOpen -> "PORT OPEN (${d.kind.defaultPort})"
                        d.isRunning -> "RUNNING (${d.pidLabel})"
                        else -> "STOPPED"
                    }
                    "${d.kind.label}: $stateLabel — ${d.lastMessage}"
                }
                appendLines(reportLines.map { newLine(it) })
                return@withContext reportLines.joinToString("\n")
            }
            command == "cd" || command.startsWith("cd ") -> {
                val targetArg = command.removePrefix("cd").trim().ifBlank { workspaceRoot.absolutePath }
                val target = resolvePath(targetArg)
                return@withContext if (target.exists() && target.isDirectory) {
                    currentDir = target.canonicalFile
                    envMap["PWD"] = currentDir.absolutePath
                    _state.update { it.copy(cwd = currentDir.absolutePath, envVars = envMap.toMap()) }
                    appendLines(listOf(newLine("-> ${currentDir.absolutePath}")))
                    currentDir.absolutePath
                } else {
                    val err = "cd: no such directory: $targetArg"
                    appendLines(listOf(newLine(err, isError = true)))
                    err
                }
            }
            command.startsWith("export ") -> {
                val assignment = command.removePrefix("export ").trim()
                val eq = assignment.indexOf('=')
                return@withContext if (eq > 0) {
                    val k = assignment.substring(0, eq).trim()
                    val v = assignment.substring(eq + 1).trim().removeSurrounding("\"").removeSurrounding("'")
                    envMap[k] = v
                    _state.update { it.copy(envVars = envMap.toMap()) }
                    val msg = "$k=$v"
                    appendLines(listOf(newLine("exported $msg")))
                    msg
                } else {
                    val err = "export: expected KEY=VALUE"
                    appendLines(listOf(newLine(err, isError = true)))
                    err
                }
            }
        }

        // Check if user launched one of the managed daemons directly via command line
        val lower = command.lowercase()
        when {
            lower == "ollama serve" || lower.startsWith("ollama serve ") -> {
                startDaemon(DaemonKind.OLLAMA, command)
                return@withContext "Started ${DaemonKind.OLLAMA.label}."
            }
            lower.startsWith("llama-server") && (lower.contains("--port") || lower.contains("--host")) -> {
                startDaemon(DaemonKind.LLAMA_SERVER, command)
                return@withContext "Started ${DaemonKind.LLAMA_SERVER.label}."
            }
            lower == "tor" || lower.startsWith("tor ") -> {
                startDaemon(DaemonKind.TOR, command)
                return@withContext "Started ${DaemonKind.TOR.label}."
            }
        }

        _state.update { it.copy(isRunningCommand = true) }
        val outputCollector = mutableListOf<String>()
        try {
            val pb = ProcessBuilder("/system/bin/sh", "-c", command)
                .directory(currentDir)
                .redirectErrorStream(false)
            pb.environment().putAll(envMap)

            val process = pb.start()
            val stdoutLines = mutableListOf<TerminalLine>()
            val stderrLines = mutableListOf<TerminalLine>()

            val outThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).useLines { seq ->
                    seq.take(200).forEach { line ->
                        stdoutLines.add(newLine(line))
                        outputCollector.add(line)
                    }
                }
            }
            val errThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).useLines { seq ->
                    seq.take(100).forEach { line ->
                        stderrLines.add(newLine(line, isError = true))
                        outputCollector.add(line)
                    }
                }
            }
            outThread.start()
            errThread.start()

            val finished = waitForProcessCompat(process, 15_000L)
            if (!finished) {
                destroyProcessCompat(process)
                outThread.join(500)
                errThread.join(500)
                appendLines(stdoutLines + stderrLines + listOf(newLine("Timed out after 15s (use daemon starter for long-running servers).", isError = true)))
            } else {
                outThread.join(1_000)
                errThread.join(1_000)
                val code = process.exitValue()
                val tail = if (code != 0) listOf(newLine("[exit $code]", isError = true)) else emptyList()
                appendLines(stdoutLines + stderrLines + tail)
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Command failed to launch"
            outputCollector.add(msg)
            appendLines(listOf(newLine(msg, isError = true)))
        } finally {
            _state.update { it.copy(isRunningCommand = false) }
            refreshDaemonPortsAsync()
        }

        outputCollector.joinToString("\n").ifBlank { "(completed with no output)" }
    }

    fun startDaemon(kind: DaemonKind, overrideCommand: String? = null) {
        scope.launch {
            val cmd = overrideCommand?.trim()?.ifBlank { kind.defaultCommand } ?: kind.defaultCommand
            stopDaemonInternal(kind, quiet = true)
            appendLines(listOf(newLine("[daemon] starting ${kind.label}: $cmd")))

            try {
                val pb = ProcessBuilder("/system/bin/sh", "-c", cmd)
                    .directory(currentDir)
                    .redirectErrorStream(true)
                pb.environment().putAll(envMap)
                val process = pb.start()
                daemonProcesses[kind] = process

                val pidText = runCatching {
                    val field = process.javaClass.getDeclaredField("pid")
                    field.isAccessible = true
                    "pid ${field.getInt(process)}"
                }.getOrDefault("active")

                updateDaemonStatus(kind, isRunning = true, portOpen = isLocalPortOpen(kind.defaultPort), pidLabel = pidText, lastMessage = "Starting...")

                // Stream stdout/stderr asynchronously
                scope.launch {
                    runCatching {
                        BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                            var line: String?
                            while (reader.readLine().also { line = it } != null) {
                                val text = line ?: continue
                                appendLines(listOf(newLine("[${kind.id}] $text")))
                            }
                        }
                    }
                    val exitCode = runCatching { process.waitFor() }.getOrDefault(-1)
                    daemonProcesses.remove(kind, process)
                    val stillPortOpen = isLocalPortOpen(kind.defaultPort)
                    val msg = if (stillPortOpen) {
                        "External daemon listening on :${kind.defaultPort}"
                    } else if (exitCode == 0) {
                        "Exited cleanly (0)"
                    } else {
                        "Exited ($exitCode) — ensure '${cmd.substringBefore(' ')}' binary is installed in PATH or Termux"
                    }
                    appendLines(listOf(newLine("[daemon:${kind.id}] $msg", isError = exitCode != 0 && !stillPortOpen)))
                    updateDaemonStatus(kind, isRunning = false, portOpen = stillPortOpen, pidLabel = "", lastMessage = msg)
                }

                // Re-probe loopback port after brief warm-up
                delay(700L)
                refreshDaemonPorts()
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to spawn ${kind.label}"
                appendLines(listOf(newLine("[daemon:${kind.id}] $msg", isError = true)))
                updateDaemonStatus(kind, isRunning = false, portOpen = isLocalPortOpen(kind.defaultPort), pidLabel = "", lastMessage = msg)
            }
        }
    }

    fun stopDaemon(kind: DaemonKind) {
        scope.launch {
            stopDaemonInternal(kind, quiet = false)
            refreshDaemonPorts()
        }
    }

    private fun stopDaemonInternal(kind: DaemonKind, quiet: Boolean) {
        val existing = daemonProcesses.remove(kind)
        if (existing != null) {
            runCatching {
                existing.destroy()
                if (!waitForProcessCompat(existing, 500L)) {
                    destroyProcessCompat(existing)
                }
            }
            if (!quiet) {
                appendLines(listOf(newLine("[daemon] stopped ${kind.label}")))
            }
        }
        updateDaemonStatus(
            kind = kind,
            isRunning = false,
            portOpen = isLocalPortOpen(kind.defaultPort),
            pidLabel = "",
            lastMessage = "Stopped"
        )
    }

    fun refreshDaemonPortsAsync() {
        portMonitorJob?.cancel()
        portMonitorJob = scope.launch {
            refreshDaemonPorts()
        }
    }

    fun refreshDaemonPorts() {
        val currentStatuses = _state.value.daemons
        val updated = DaemonKind.entries.map { kind ->
            val proc = daemonProcesses[kind]
            val alive = proc?.let {
                runCatching {
                    it.exitValue()
                    false
                }.getOrDefault(true)
            } ?: false
            val portOpen = isLocalPortOpen(kind.defaultPort)
            val prev = currentStatuses.firstOrNull { it.kind == kind }
            val msg = when {
                portOpen -> "Listening on 127.0.0.1:${kind.defaultPort}"
                alive -> prev?.lastMessage ?: "Running"
                else -> prev?.lastMessage?.takeIf { !it.startsWith("Listening") } ?: "Stopped"
            }
            DaemonStatus(
                kind = kind,
                isRunning = alive,
                portOpen = portOpen,
                pidLabel = if (alive) prev?.pidLabel.orEmpty().ifBlank { "active" } else "",
                lastMessage = msg
            )
        }
        _state.update { it.copy(daemons = updated) }
    }

    private fun updateDaemonStatus(
        kind: DaemonKind,
        isRunning: Boolean,
        portOpen: Boolean,
        pidLabel: String,
        lastMessage: String
    ) {
        _state.update { current ->
            val updated = current.daemons.map {
                if (it.kind == kind) {
                    DaemonStatus(kind, isRunning, portOpen, pidLabel, lastMessage)
                } else {
                    it
                }
            }
            current.copy(daemons = updated)
        }
    }

    private fun resolvePath(arg: String): File {
        val expanded = if (arg == "~") {
            workspaceRoot.absolutePath
        } else if (arg.startsWith("~/")) {
            File(workspaceRoot, arg.removePrefix("~/")).absolutePath
        } else {
            arg
        }
        val candidate = File(expanded)
        return if (candidate.isAbsolute) candidate else File(currentDir, expanded)
    }

    private fun shortCwd(): String {
        val abs = currentDir.absolutePath
        val home = workspaceRoot.absolutePath
        return when {
            abs == home -> "~"
            abs.startsWith(home) -> "~${abs.removePrefix(home)}"
            else -> abs
        }
    }

    fun close() {
        DaemonKind.entries.forEach { stopDaemonInternal(it, quiet = true) }
        scope.cancel()
    }

    companion object {
        fun isLocalPortOpen(port: Int): Boolean {
            return runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 220)
                    true
                }
            }.getOrDefault(false)
        }
        private fun waitForProcessCompat(process: Process, timeoutMs: Long): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            } else {
                val deadline = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < deadline) {
                    try {
                        process.exitValue()
                        return true
                    } catch (_: IllegalThreadStateException) {
                        Thread.sleep(50L)
                    }
                }
                false
            }
        }

        private fun destroyProcessCompat(process: Process) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.destroyForcibly()
            } else {
                process.destroy()
            }
        }
    }
}
