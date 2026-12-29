package com.sovetchik.platform

import android.content.Context
import android.os.PowerManager

object ScreenWake {
    fun wakeForAlert(context: Context?, durationMs: Long = 10_000L) {
        if (context == null) return
        Thread {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return@Thread
            @Suppress("DEPRECATION")
            val wl = runCatching {
                pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "obereg:alert"
                )
            }.getOrNull() ?: return@Thread
            try {
                wl.acquire(durationMs)
                Thread.sleep(durationMs)
            } catch (_: Throwable) {
            } finally {
                runCatching { if (wl.isHeld) wl.release() }
            }
        }.apply { isDaemon = true; start() }
    }
}
