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

object OtpGuard {
    private val OTP_KEYWORDS = listOf(
        "код", "парол", "подтвер", "никому", "смс", "sms", "code", "otp", "pin",
        "вход", "авториз", "списан", "перевод", "заявк", "кредит", "госуслуг"
    )
    private val DIGIT_CODE_REGEX = Regex("(?<!\\d)\\d{4,8}(?!\\d)")
    @Volatile private var lastOtpAlertAt = 0L

    fun containsOtpCode(text: String): Boolean {
        val low = text.lowercase()
        if (!DIGIT_CODE_REGEX.containsMatchIn(low)) return false
        return OTP_KEYWORDS.any { low.contains(it) }
    }

    fun onNotificationText(context: Context, packageName: String, title: String, body: String) {
        if (packageName.lowercase().contains("sovetchik")) return
        val fullText = "$title $body".trim()
        if (fullText.isEmpty()) return

        // Проверяем OTP-код во время активного звонка
        if (CallRegistry.current() != null && containsOtpCode(fullText)) {
            triggerOtpAlert(context)
        }
    }

    fun triggerOtpAlert(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastOtpAlertAt < 6000L) return
        lastOtpAlertAt = now
        vibrateStrong(context)
        showPush(context)
        showOverlay(context)
    }

    private fun vibrateStrong(context: Context) {
        try {
            val pattern = longArrayOf(0, 500, 150, 500, 150, 700)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION") val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                else @Suppress("DEPRECATION") v?.vibrate(1200L)
            }
        } catch (_: Throwable) {}
    }

    private fun showPush(context: Context) {
        try {
            val ch = "otp_shield_alert"
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(NotificationChannel(ch, "Защита одноразовых кодов", NotificationManager.IMPORTANCE_HIGH))
            }
            val n = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, ch).setContentTitle("🛑 НИКОМУ НЕ НАЗЫВАЙТЕ ЭТОТ КОД!").setContentText("Пришёл код во время разговора. Сотрудники банков и Госуслуг никогда не спрашивают коды!").setSmallIcon(android.R.drawable.ic_dialog_alert).setAutoCancel(true).build()
            } else {
                @Suppress("DEPRECATION") Notification.Builder(context).setContentTitle("🛑 НИКОМУ НЕ НАЗЫВАЙТЕ ЭТОТ КОД!").setContentText("Пришёл код во время разговора. Сотрудники банков и Госуслуг никогда не спрашивают коды!").setSmallIcon(android.R.drawable.ic_dialog_alert).build()
            }
            nm.notify(9415, n)
        } catch (_: Throwable) {}
    }

    private fun showOverlay(context: Context) {
        if (!Settings.canDrawOverlays(context)) return
        Handler(Looper.getMainLooper()).post {
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#B71C1C")); setPadding(48, 48, 48, 48) }
                val title = TextView(context).apply { text = "🛑 НИКОМУ НЕ НАЗЫВАЙТЕ ЭТОТ КОД!"; setTextColor(Color.WHITE); textSize = 23f; setPadding(0, 0, 0, 16) }
                val body = TextView(context).apply { text = "Вам только что пришёл одноразовый код во время звонка. Ни банк, ни полиция, ни Госуслуги НИКОГДА не просят продиктовать код из СМС или пуша. Положите трубку!"; setTextColor(Color.WHITE); textSize = 18f; setPadding(0, 0, 0, 24) }
                val closeBtn = Button(context).apply { text = "Я никому не скажу код (закрыть)"; textSize = 18f }
                box.addView(title); box.addView(body); box.addView(closeBtn)
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
                val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER }
                closeBtn.setOnClickListener { try { wm.removeView(box) } catch (_: Throwable) {} }
                wm.addView(box, params)
                Handler(Looper.getMainLooper()).postDelayed({ try { if (box.isAttachedToWindow) wm.removeView(box) } catch (_: Throwable) {} }, 15000L)
            } catch (_: Throwable) {}
        }
    }
}
