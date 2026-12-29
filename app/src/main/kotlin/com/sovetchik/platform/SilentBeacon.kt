package com.sovetchik.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.sovetchik.core.Caregiver

object SilentBeacon {
    private const val PREF = "silent_beacon"
    private const val KEY_LAST_AT = "last_sent_at"
    private const val RATE_LIMIT_MS = 900_000L

    fun maybeSend(context: Context, topicRu: String, caregivers: List<Caregiver>, now: Long = System.currentTimeMillis()): Boolean {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (now - sp.getLong(KEY_LAST_AT, 0L) < RATE_LIMIT_MS) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return false
        val phones = caregivers.filter { it.enabled && it.chatId.any(Char::isDigit) && !it.chatId.startsWith("@") }.map { it.chatId.trim() }
        if (phones.isEmpty()) return false
        val sms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context.getSystemService(SmsManager::class.java) else @Suppress("DEPRECATION") SmsManager.getDefault()
        sms ?: return false
        val text = "Идёт долгий разговор с незнакомого номера на тему «$topicRu». Позвоните через 5 минут, спросите, как дела."
        var sent = false
        for (p in phones) {
            runCatching {
                sms.sendMultipartTextMessage(p, null, sms.divideMessage(text), null, null)
                sent = true
            }
        }
        if (sent) sp.edit().putLong(KEY_LAST_AT, now).apply()
        return sent
    }
}
