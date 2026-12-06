package com.tankmate.ai

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.util.Log

class TankMateAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Foundation only: observe foreground-window changes. No taps or gestures are issued.
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            Log.d("TankMateAI", "Foreground window changed: ${event.packageName}")
        }
    }
    override fun onInterrupt() {}
}
