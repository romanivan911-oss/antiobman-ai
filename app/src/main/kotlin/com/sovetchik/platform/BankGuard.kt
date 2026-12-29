package com.sovetchik.platform

import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import com.sovetchik.core.*

object BankGuard {
    private val PROTECTED = listOf("sberbank", "sbol", "tinkoff", "tbank", "vtb", "alfabank", "gazprombank", "raiffeisen", "sovcombank", "pochtabank", "rshb", "psbank", "openbank", "yoomoney", "qiwi", "gosuslugi", "wildberries", "ozon", "avito", "anydesk", "teamviewer", "rustdesk")
    @Volatile private var isOverlayShown = false
    @Volatile private var activeView: View? = null
    @Volatile private var activeTimer: CountDownTimer? = null
    @Volatile private var dismissCount = 0
    @Volatile private var trackedWindowAt = 0L

    fun isProtectedApp(pkg: String): Boolean = pkg.lowercase().let { p ->
        !p.contains("sovetchik") && !p.contains("dialer") && !p.contains("telecom") && !p.contains("incallui") && PROTECTED.any { p.contains(it) }
    }

    fun onWindowChanged(ctx: Context, pkg: String) {
        val p = pkg.lowercase()
        if (p.contains("sovetchik") || p == "android" || p.contains("systemui")) return
        if (!isProtectedApp(p)) { if (isOverlayShown) hideOverlay(ctx, false); return }
        onAppOpened(ctx, pkg)
    }

    fun onAppOpened(ctx: Context, pkg: String) {
        if (!isProtectedApp(pkg) || CallRegistry.current() != null || !CallRegistry.isInRiskWindow() || isOverlayShown) return
        if (trackedWindowAt != CallRegistry.lastCallEndedAt) { trackedWindowAt = CallRegistry.lastCallEndedAt; dismissCount = 0 }
        logAttempt(ctx, "Открыто приложение во время щита: $pkg")
        // VoiceGuard disabled
        showStopScreen(ctx, pkg)
    }

    private fun logAttempt(ctx: Context, note: String) = runCatching {
        val store = StoreAdapter(ctx); val st = store.getAppState(); val last = st.sessions.lastOrNull() ?: return@runCatching
        if (note !in last.actions) store.saveAppState(st.copy(sessions = st.sessions.dropLast(1) + last.copy(actions = last.actions + note)))
    }

    private fun hideOverlay(ctx: Context, countDismiss: Boolean) {
        Handler(Looper.getMainLooper()).post {
            activeTimer?.cancel(); activeTimer = null; val v = activeView; activeView = null; isOverlayShown = false
            if (v != null) runCatching { val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager; if (v.isAttachedToWindow) wm.removeView(v) }
            if (countDismiss) {
                dismissCount++; logAttempt(ctx, "Закрыт щит банка (попытка #$dismissCount)")
                if (dismissCount == 2) {
                    val now = System.currentTimeMillis()
                    AlertNotifier.showHighAlertPush(ctx, SummaryBlock("bank_$now", RiskLevel.HIGH, "Тревога: пользователь повторно открывает банковское приложение после опасного звонка. Перезвоните ему!", now), StoreAdapter(ctx).getCaregivers())
                }
            }
        }
    }

    private fun showStopScreen(ctx: Context, pkg: String) {
        if (!Settings.canDrawOverlays(ctx)) return
        Handler(Looper.getMainLooper()).post {
            if (isOverlayShown) return@post
            try {
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager; isOverlayShown = true
                val remote = listOf("anydesk", "teamviewer", "rustdesk").any { pkg.lowercase().contains(it) }
                val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#B71C1C")); setPadding(56, 64, 56, 64) }
                val title = TextView(ctx).apply { text = if (remote) "🛑 СТОП! ПРОГРАММА УДАЛЁННОГО ДОСТУПА" else "🛑 ПАУЗА НА 15 СЕКУНД!"; setTextColor(Color.WHITE); textSize = 24f; gravity = Gravity.CENTER; setPadding(0, 0, 0, 20) }
                val body = TextView(ctx).apply { text = if (remote) "Мошенники просят установить AnyDesk / TeamViewer / RustDesk. Немедленно удалите программу!" else "Недавний разговор был похож на обман. Не переводите деньги на «безопасный счёт» и не диктуйте коды!"; setTextColor(Color.WHITE); textSize = 19f; gravity = Gravity.CENTER; setPadding(0, 0, 0, 28) }
                val callBtn = Button(ctx).apply { text = "📞 Позвонить близкому"; textSize = 19f }
                val homeBtn = Button(ctx).apply { text = "Выйти на главный экран"; textSize = 18f }
                val proceedBtn = Button(ctx).apply { text = "Подождите 15 сек..."; textSize = 17f; isEnabled = false }
                root.addView(title); root.addView(body); root.addView(callBtn); root.addView(homeBtn); root.addView(proceedBtn)
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
                val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type, WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.OPAQUE)
                callBtn.setOnClickListener {
                    hideOverlay(ctx, false)
                    val ph = runCatching { StoreAdapter(ctx).getCaregivers().firstOrNull { it.enabled && it.chatId.any(Char::isDigit) && !it.chatId.startsWith("@") }?.chatId }.getOrNull()
                    runCatching { ctx.startActivity((if (!ph.isNullOrBlank()) Intent(Intent.ACTION_DIAL, Uri.parse("tel:$ph")) else Intent(Intent.ACTION_DIAL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                homeBtn.setOnClickListener { hideOverlay(ctx, false); runCatching { ctx.startActivity(Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_HOME); flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } }
                proceedBtn.setOnClickListener { hideOverlay(ctx, true) }
                activeView = root; wm.addView(root, params)
                activeTimer = object : CountDownTimer(15_000L, 1000L) {
                    override fun onTick(ms: Long) { proceedBtn.text = "Продолжить через ${ms / 1000 + 1} сек..." }
                    override fun onFinish() { proceedBtn.isEnabled = true; proceedBtn.text = "Я понимаю риск, продолжить" }
                }.start()
            } catch (_: Throwable) { isOverlayShown = false; activeView = null }
        }
    }
}
