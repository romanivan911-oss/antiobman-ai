package com.sovetchik.platform

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class OverlayController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: LinearLayout? = null
    private var textView: TextView? = null
    private var autoHideRunnable: Runnable? = null

    @Volatile var isVisible: Boolean = false
    @Volatile var isRedCard: Boolean = false
    @Volatile var listeningStarted: Boolean = false
    @Volatile var lastText: String = ""

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun openOverlaySettings() {
        try {
            val i = android.content.Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:${context.packageName}")
            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
        } catch (_: Throwable) {}
    }

    fun showCollapsed(text: String) {
        lastText = text
        isVisible = true
        isRedCard = false
        showBanner(text, Color.parseColor("#1B5E20"), autoHideMs = 25_000L)
    }

    fun showRedCard(text: String) {
        lastText = text
        isVisible = true
        isRedCard = true
        showBanner(text, Color.parseColor("#B71C1C"), autoHideMs = 45_000L)
    }

    private fun showBanner(text: String, bgColor: Int, autoHideMs: Long) {
        if (!canDrawOverlays()) return
        mainHandler.post {
            try {
                autoHideRunnable?.let { mainHandler.removeCallbacks(it) }
                if (overlayView != null && textView != null) {
                    overlayView?.setBackgroundColor(bgColor)
                    textView?.text = text
                } else {
                    hideViewOnly()
                    val container = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setBackgroundColor(bgColor)
                        setPadding(32, 26, 24, 26)
                    }
                    val newTv = TextView(context).apply {
                        this.text = text
                        setTextColor(Color.WHITE)
                        textSize = 18f
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = 16
                        }
                    }
                    val closeBtn = Button(context).apply {
                        this.text = "✕ Закрыть"
                        textSize = 15f
                        setOnClickListener { hide() }
                    }
                    container.addView(newTv)
                    container.addView(closeBtn)

                    val params = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
                        PixelFormat.TRANSLUCENT
                    ).apply {
                        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                        y = 80
                    }
                    wm.addView(container, params)
                    overlayView = container
                    textView = newTv
                }
                val r = Runnable { hide() }
                autoHideRunnable = r
                mainHandler.postDelayed(r, autoHideMs)
            } catch (_: Throwable) {}
        }
    }

    private fun hideViewOnly() {
        autoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        autoHideRunnable = null
        overlayView?.let { v ->
            try { wm.removeView(v) } catch (_: Throwable) {}
        }
        overlayView = null
        textView = null
    }

    fun hide() {
        isVisible = false
        isRedCard = false
        mainHandler.post { hideViewOnly() }
    }
}
