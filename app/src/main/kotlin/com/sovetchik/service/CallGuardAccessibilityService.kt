package com.sovetchik.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.sovetchik.platform.BankGuard
import com.sovetchik.platform.LinkAndApkGuard
import com.sovetchik.platform.UssdGuard

class CallGuardAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val pkg = ev.packageName?.toString().orEmpty()
        if (pkg.isEmpty()) return

        if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            BankGuard.onWindowChanged(applicationContext, pkg)
            if (pkg.contains("packageinstaller", ignoreCase = true)) {
                LinkAndApkGuard.onPackageInstallerOpened(applicationContext)
            }
        }

        val isDialer = pkg.contains("dialer", ignoreCase = true) ||
            pkg.contains("telecom", ignoreCase = true) ||
            pkg.contains("incallui", ignoreCase = true) ||
            pkg.contains("contacts", ignoreCase = true)
        if (!isDialer) return

        val eventTexts = ev.text?.joinToString(" ") { it.toString() }.orEmpty()
        if (UssdGuard.isDangerousUssd(eventTexts)) {
            UssdGuard.triggerUssdWarning(applicationContext, eventTexts)
            return
        }
        scanNodeForUssd(rootInActiveWindow, 0)
    }

    private fun scanNodeForUssd(node: AccessibilityNodeInfo?, depth: Int) {
        if (node == null || depth > 8) return
        val txt = node.text?.toString().orEmpty()
        if (txt.isNotEmpty() && UssdGuard.isDangerousUssd(txt)) {
            UssdGuard.triggerUssdWarning(applicationContext, txt)
            return
        }
        for (i in 0 until node.childCount) scanNodeForUssd(node.getChild(i), depth + 1)
    }

    override fun onInterrupt() {}
}
