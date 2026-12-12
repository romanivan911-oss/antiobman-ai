package com.sovetchik.platform

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.sovetchik.core.common.Caregiver
import com.sovetchik.core.common.AlertMessage as SummaryBlock

object AlertNotifier {
    private const val CHANNEL_ID = "sovetchik_high_alert"

    fun showHighAlertPush(context: Context, block: SummaryBlock, caregivers: List<Caregiver>): List<String> {
        CaregiverPriorityGuard.markHighAlertTriggered(context)
        val logActions = mutableListOf<String>()
        val sentDetails = sendAutoSmsToCaregivers(context, block.text, caregivers)
        if (sentDetails.isNotEmpty()) {
            logActions.addAll(sentDetails)
        } else {
            val hasPhone = caregivers.any { it.enabled && it.chatId.any(Char::isDigit) && !it.chatId.startsWith("@") }
            if (!hasPhone) {
                logActions.add("Авто-СМС не отправлено: не указан номер телефона близкого")
            } else {
                logActions.add("Авто-СМС не отправлено: нет разрешения на СМС")
            }
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Срочные предупреждения о мошенниках",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Оповещения при обнаружении опасных фраз в разговоре"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }

        val statusSuffix = if (sentDetails.isNotEmpty()) {
            "\n✅ ${sentDetails.joinToString("; ")}"
        } else {
            "\n⚠️ Добавьте номер телефона близкого в Настройках для авто-СМС"
        }
        val fullText = block.text + statusSuffix

        val firstPhone = caregivers.firstOrNull { it.enabled && it.chatId.any(Char::isDigit) && !it.chatId.startsWith("@") }?.chatId
        val dialIntent = if (!firstPhone.isNullOrBlank()) {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$firstPhone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingDial = PendingIntent.getActivity(
            context,
            203,
            dialIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

        val notif = builder
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("🔴 ТРЕВОГА! Опасный разговор")
            .setContentText(fullText)
            .setStyle(Notification.BigTextStyle().bigText(fullText))
            .setAutoCancel(true)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_call,
                    "Позвонить близкому",
                    pendingDial
                ).build()
            )
            .build()

        nm.notify(202, notif)
        logActions.add("Push-уведомление показано на экране")
        return logActions
    }

    private fun sendAutoSmsToCaregivers(context: Context, text: String, caregivers: List<Caregiver>): List<String> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        } ?: return emptyList()

        val delivered = mutableListOf<String>()
        for (cg in caregivers) {
            if (!cg.enabled) continue
            val phone = cg.chatId.trim()
            if (phone.isEmpty() || phone.startsWith("@") || !phone.any(Char::isDigit)) continue
            try {
                val parts = smsManager.divideMessage(text)
                smsManager.sendMultipartTextMessage(phone, null, parts, null, null)
                delivered.add("Авто-СМС отправлено: ${cg.name} ($phone)")
            } catch (_: Throwable) {
                delivered.add("Ошибка отправки СМС: ${cg.name} ($phone)")
            }
        }
        return delivered
    }
}
