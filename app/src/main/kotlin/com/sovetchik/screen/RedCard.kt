package com.sovetchik.screen
import com.sovetchik.platform.HangupController

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.sovetchik.core.Constants
import com.sovetchik.core.RiskState

class RedCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val titleTextView: TextView
    private val threatTextView: TextView
    private val adviceTextView: TextView
    private val hangupButton: Button
    private val iWillHandleButton: Button
    private val sentToCaregiverTextView: TextView

    init {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(ContextCompat.getColor(context, android.R.color.holo_red_light))

        titleTextView = TextView(context).apply {
            text = "ВЫСОКИЙ РИСК"
            setTextSize(24f)
            setTextColor(Color.WHITE)
            setPadding(16, 16, 16, 16)
        }

        threatTextView = TextView(context).apply {
            setTextSize(18f)
            setTextColor(Color.WHITE)
            setPadding(16, 16, 16, 16)
        }

        adviceTextView = TextView(context).apply {
            setTextSize(16f)
            setTextColor(Color.WHITE)
            setPadding(16, 16, 16, 16)
        }

        hangupButton = Button(context).apply {
            text = "Положить трубку"
            setBackgroundColor(ContextCompat.getColor(context, android.R.color.holo_red_dark))
            setTextColor(Color.WHITE)
            setPadding(16, 16, 16, 16)
            setOnClickListener {
                HangupController.hangUp(context)
            }
        }

        iWillHandleButton = Button(context).apply {
            text = "Я справлюсь"
            setBackgroundColor(ContextCompat.getColor(context, android.R.color.holo_blue_dark))
            setTextColor(Color.WHITE)
            setPadding(16, 16, 16, 16)
            setOnClickListener {
                // сворачивает на OVERLAY_COLLAPSE_MS
                // TODO: реализовать сворачивание
            }
        }

        sentToCaregiverTextView = TextView(context).apply {
            text = "Опекуну отправлено"
            setTextSize(12f)
            setTextColor(Color.WHITE)
            setPadding(16, 16, 16, 16)
            visibility = GONE
        }

        addView(titleTextView)
        addView(threatTextView)
        addView(adviceTextView)
        addView(hangupButton)
        addView(iWillHandleButton)
        addView(sentToCaregiverTextView)
    }

    fun updateContent(riskState: RiskState) {
        threatTextView.text = riskState.headlineRu
        adviceTextView.text = riskState.adviceRu
    }

    fun showSentToCaregiver() {
        sentToCaregiverTextView.visibility = VISIBLE
    }

    fun showOfflineMessage() {
        sentToCaregiverTextView.text = "Отправлю, когда появится связь"
        sentToCaregiverTextView.visibility = VISIBLE
    }
}
