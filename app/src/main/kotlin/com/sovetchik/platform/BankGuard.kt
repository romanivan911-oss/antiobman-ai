package com.sovetchik.platform

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

object BankGuard {
    private val PROTECTED_KEYWORDS = listOf(
        "sberbank", "sbol", "tinkoff", "tbank", "vtb", "alfabank", "gazprombank",
        "raiffeisen", "sovcombank", "pochtabank", "rshb", "psbank", "openbank",
        "yoomoney", "qiwi", "gosuslugi", "wildberries", "ozon", "avito",
        "anydesk", "teamviewer", "rustdesk"
    )

    @Volatile private var isOverlayShown = false
    @Volatile private var lastDismissedPkg = ""
    @Volatile private var lastDismissedAt = 0L

    fun isProtectedApp(packageName: String): Boolean {
        val pkg = packageName.lowercase()
        if (pkg.contains("sovetchik")) return false
        return PROTECTED_KEYWORDS.any { pkg.contains(it) }
    }

    fun onAppOpened(context: Context, packageName: String) {
        if (!isProtectedApp(packageName)) return
        if (!CallRegistry.isInRiskWindow()) return
        if (isOverlayShown) return
        val now = System.currentTimeMillis()
        if (packageName == lastDismissedPkg && (now - lastDismissedAt) < 120_000L) return
        showStopScreen(context, packageName)
    }

    private fun showStopScreen(context: Context, packageName: String) {
        if (!Settings.canDrawOverlays(context)) return
        Handler(Looper.getMainLooper()).post {
            if (isOverlayShown) return@post
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                isOverlayShown = true
                val isRemoteTool = listOf("anydesk", "teamviewer", "rustdesk").any { packageName.lowercase().contains(it) }
                val root = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setBackgroundColor(Color.parseColor("#B71C1C"))
                    setPadding(56, 64, 56, 64)
                }
                val title = TextView(context).apply {
                    text = if (isRemoteTool) "🛑 СТОП! ПРОГРАММА УДАЛЁННОГО ДОСТУПА" else "🛑 ПАУЗА НА 10 СЕКУНД!"
                    setTextColor(Color.WHITE)
                    textSize = 24f
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, 24)
                }
                val body = TextView(context).apply {
                    text = if (isRemoteTool) "Мошенники просят установить AnyDesk / TeamViewer / RustDesk, чтобы украсть деньги с телефона. Немедленно удалите программу и положите трубку!"
                    else "Вы сейчас говорили с незнакомцем. Не переводите деньги на «безопасный счёт», не оформляйте кредит и не называйте коды под диктовку!"
                    setTextColor(Color.WHITE)
                    textSize = 19f
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, 32)
                }
                val homeBtn = Button(context).apply {
                    text = "Выйти на главный экран"
                    textSize = 19f
                }
                val proceedBtn = Button(context).apply {
                    text = "Подождите 10 сек..."
                    textSize = 17f
                    isEnabled = false
                }
                root.addView(title); root.addView(body); root.addView(homeBtn); root.addView(proceedBtn)
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
                val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type, WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.OPAQUE)
                fun closeOverlay() {
                    lastDismissedPkg = packageName
                    lastDismissedAt = System.currentTimeMillis()
                    isOverlayShown = false
                    try { if (root.isAttachedToWindow) wm.removeView(root) } catch (_: Throwable) {}
                }
                homeBtn.setOnClickListener {
                    closeOverlay()
                    val home = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_HOME); flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                    try { context.startActivity(home) } catch (_: Throwable) {}
                }
                proceedBtn.setOnClickListener { closeOverlay() }
                wm.addView(root, params)
                object : CountDownTimer(10_000L, 1000L) {
                    override fun onTick(ms: Long) { proceedBtn.text = "Продолжить через ${ms / 1000 + 1} сек..." }
                    override fun onFinish() { proceedBtn.isEnabled = true; proceedBtn.text = "Я понимаю риск, продолжить" }
                }.start()
            } catch (_: Throwable) { isOverlayShown = false }
        }
    }
}
