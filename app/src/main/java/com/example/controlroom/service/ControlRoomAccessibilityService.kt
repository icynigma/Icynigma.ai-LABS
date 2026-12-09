package com.example.controlroom.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "ControlRoomAccessibility"

data class AccessibilityNodeSummary(
    val className: String,
    val text: String,
    val resourceId: String,
    val isClickable: Boolean,
    val isEditable: Boolean = false,
    val isScrollable: Boolean = false,
    val bounds: String
)

class ControlRoomAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceActive.value = true
        Log.i(TAG, "ControlRoom Accessibility Service connected.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        _activePackageName.value = root.packageName?.toString().orEmpty()
        val summaries = mutableListOf<AccessibilityNodeSummary>()
        traverseNodes(root, summaries, 0)
        _activeNodeTree.value = summaries.take(60)
    }

    override fun onInterrupt() {
        _isServiceActive.value = false
        Log.i(TAG, "ControlRoom Accessibility Service interrupted.")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        _isServiceActive.value = false
    }

    private fun traverseNodes(
        node: AccessibilityNodeInfo?,
        list: MutableList<AccessibilityNodeSummary>,
        depth: Int
    ) {
        if (node == null || depth > 10) return
        val text = node.text?.toString() ?: node.contentDescription?.toString() ?: ""
        if (text.isNotBlank() || node.isClickable || node.isEditable || node.isScrollable) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            list.add(
                AccessibilityNodeSummary(
                    className = node.className?.toString()?.substringAfterLast('.') ?: "View",
                    text = text.take(100),
                    resourceId = node.viewIdResourceName.orEmpty(),
                    isClickable = node.isClickable,
                    isEditable = node.isEditable,
                    isScrollable = node.isScrollable,
                    bounds = "[${rect.left},${rect.top}][${rect.right},${rect.bottom}]"
                )
            )
        }
        for (i in 0 until node.childCount) {
            traverseNodes(node.getChild(i), list, depth + 1)
        }
    }

    fun clickNodeByText(targetText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        return findAndClick(root, targetText)
    }

    private fun findAndClick(node: AccessibilityNodeInfo?, query: String): Boolean {
        if (node == null) return false
        val text = node.text?.toString() ?: node.contentDescription?.toString() ?: ""
        if (query.isNotBlank() && text.contains(query, ignoreCase = true)) {
            if (node.isClickable) {
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            } else {
                var parent = node.parent
                while (parent != null) {
                    if (parent.isClickable) {
                        return parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    }
                    parent = parent.parent
                }
            }
        }
        for (i in 0 until node.childCount) {
            if (findAndClick(node.getChild(i), query)) return true
        }
        return false
    }

    fun setTextOnFocusedOrMatching(targetHint: String, inputText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findEditableNode(root, targetHint) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, inputText)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditableNode(node: AccessibilityNodeInfo?, hint: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) {
            val label = node.text?.toString() ?: node.hintText?.toString() ?: node.contentDescription?.toString() ?: ""
            if (hint.isBlank() || label.contains(hint, ignoreCase = true) || node.isFocused) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val found = findEditableNode(node.getChild(i), hint)
            if (found != null) return found
        }
        return null
    }

    fun scrollScreen(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollable = findScrollableNode(root)
        if (scrollable != null) {
            val action = if (forward) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            if (scrollable.performAction(action)) return true
        }
        return if (forward) {
            simulateSwipe(540f, 1500f, 540f, 600f, 320L)
        } else {
            simulateSwipe(540f, 600f, 540f, 1500f, 320L)
        }
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findScrollableNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    fun simulateTap(x: Float, y: Float): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 80L)
            val desc = GestureDescription.Builder().addStroke(stroke).build()
            return dispatchGesture(desc, null, null)
        }
        return false
    }

    fun simulateSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = 300L
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val path = Path().apply {
                moveTo(startX, startY)
                lineTo(endX, endY)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(50L, 2000L))
            val desc = GestureDescription.Builder().addStroke(stroke).build()
            return dispatchGesture(desc, null, null)
        }
        return false
    }

    fun navigateBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun navigateHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun openNotificationsShade(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
    fun openQuickSettings(): Boolean = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

    companion object {
        private val _isServiceActive = MutableStateFlow(false)
        val isServiceActive: StateFlow<Boolean> = _isServiceActive.asStateFlow()

        private val _activePackageName = MutableStateFlow("")
        val activePackageName: StateFlow<String> = _activePackageName.asStateFlow()

        private val _activeNodeTree = MutableStateFlow<List<AccessibilityNodeSummary>>(emptyList())
        val activeNodeTree: StateFlow<List<AccessibilityNodeSummary>> = _activeNodeTree.asStateFlow()

        @Volatile
        private var instance: ControlRoomAccessibilityService? = null

        fun getInstance(): ControlRoomAccessibilityService? = instance
    }
}
