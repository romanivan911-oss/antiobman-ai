package com.sovetchik.platform

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

interface OverlayPort {
    var listeningStarted: Boolean
    var onRedCardDismissed: (() -> Unit)?
    fun showRedCard(text: String)
    fun showDoorstepBanner(text: String)
    fun hide()
}

class OverlayController(private val context: Context) : OverlayPort {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: LinearLayout? = null
    private var autoHideRunnable: Runnable? = null
    private var activeAnimator: ValueAnimator? = null

    @Volatile var isVisible: Boolean = false
    @Volatile var isRedCard: Boolean = false
    @Volatile override var listeningStarted: Boolean = false
    @Volatile var lastText: String = ""
    override var onRedCardDismissed: (() -> Unit)? = null

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun openOverlaySettings() {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun showCollapsed(text: String) {
        lastText = text; isVisible = true; isRedCard = false
        showBanner(text, Color.parseColor("#1B5E20"), autoHideMs = 25_000L, redMode = false)
    }

    override fun showRedCard(text: String) {
        lastText = text; isVisible = true; isRedCard = true
        showBanner(text, Color.parseColor("#B71C1C"), autoHideMs = 0L, redMode = true, textSp = 18f)
    }

    override fun showDoorstepBanner(text: String) {
        lastText = text; isVisible = true; isRedCard = true
        showBanner(text, Color.parseColor("#E65100"), autoHideMs = 45_000L, redMode = false, textSp = 22f)
    }

    fun showInfoBanner(text: String, bgHex: String = "#1565C0", autoHideMs: Long = 25_000L, textSp: Float = 20f) {
        lastText = text; isVisible = true; isRedCard = false
        showBanner(text, Color.parseColor(bgHex), autoHideMs = autoHideMs, redMode = false, textSp = textSp)
    }

    private fun showBanner(text: String, bgColor: Int, autoHideMs: Long, redMode: Boolean, textSp: Float = 18f) {
        if (!canDrawOverlays()) return
        if (!listeningStarted && !redMode) return
        mainHandler.post {
            try {
                hideViewOnly()
                val container = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        setColor(bgColor)
                        cornerRadius = dp(16).toFloat()
                    }
                    setPadding(dp(16), dp(14), dp(14), dp(14))
                }
                val newTv = TextView(context).apply {
                    this.text = text
                    setTextColor(Color.WHITE)
                    textSize = textSp
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(12)
                    }
                }
                container.addView(newTv)

                if (!redMode) {
                    val closeBtn = Button(context).apply {
                        this.text = "✕ Закрыть"
                        textSize = 14f
                        setOnClickListener { hide() }
                    }
                    container.addView(closeBtn)
                } else {
                    val sqSize = dp(104)
                    val holdBox = FrameLayout(context).apply {
                        layoutParams = LinearLayout.LayoutParams(sqSize, sqSize)
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor("#7F0000"))
                            cornerRadius = dp(16).toFloat()
                            setStroke(dp(2), Color.WHITE)
                        }
                        clipToOutline = true
                    }
                    val fillView = View(context).apply {
                        layoutParams = FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START)
                        setBackgroundColor(Color.parseColor("#FF5252"))
                    }
                    val labelTv = TextView(context).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        gravity = Gravity.CENTER
                        this.text = "✕\nДержать\n2 сек"
                        setTextColor(Color.WHITE)
                        textSize = 15f
                        setTypeface(null, Typeface.BOLD)
                    }
                    holdBox.addView(fillView)
                    holdBox.addView(labelTv)

                    var holdTask: Runnable? = null
                    holdBox.setOnTouchListener { v, ev ->
                        when (ev.action) {
                            MotionEvent.ACTION_DOWN -> {
                                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                activeAnimator?.cancel()
                                val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                                    duration = 2000L
                                    interpolator = LinearInterpolator()
                                    addUpdateListener { va ->
                                        val frac = va.animatedValue as Float
                                        val lp = fillView.layoutParams
                                        lp.width = (sqSize * frac).toInt()
                                        fillView.layoutParams = lp
                                        val leftSec = ((1f - frac) * 2.0f).coerceAtLeast(0f)
                                        labelTv.text = String.format("Держите\n%.1f с", leftSec)
                                    }
                                }
                                activeAnimator = anim
                                anim.start()
                                val r = Runnable {
                                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    showAnchorQuestion(text)
                                }
                                holdTask = r
                                mainHandler.postDelayed(r, 2000L)
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                holdTask?.let { mainHandler.removeCallbacks(it) }
                                activeAnimator?.cancel()
                                activeAnimator = null
                                val lp = fillView.layoutParams
                                lp.width = 0
                                fillView.layoutParams = lp
                                labelTv.text = "✕\nДержать\n2 сек"
                                true
                            }
                            else -> false
                        }
                    }
                    container.addView(holdBox)
                }

                val topOffsetPx = if (redMode) dp(80) else dp(32)
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = topOffsetPx
                }
                wm.addView(container, params)
                overlayView = container
                if (autoHideMs > 0L) {
                    val r = Runnable { hide() }; autoHideRunnable = r; mainHandler.postDelayed(r, autoHideMs)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun showAnchorQuestion(alertText: String) {
        hideViewOnly()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#880E4F"))
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        val qTv = TextView(context).apply {
            text = "Вы звонили сами?"; setTextColor(Color.WHITE); textSize = 20f; setPadding(0, 0, 0, dp(12))
        }
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val noBtn = Button(context).apply {
            text = "Нет, мне позвонили"; textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val yesBtn = Button(context).apply {
            text = "Да, я сам"; textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        noBtn.setOnClickListener {
            qTv.text = "Положите трубку и позвоните близкому!"
            noBtn.text = "Положить трубку"
            yesBtn.text = "Позвонить близкому"
            noBtn.setOnClickListener { HangupController.hangUp(context); hide() }
            yesBtn.setOnClickListener {
                val ph = runCatching { StoreAdapter(context).getCaregivers().firstOrNull { it.enabled && it.chatId.any(Char::isDigit) && !it.chatId.startsWith("@") }?.chatId }.getOrNull()
                runCatching { context.startActivity((if (!ph.isNullOrBlank()) Intent(Intent.ACTION_DIAL, Uri.parse("tel:$ph")) else Intent(Intent.ACTION_DIAL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                hide()
            }
        }
        yesBtn.setOnClickListener {
            listeningStarted = false
            hide()
            onRedCardDismissed?.invoke()
            runCatching { com.sovetchik.service.AnalysisService.stop(context) }
        }
        row.addView(noBtn); row.addView(yesBtn); box.addView(qTv); box.addView(row)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(80)
        }
        runCatching { wm.addView(box, params); overlayView = box }
    }

    private fun hideViewOnly() {
        activeAnimator?.cancel(); activeAnimator = null
        autoHideRunnable?.let { mainHandler.removeCallbacks(it) }; autoHideRunnable = null
        overlayView?.let { v -> runCatching { wm.removeView(v) } }; overlayView = null
    }

    override fun hide() {
        isVisible = false; isRedCard = false
        mainHandler.post { hideViewOnly() }
    }
}
