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
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

object LinkAndApkGuard {
    private val OFFICIAL_DOMAINS = setOf(
        "sberbank.ru", "online.sberbank.ru", "tbank.ru", "tinkoff.ru", "vtb.ru",
        "alfabank.ru", "gazprombank.ru", "raiffeisen.ru", "sovcombank.ru",
        "gosuslugi.ru", "esia.gosuslugi.ru", "nalog.gov.ru", "pochta.ru",
        "wildberries.ru", "ozon.ru", "avito.ru", "cdek.ru", "yandex.ru", "vk.com", "telegram.org", "t.me"
    )
    private val BRAND_KEYWORDS = listOf(
        "sber", "сбер", "tbank", "tinkoff", "тинькоф", "vtb", "втб", "alfa", "альфа",
        "gosuslug", "госуслуг", "nalog", "налог", "pochta", "почт", "wildberr", "ozon",
        "avito", "авито", "cdek", "сдэк", "telegram", "телеграм"
    )
    private val RISKY_TLDS = listOf(".xyz", ".top", ".site", ".online", ".icu", ".vip", ".click", ".tk", ".ml", ".ga", ".cf", ".buzz")
    private val SHORTENERS = listOf("clck.ru", "bit.ly", "tinyurl.com", "cutt.ly", "is.gd", "goo.su", "vk.cc")
    private val LURE_WORDS = listOf("выплат", "компенсац", "посылк", "штраф", "голос", "подарок", "приз", "бонус", "фото", "список", "проверь")
    private val URL_REGEX = Regex("(https?://[\\w.-]+(?:/[\\w./?%&=-]*)?|[\\w-]+\\.(?:ru|com|net|org|xyz|top|site|online|icu|vip|click|su|рф)(?:/[\\w./?%&=-]*)?)", RegexOption.IGNORE_CASE)
    private val APK_REGEX = Regex("\\S+\\.apk\\b", RegexOption.IGNORE_CASE)

    @Volatile private var lastWarnAt = 0L

    fun analyzeNotification(context: Context, packageName: String, title: String, body: String) {
        val pkg = packageName.lowercase()
        if (pkg.contains("sovetchik") || pkg.contains("systemui")) return
        val full = "$title $body".trim()
        if (full.isEmpty()) return

        if (APK_REGEX.containsMatchIn(full)) {
            triggerWarning(
                context,
                "🛑 ОСТОРОЖНО! В СООБЩЕНИИ ВИРУС (.APK)",
                "Вам прислали установочный файл (.apk) под видом фото, видео или списка. Не открывайте и не устанавливайте его — это программа для кражи денег из банков!"
            )
            return
        }

        val urls = URL_REGEX.findAll(full).map { it.value.lowercase() }.toList()
        if (urls.isEmpty()) return
        val lowText = full.lowercase()

        for (rawUrl in urls) {
            val host = extractHost(rawUrl)
            if (host.isEmpty() || isOfficialHost(host)) continue
            val isBrandSpoof = BRAND_KEYWORDS.any { host.contains(it) }
            val isRiskyTldWithLure = RISKY_TLDS.any { host.endsWith(it) } && LURE_WORDS.any { lowText.contains(it) }
            val isShortenerWithLure = SHORTENERS.any { host == it || host.endsWith(".$it") } && LURE_WORDS.any { lowText.contains(it) }

            if (isBrandSpoof || isRiskyTldWithLure || isShortenerWithLure) {
                triggerWarning(
                    context,
                    "🛑 ПОДОЗРИТЕЛЬНАЯ ССЫЛКА В СООБЩЕНИИ!",
                    "Обнаружена опасная или поддельная ссылка ($host). Мошенники маскируются под банки, Госуслуги или доставку, чтобы украсть пароли. Не переходите по ней!"
                )
                return
            }
        }
    }

    fun onPackageInstallerOpened(context: Context) {
        triggerWarning(
            context,
            "⚠️ УСТАНОВКА ПРОГРАММЫ ВНЕ МАГАЗИНА",
            "Вы устанавливаете приложение из файла (.apk). Никогда не устанавливайте программы, присланные в Telegram, WhatsApp или СМС незнакомцами!"
        )
    }

    private fun extractHost(url: String): String {
        val noProto = url.removePrefix("https://").removePrefix("http://")
        return noProto.substringBefore("/").substringBefore("?").substringBefore(":").removePrefix("www.")
    }

    private fun isOfficialHost(host: String): Boolean {
        return OFFICIAL_DOMAINS.any { host == it || host.endsWith(".$it") }
    }

    private fun triggerWarning(context: Context, titleText: String, bodyText: String) {
        val now = System.currentTimeMillis()
        if (now - lastWarnAt < 8000L) return
        lastWarnAt = now
        showPush(context, titleText, bodyText)
        showOverlay(context, titleText, bodyText)
    }

    private fun showPush(context: Context, titleText: String, bodyText: String) {
        try {
            val ch = "phishing_apk_alert"
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(NotificationChannel(ch, "Защита от фишинга и вирусов", NotificationManager.IMPORTANCE_HIGH))
            }
            val n = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, ch).setContentTitle(titleText).setContentText(bodyText).setSmallIcon(android.R.drawable.ic_dialog_alert).setAutoCancel(true).build()
            } else {
                @Suppress("DEPRECATION") Notification.Builder(context).setContentTitle(titleText).setContentText(bodyText).setSmallIcon(android.R.drawable.ic_dialog_alert).build()
            }
            nm.notify(9418, n)
        } catch (_: Throwable) {}
    }

    private fun showOverlay(context: Context, titleText: String, bodyText: String) {
        if (!Settings.canDrawOverlays(context)) return
        Handler(Looper.getMainLooper()).post {
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#B71C1C")); setPadding(44, 44, 44, 44) }
                val title = TextView(context).apply { text = titleText; setTextColor(Color.WHITE); textSize = 21f; setPadding(0, 0, 0, 14) }
                val body = TextView(context).apply { text = bodyText; setTextColor(Color.WHITE); textSize = 17f; setPadding(0, 0, 0, 22) }
                val closeBtn = Button(context).apply { text = "Понятно, закрыть"; textSize = 18f }
                box.addView(title); box.addView(body); box.addView(closeBtn)
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
                val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 80 }
                closeBtn.setOnClickListener { try { wm.removeView(box) } catch (_: Throwable) {} }
                wm.addView(box, params)
                Handler(Looper.getMainLooper()).postDelayed({ try { if (box.isAttachedToWindow) wm.removeView(box) } catch (_: Throwable) {} }, 15000L)
            } catch (_: Throwable) {}
        }
    }
}
