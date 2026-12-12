package com.sovetchik.platform

import android.telecom.TelecomManager
import android.content.Context
import androidx.core.content.ContextCompat

/**
 * Контроллер завершения вызова.
 * Вызывается **только** по нажатию кнопки «Положить трубку», никогда автоматически.
 * Не блокирует звонки, не сбрасывает вызовы — только завершает текущий разговор.
 */
object HangupController {
    /**
     * Завершает текущий вызов через TelecomManager.
     * Возвращает true, если вызов был успешно завершён.
     * Вызывается только из кнопки «Положить трубку» и ниоткуда больше.
     */
    fun hangUp(context: Context): Boolean {
        return try {
            val telecomManager = ContextCompat.getSystemService(context, TelecomManager::class.java)
            telecomManager?.endCall()
            true
        } catch (e: SecurityException) {
            // Если нет разрешения на завершение вызова, возвращаем false
            false
        } catch (e: Exception) {
            // В случае других ошибок также возвращаем false
            false
        }
    }
}
