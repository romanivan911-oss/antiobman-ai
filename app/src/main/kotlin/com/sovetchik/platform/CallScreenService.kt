package com.sovetchik.platform

import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.content.ContextCompat
import com.sovetchik.core.CallContext
import com.sovetchik.service.AnalysisService

class CallScreenService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart ?: "Неизвестный номер"
        val isOutgoing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) callDetails.callDirection == Call.Details.DIRECTION_OUTGOING else false
        if (UssdGuard.isDangerousUssd(number)) {
            UssdGuard.triggerUssdWarning(applicationContext, number)
            respondToCall(callDetails, CallResponse.Builder().setDisallowCall(true).setRejectCall(true).build())
            return
        }
        val contacts = ContactsAdapter(applicationContext)
        val contactName = contacts.contactName(number)
        val isKnownContact = contactName != null
        CallRegistry.startCall(CallContext(number, isKnownContact, contactName, System.currentTimeMillis(), 0, false))
        if (!isOutgoing || !isKnownContact) {
            val svc = Intent(applicationContext, AnalysisService::class.java).apply {
                action = "ACTION_START_CALL"
                putExtra("number", number)
                putExtra("isOutgoing", isOutgoing)
            }
            try { ContextCompat.startForegroundService(applicationContext, svc) } catch (_: Throwable) {}
        }
        respondToCall(callDetails, CallResponse.Builder().build())
    }
}
