package com.example.lightoverlay

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ScreenMonitorService : AccessibilityService() {

    private var lastTapMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !Prefs.isMonitoring(this)) return

        val targetPkg = Prefs.getTargetPackage(this)
        val eventPkg = event.packageName?.toString().orEmpty()
        if (eventPkg == packageName) return
        if (targetPkg.isNotEmpty() && eventPkg != targetPkg) return

        val targetText = Prefs.getTargetText(this)
        if (targetText.isEmpty()) return

        val now = System.currentTimeMillis()
        if (now - lastTapMs < Prefs.getCooldownMs(this)) return

        val root = rootInActiveWindow ?: return
        val match = findMatchingNode(root, targetText) ?: return

        if (clickNodeOrBounds(match)) {
            lastTapMs = now
            Prefs.incrementTapCount(this)
            sendBroadcast(Intent(OverlayService.ACTION_REFRESH).setPackage(packageName))
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    private fun findMatchingNode(node: AccessibilityNodeInfo, target: String): AccessibilityNodeInfo? {
        val text = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        if (text.equals(target, ignoreCase = true) || desc.equals(target, ignoreCase = true)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findMatchingNode(child, target)
            if (found != null) return found
        }
        return null
    }

    private fun clickNodeOrBounds(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            current = current.parent
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (!rect.isEmpty) {
                val path = Path().apply {
                    moveTo(rect.exactCenterX(), rect.exactCenterY())
                }
                val gesture = GestureDescription.Builder()
                    .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
                    .build()
                return dispatchGesture(gesture, null, null)
            }
        }
        return false
    }
}
