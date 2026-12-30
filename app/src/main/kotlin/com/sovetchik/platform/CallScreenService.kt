package com.sovetchik.platform

import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.content.ContextCompat
import com.sovetchik.core.CallContext
import com.sovetchik.core.isTrustedContact
import com.sovetchik.service.AnalysisService
import com.sovetchik.service.PipelineState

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
        val callCtx = CallContext(number, isKnownContact, contactName, System.currentTimeMillis(), 0, false)
        CallRegistry.startCall(callCtx)
        if (callCtx.isTrustedContact(false)) {
            PipelineState.isTrustedContact = true
            try { StoreAdapter(applicationContext).saveCallContext(callCtx) } catch (_: Throwable) {}
        } else {
            PipelineState.isTrustedContact = false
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
