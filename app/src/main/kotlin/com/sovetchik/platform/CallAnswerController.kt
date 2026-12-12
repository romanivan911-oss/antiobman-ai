package com.sovetchik.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

class CallAnswerController(private val context: Context) {
    fun answerIfRinging(): Boolean {
        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS)
            != PackageManager.PERMISSION_GRANTED) {
            // Показать подсказку о необходимости разрешения
            return false
        }
        
        try {
            telecomManager.acceptRingingCall()
            return true
        } catch (e: SecurityException) {
            // Обработка ошибки безопасности
            return false
        }
    }
}
