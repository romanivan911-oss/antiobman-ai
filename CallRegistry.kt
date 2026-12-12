package com.sovetchik.platform

import com.sovetchik.core.Types.CallContext
import com.sovetchik.core.store.StorePort

class CallRegistry(private val store: StorePort) {
    private var currentCall: CallContext? = null
    
    fun startCall(ctx: CallContext) {
        currentCall = ctx
    }

    fun current(): CallContext? {
        return currentCall
    }

    fun updateDuration(sec: Int) {
        val call = currentCall ?: return
        currentCall = call.copy(durationSec = sec)
    }

    fun endCall() {
        currentCall = null
    }

    fun isRinging(): Boolean {
        val call = currentCall ?: return false
        return call.durationSec == 0
    }

    fun markAnswered(at: Long) {
        val call = currentCall ?: return
        currentCall = call.copy(startedAt = at, durationSec = 0)
    }
}
