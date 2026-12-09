package com.example.controlroom.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SimulatedDeviceState(
    val activeScreenTitle: String = "Android Home",
    val activePackage: String = "com.android.launcher3",
    val wifiEnabled: Boolean = true,
    val bluetoothEnabled: Boolean = false,
    val dndEnabled: Boolean = false,
    val searchQuery: String = "",
    val lastGestureNote: String = "Simulator standing by",
    val nodes: List<AccessibilityNodeSummary> = buildNodesForScreen("Android Home", true, false, false, "")
)

private fun buildNodesForScreen(
    screen: String,
    wifi: Boolean,
    bluetooth: Boolean,
    dnd: Boolean,
    searchQuery: String
): List<AccessibilityNodeSummary> {
    return when (screen) {
        "System Settings" -> listOf(
            AccessibilityNodeSummary("TextView", "Settings", "com.android.settings:id/header", false, bounds = "[48,120][400,190]"),
            AccessibilityNodeSummary("EditText", searchQuery.ifBlank { "Search settings" }, "com.android.settings:id/search_bar", true, isEditable = true, bounds = "[48,210][1032,320]"),
            AccessibilityNodeSummary("LinearLayout", "Network & internet • Wi-Fi ${if (wifi) "ON" else "OFF"}", "com.android.settings:id/network", true, bounds = "[48,350][1032,480]"),
            AccessibilityNodeSummary("LinearLayout", "Connected devices • Bluetooth ${if (bluetooth) "ON" else "OFF"}", "com.android.settings:id/bluetooth", true, bounds = "[48,500][1032,630]"),
            AccessibilityNodeSummary("LinearLayout", "Sound & Do Not Disturb • ${if (dnd) "ON" else "OFF"}", "com.android.settings:id/dnd", true, bounds = "[48,650][1032,780]"),
            AccessibilityNodeSummary("LinearLayout", "Accessibility • ControlRoom Agent", "com.android.settings:id/accessibility", true, bounds = "[48,800][1032,930]")
        )
        "Network & Wi-Fi" -> listOf(
            AccessibilityNodeSummary("TextView", "Network & internet", "com.android.settings:id/title", false, bounds = "[48,120][600,190]"),
            AccessibilityNodeSummary("Switch", "Toggle Wi-Fi (${if (wifi) "Connected" else "Off"})", "com.android.settings:id/wifi_switch", true, bounds = "[48,240][1032,370]"),
            AccessibilityNodeSummary("Button", "Refresh Networks", "com.android.settings:id/refresh_wifi", true, bounds = "[48,400][520,510]"),
            AccessibilityNodeSummary("Button", "Back to Settings", "com.android.settings:id/back_btn", true, bounds = "[48,540][520,650]")
        )
        "Connected Devices" -> listOf(
            AccessibilityNodeSummary("TextView", "Connected devices", "com.android.settings:id/title", false, bounds = "[48,120][600,190]"),
            AccessibilityNodeSummary("Switch", "Toggle Bluetooth (${if (bluetooth) "Active" else "Off"})", "com.android.settings:id/bt_switch", true, bounds = "[48,240][1032,370]"),
            AccessibilityNodeSummary("Button", "Pair New Device", "com.android.settings:id/pair_btn", true, bounds = "[48,400][520,510]"),
            AccessibilityNodeSummary("Button", "Back to Settings", "com.android.settings:id/back_btn", true, bounds = "[48,540][520,650]")
        )
        else -> listOf(
            AccessibilityNodeSummary("TextView", "Icynigma OS Workspace", "com.android.launcher3:id/clock", false, bounds = "[80,140][900,240]"),
            AccessibilityNodeSummary("Button", "Settings", "com.android.launcher3:id/app_settings", true, bounds = "[80,320][320,520]"),
            AccessibilityNodeSummary("Button", "Wi-Fi Quick Toggle (${if (wifi) "ON" else "OFF"})", "com.android.launcher3:id/quick_wifi", true, bounds = "[360,320][680,520]"),
            AccessibilityNodeSummary("Button", "Bluetooth (${if (bluetooth) "ON" else "OFF"})", "com.android.launcher3:id/quick_bt", true, bounds = "[710,320][1000,520]"),
            AccessibilityNodeSummary("Button", "CodeReddit", "com.example:id/codereddit_icon", true, bounds = "[80,560][360,740]"),
            AccessibilityNodeSummary("EditText", searchQuery.ifBlank { "Universal Command Bar" }, "com.android.launcher3:id/search", true, isEditable = true, bounds = "[80,780][1000,900]")
        )
    }
}

class ControlRoomSimulator {
    private val _state = MutableStateFlow(SimulatedDeviceState())
    val state: StateFlow<SimulatedDeviceState> = _state.asStateFlow()

    fun resetToHome() {
        _state.update { s ->
            s.copy(
                activeScreenTitle = "Android Home",
                activePackage = "com.android.launcher3",
                lastGestureNote = "GLOBAL_ACTION_HOME executed in simulator",
                nodes = buildNodesForScreen("Android Home", s.wifiEnabled, s.bluetoothEnabled, s.dndEnabled, s.searchQuery)
            )
        }
    }

    fun navigateBack() {
        _state.update { s ->
            val targetScreen = when (s.activeScreenTitle) {
                "Network & Wi-Fi", "Connected Devices" -> "System Settings"
                else -> "Android Home"
            }
            val pkg = if (targetScreen == "Android Home") "com.android.launcher3" else "com.android.settings"
            s.copy(
                activeScreenTitle = targetScreen,
                activePackage = pkg,
                lastGestureNote = "GLOBAL_ACTION_BACK -> $targetScreen",
                nodes = buildNodesForScreen(targetScreen, s.wifiEnabled, s.bluetoothEnabled, s.dndEnabled, s.searchQuery)
            )
        }
    }

    fun openApp(appQuery: String): Boolean {
        val lower = appQuery.lowercase()
        val (title, pkg) = when {
            lower.contains("wi-fi") || lower.contains("wifi") || lower.contains("network") ->
                "Network & Wi-Fi" to "com.android.settings"
            lower.contains("bluetooth") ->
                "Connected Devices" to "com.android.settings"
            lower.contains("setting") ->
                "System Settings" to "com.android.settings"
            else ->
                "Android Home" to "com.android.launcher3"
        }
        _state.update { s ->
            s.copy(
                activeScreenTitle = title,
                activePackage = pkg,
                lastGestureNote = "Simulator launched $title ($pkg)",
                nodes = buildNodesForScreen(title, s.wifiEnabled, s.bluetoothEnabled, s.dndEnabled, s.searchQuery)
            )
        }
        return true
    }

    fun clickByText(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isBlank()) return false
        var matched = false
        _state.update { s ->
            var nextScreen = s.activeScreenTitle
            var nextPkg = s.activePackage
            var nextWifi = s.wifiEnabled
            var nextBt = s.bluetoothEnabled
            var nextDnd = s.dndEnabled
            var note = s.lastGestureNote

            when {
                q.contains("wi-fi") || q.contains("wifi") || q.contains("network") -> {
                    matched = true
                    if (s.activeScreenTitle == "Network & Wi-Fi" || q.contains("toggle")) {
                        nextWifi = !s.wifiEnabled
                        note = "Simulated tap on Wi-Fi switch -> ${if (nextWifi) "ON" else "OFF"}"
                    } else {
                        nextScreen = "Network & Wi-Fi"
                        nextPkg = "com.android.settings"
                        note = "Simulated click -> opened Network & Wi-Fi"
                    }
                }
                q.contains("bluetooth") || q.contains("connected") -> {
                    matched = true
                    if (s.activeScreenTitle == "Connected Devices" || q.contains("toggle")) {
                        nextBt = !s.bluetoothEnabled
                        note = "Simulated tap on Bluetooth switch -> ${if (nextBt) "ON" else "OFF"}"
                    } else {
                        nextScreen = "Connected Devices"
                        nextPkg = "com.android.settings"
                        note = "Simulated click -> opened Connected Devices"
                    }
                }
                q.contains("dnd") || q.contains("do not disturb") || q.contains("sound") -> {
                    matched = true
                    nextDnd = !s.dndEnabled
                    note = "Simulated tap on Do Not Disturb -> ${if (nextDnd) "ON" else "OFF"}"
                }
                q.contains("back") -> {
                    matched = true
                    nextScreen = if (s.activeScreenTitle == "System Settings") "Android Home" else "System Settings"
                    nextPkg = if (nextScreen == "Android Home") "com.android.launcher3" else "com.android.settings"
                    note = "Simulated click Back -> $nextScreen"
                }
                q.contains("setting") -> {
                    matched = true
                    nextScreen = "System Settings"
                    nextPkg = "com.android.settings"
                    note = "Simulated click Settings -> opened System Settings"
                }
                else -> {
                    val foundNode = s.nodes.firstOrNull { it.text.contains(q, ignoreCase = true) }
                    if (foundNode != null) {
                        matched = true
                        note = "Simulated tap on [${foundNode.className}] \"${foundNode.text}\""
                    }
                }
            }

            s.copy(
                activeScreenTitle = nextScreen,
                activePackage = nextPkg,
                wifiEnabled = nextWifi,
                bluetoothEnabled = nextBt,
                dndEnabled = nextDnd,
                lastGestureNote = note,
                nodes = buildNodesForScreen(nextScreen, nextWifi, nextBt, nextDnd, s.searchQuery)
            )
        }
        return matched
    }

    fun typeText(text: String): Boolean {
        if (text.isBlank()) return false
        _state.update { s ->
            s.copy(
                searchQuery = text,
                lastGestureNote = "Simulated ACTION_SET_TEXT: \"$text\"",
                nodes = buildNodesForScreen(s.activeScreenTitle, s.wifiEnabled, s.bluetoothEnabled, s.dndEnabled, text)
            )
        }
        return true
    }

    fun scroll(forward: Boolean): Boolean {
        _state.update { s ->
            s.copy(
                lastGestureNote = if (forward) "Simulated scroll forward gesture" else "Simulated scroll backward gesture"
            )
        }
        return true
    }

    fun tapCoordinates(x: Float, y: Float): Boolean {
        _state.update { s ->
            s.copy(
                lastGestureNote = "Simulated touch tap at (${x.toInt()}, ${y.toInt()})"
            )
        }
        return true
    }
}
