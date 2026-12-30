package com.sovetchik.platform

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CallLog
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.sovetchik.core.CallContext
import com.sovetchik.core.decideContactSessionOnIdle
import com.sovetchik.core.isTrustedContact
import com.sovetchik.core.store.appendSession
import com.sovetchik.service.AnalysisService
import com.sovetchik.service.PipelineState

class PhoneStateReceiver : BroadcastReceiver() {
    companion object {
        @Volatile private var wasOffhook: Boolean = false
        @Volatile private var answeredAtMs: Long = 0L
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION") val rawNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        val number = rawNumber?.takeIf { it.isNotBlank() }
            ?: CallRegistry.current()?.number?.takeIf { it != "Неизвестный номер" }
            ?: readLastCallLogNumber(context)
            ?: "Неизвестный номер"
        if (UssdGuard.isDangerousUssd(number)) UssdGuard.triggerUssdWarning(context, number)
        val contacts = ContactsAdapter(context)
        val contactName = contacts.contactName(number)
        val isKnownContact = contactName != null

        if (state == TelephonyManager.EXTRA_STATE_RINGING) {
            wasOffhook = false
            answeredAtMs = 0L
            val caregivers = try { StoreAdapter(context).getCaregivers() } catch (_: Throwable) { emptyList() }
            CaregiverPriorityGuard.onIncomingCallFromCaregiverIfUrgent(context, number, caregivers)
            val ctx = CallContext(number, isKnownContact, contactName, System.currentTimeMillis(), 0, false)
            CallRegistry.startCall(ctx)
            if (ctx.isTrustedContact(false)) {
                PipelineState.isTrustedContact = true
                try { StoreAdapter(context).saveCallContext(ctx) } catch (_: Throwable) {}
            } else {
                PipelineState.isTrustedContact = false
            }
        } else if (state == TelephonyManager.EXTRA_STATE_OFFHOOK) {
            CaregiverPriorityGuard.stopLoudBreakthrough()
            val now = System.currentTimeMillis()
            if (!wasOffhook) {
                wasOffhook = true
                answeredAtMs = now
            }
            val prev = CallRegistry.current()
            val activeCtx = if (prev == null || prev.number == "Неизвестный номер") {
                val created = CallContext(number, isKnownContact, contactName, now, 0, false)
                CallRegistry.startCall(created)
                created
            } else {
                prev
            }
            if (activeCtx.isTrustedContact(false)) {
                PipelineState.isTrustedContact = true
                try { StoreAdapter(context).saveCallContext(activeCtx) } catch (_: Throwable) {}
            } else {
                PipelineState.isTrustedContact = false
                val svc = Intent(context, AnalysisService::class.java).apply {
                    action = "ACTION_START_CALL"
                    putExtra("number", activeCtx.number)
                }
                try { ContextCompat.startForegroundService(context, svc) } catch (_: Throwable) {}
            }
        } else if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            CaregiverPriorityGuard.stopLoudBreakthrough()
            val endedCtx = CallRegistry.current()
            val answered = wasOffhook
            val startTs = answeredAtMs
            wasOffhook = false
            answeredAtMs = 0L
            CallRegistry.endCall()

            val contactRec = decideContactSessionOnIdle(endedCtx, answered, startTs, System.currentTimeMillis())
            if (contactRec != null) {
                try {
                    val store = StoreAdapter(context)
                    store.saveAppState(appendSession(store.getAppState(), contactRec))
                } catch (_: Throwable) {}
            }
            PipelineState.isTrustedContact = false
            if (endedCtx == null || !endedCtx.isTrustedContact(false)) {
                val svc = Intent(context, AnalysisService::class.java).apply { action = "ACTION_STOP_CALL" }
                try { context.startService(svc) } catch (_: Throwable) {}
            }
        }
    }

    private fun readLastCallLogNumber(context: Context): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return null
        return try {
            context.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER), null, null, "${CallLog.Calls.DATE} DESC")?.use {
                if (it.moveToFirst()) it.getString(0)?.takeIf { s -> s.isNotBlank() } else null
            }
        } catch (_: Throwable) { null }
    }
}
