package com.sovetchik.screen

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.sovetchik.core.common.CommonConstants as Constants
import com.sovetchik.core.RiskLevel

class Accessibility : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Обработка событий доступности
    }

    override fun onInterrupt() {
        // Прерывание сервиса
    }
}
