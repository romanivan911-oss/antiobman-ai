package com.sovetchik.screen

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.sovetchik.core.RiskState
import com.sovetchik.platform.AlertNotifier
import com.sovetchik.platform.HangupController
import com.sovetchik.platform.StoreAdapter

class RedCard @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) : LinearLayout(context, attrs, defStyleAttr) {
    private val titleTextView = TextView(context).apply { text = "ВЫСОКИЙ РИСК"; textSize = 24f; setTextColor(Color.WHITE); setPadding(16, 16, 16, 16) }
    private val threatTextView = TextView(context).apply { textSize = 18f; setTextColor(Color.WHITE); setPadding(16, 16, 16, 16) }
    private val adviceTextView = TextView(context).apply { textSize = 16f; setTextColor(Color.WHITE); setPadding(16, 16, 16, 16) }
    private val sentToCaregiverTextView = TextView(context).apply { text = "Доверенному лицу отправлено"; textSize = 12f; setTextColor(Color.WHITE); setPadding(16, 16, 16, 16); visibility = GONE }
    private var dismissCount = 0
    var onDismissed: ((Int) -> Unit)? = null

    init {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        setBackgroundColor(ContextCompat.getColor(context, android.R.color.holo_red_light))
        val hangupButton = Button(context).apply { text = "Положить трубку"; setBackgroundColor(ContextCompat.getColor(context, android.R.color.holo_red_dark)); setTextColor(Color.WHITE); setPadding(16, 16, 16, 16); setOnClickListener { HangupController.hangUp(context) } }
        val iWillHandleButton = Button(context).apply {
            text = "Я справлюсь"; setBackgroundColor(ContextCompat.getColor(context, android.R.color.holo_blue_dark)); setTextColor(Color.WHITE); setPadding(16, 16, 16, 16)
            setOnClickListener {
                dismissCount++; onDismissed?.invoke(dismissCount)
                if (dismissCount == 2) AlertNotifier.sendAutoSmsToCaregivers(context, "Тревога: пользователь повторно закрывает предупреждение о мошенничестве во время разговора!", StoreAdapter(context).getCaregivers())
                visibility = GONE; postDelayed({ visibility = VISIBLE }, 30_000L)
            }
        }
        addView(titleTextView); addView(threatTextView); addView(adviceTextView); addView(hangupButton); addView(iWillHandleButton); addView(sentToCaregiverTextView)
    }

    fun updateContent(riskState: RiskState) { threatTextView.text = riskState.headlineRu; adviceTextView.text = riskState.adviceRu }
    fun showSentToCaregiver() { sentToCaregiverTextView.visibility = VISIBLE }
    fun showOfflineMessage() { sentToCaregiverTextView.text = "Отправлю, когда появится связь"; sentToCaregiverTextView.visibility = VISIBLE }
}
