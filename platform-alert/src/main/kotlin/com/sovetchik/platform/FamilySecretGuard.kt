package com.sovetchik.platform

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.sovetchik.core.common.Caregiver

object FamilySecretGuard {
    private val RELATIVE_DISTRESS_WORDS = listOf(
        "дтп", "авари", "сбил", "больниц", "реанимац", "операц", "следовател",
        "попал в беду", "задержан", "полиц", "нужны деньги", "спасти", "виновн"
    )
    private val RELATIVE_WORDS = listOf("мама", "мамочк", "папа", "сын", "сынок", "дочь", "дочка", "внук", "внучка", "бабушк", "дедушк", "родствен")
    @Volatile private var lastShownAt = 0L

    fun getSecretWord(context: Context): String =
        context.getSharedPreferences("sovetchik_family", Context.MODE_PRIVATE).getString("secret_word", "").orEmpty().trim()

    fun setSecretWord(context: Context, word: String) {
        context.getSharedPreferences("sovetchik_family", Context.MODE_PRIVATE).edit().putString("secret_word", word.trim()).apply()
    }

    fun checkTranscript(context: Context, transcript: String, caregivers: List<Caregiver>) {
        val low = transcript.lowercase()
        if (low.length < 8) return
        val hasDistress = RELATIVE_DISTRESS_WORDS.any { low.contains(it) }
        val hasRelative = RELATIVE_WORDS.any { low.contains(it) }
        if (!hasDistress || !hasRelative) return
        val now = System.currentTimeMillis()
        if (now - lastShownAt < 20_000L) return
        lastShownAt = now
        showSecretPrompt(context, getSecretWord(context), caregivers.firstOrNull { it.enabled && it.chatId.any { ch -> ch.isDigit() } })
    }

    private fun showSecretPrompt(context: Context, secretWord: String, primaryCaregiver: Caregiver?) {
        if (!Settings.canDrawOverlays(context)) return
        Handler(Looper.getMainLooper()).post {
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val box = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor(Color.parseColor("#880E4F"))
                    setPadding(44, 44, 44, 44)
                }
                val title = TextView(context).apply {
                    text = "🔑 ПРОВЕРЬТЕ СЕМЕЙНЫЙ ПАРОЛЬ!"
                    setTextColor(Color.WHITE)
                    textSize = 22f
                    setPadding(0, 0, 0, 14)
                }
                val body = TextView(context).apply {
                    text = if (secretWord.isNotEmpty()) {
                        "Спросите у звонящего кодовое слово: «$secretWord»! Мошенники часто подделывают голос близких и пугают ДТП или больницей. Если ответа нет — кладите трубку!"
                    } else {
                        "Задайте вопрос, ответ на который знает только ваш близкий! Мошенники часто подделывают голос родственников и пугают ДТП или больницей."
                    }
                    setTextColor(Color.WHITE)
                    textSize = 18f
                    setPadding(0, 0, 0, 22)
                }
                val closeBtn = Button(context).apply { text = "Понятно, закрыть"; textSize = 17f }
                box.addView(title)
                box.addView(body)
                if (primaryCaregiver != null) {
                    val callBtn = Button(context).apply {
                        text = "📞 Позвонить близкому: ${primaryCaregiver.name}"
                        textSize = 19f
                    }
                    callBtn.setOnClickListener {
                        try { wm.removeView(box) } catch (_: Throwable) {}
                        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${primaryCaregiver.chatId}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { context.startActivity(dial) } catch (_: Throwable) {}
                    }
                    box.addView(callBtn)
                }
                box.addView(closeBtn)
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
                val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER }
                closeBtn.setOnClickListener { try { wm.removeView(box) } catch (_: Throwable) {} }
                wm.addView(box, params)
                Handler(Looper.getMainLooper()).postDelayed({ try { if (box.isAttachedToWindow) wm.removeView(box) } catch (_: Throwable) {} }, 18000L)
            } catch (_: Throwable) {}
        }
    }
}
