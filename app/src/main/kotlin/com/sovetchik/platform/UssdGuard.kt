package com.sovetchik.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

object UssdGuard {
    private val FORWARDING_PREFIXES = listOf("*21*", "**21*", "*61*", "**61*", "*62*", "**62*", "*67*", "**67*", "*002*", "**002*", "*004*", "**004*")
    @Volatile private var lastAlertAt: Long = 0L

    fun isDangerousUssd(input: String): Boolean {
        val cleaned = input.replace(" ", "").replace("-", "")
        if (cleaned.length < 4) return false
        return FORWARDING_PREFIXES.any { cleaned.contains(it) }
    }

    fun triggerUssdWarning(context: Context, rawInput: String) {
        val now = System.currentTimeMillis()
        if (now - lastAlertAt < 8000L) return
        lastAlertAt = now
        vibrateAlert(context)
        showNotification(context)
        showOverlayBanner(context)
    }

    private fun vibrateAlert(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 150, 400, 150, 500), -1))
            } else {
                @Suppress("DEPRECATION") val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 150, 400, 150, 500), -1))
                else @Suppress("DEPRECATION") v?.vibrate(1000L)
            }
        } catch (_: Throwable) {}
    }

    private fun showNotification(context: Context) {
        try {
            val ch = "ussd_danger_alert"
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(NotificationChannel(ch, "Блокировка опасных USSD-команд", NotificationManager.IMPORTANCE_HIGH))
            }
            val n = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, ch).setContentTitle("🛑 ОПАСНАЯ КОМАНДА ПЕРЕАДРЕСАЦИИ!").setContentText("Не нажимайте вызов! Мошенники перехватят звонки и коды банка.").setSmallIcon(android.R.drawable.ic_dialog_alert).setAutoCancel(true).build()
            } else {
                @Suppress("DEPRECATION") Notification.Builder(context).setContentTitle("🛑 ОПАСНАЯ КОМАНДА ПЕРЕАДРЕСАЦИИ!").setContentText("Не нажимайте вызов! Мошенники перехватят звонки и коды банка.").setSmallIcon(android.R.drawable.ic_dialog_alert).build()
            }
            nm.notify(9412, n)
        } catch (_: Throwable) {}
    }

    private fun showOverlayBanner(context: Context) {
        if (!Settings.canDrawOverlays(context)) return
        Handler(Looper.getMainLooper()).post {
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#B71C1C")); setPadding(44, 44, 44, 44) }
                val title = TextView(context).apply { text = "🛑 СТОП! КОД ПЕРЕАДРЕСАЦИИ ЗВОНКОВ"; setTextColor(Color.WHITE); textSize = 21f; setPadding(0, 0, 0, 16) }
                val body = TextView(context).apply { text = "Вы набираете команду переадресации (*21* / *61* / *67*). Мошенники диктуют её под видом «защиты», чтобы перехватывать звонки и коды из банка. Сбросьте набор!"; setTextColor(Color.WHITE); textSize = 17f; setPadding(0, 0, 0, 24) }
                val closeBtn = Button(context).apply { text = "Понятно, закрыть"; textSize = 18f }
                box.addView(title); box.addView(body); box.addView(closeBtn)
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
                val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 80 }
                closeBtn.setOnClickListener { try { wm.removeView(box) } catch (_: Throwable) {} }
                wm.addView(box, params)
                Handler(Looper.getMainLooper()).postDelayed({ try { if (box.isAttachedToWindow) wm.removeView(box) } catch (_: Throwable) {} }, 14000L)
            } catch (_: Throwable) {}
        }
    }
}
