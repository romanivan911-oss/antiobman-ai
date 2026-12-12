package com.sovetchik.platform

import com.sovetchik.core.Constants
import com.sovetchik.core.Types.CallContext
import com.sovetchik.core.Types.TriggerHit
import com.sovetchik.core.Types.RiskState
import com.sovetchik.core.Types.Category
import com.sovetchik.core.Types.SessionRecord
import com.sovetchik.core.store.StorePort

interface AsrPort {
    fun startListening(callContext: CallContext)
    fun stopListening()
    fun processAudioChunk(chunk: ByteArray)
    fun getRiskState(): RiskState?
    fun getTriggerHits(): List<TriggerHit>
    fun getActiveCategories(): List<Category>
    fun getSessionRecords(): List<SessionRecord>
    fun getCallContext(): CallContext?
    fun isListening(): Boolean
}

class AsrPortImpl(private val store: StorePort) : AsrPort {
    private var isListening = false
    private var callContext: CallContext? = null
    private val triggerHits = mutableListOf<TriggerHit>()
    private val sessionRecords = mutableListOf<SessionRecord>()

    override fun startListening(callContext: CallContext) {
        this.callContext = callContext
        this.isListening = true
        // Здесь будет логика запуска аудио-потока и ASR
    }

    override fun stopListening() {
        this.isListening = false
        // Здесь будет логика остановки аудио-потока и ASR
    }

    override fun processAudioChunk(chunk: ByteArray) {
        if (!isListening) return
        
        // Здесь будет логика обработки чанка аудио для распознавания речи
        // В реальной реализации здесь будет вызов ASR-движка
    }

    override fun getRiskState(): RiskState? {
        // Здесь будет логика расчета уровня риска на основе triggerHits
        return store.getRiskState()
    }

    override fun getTriggerHits(): List<TriggerHit> {
        return store.getTriggerHits()
    }

    override fun getActiveCategories(): List<Category> {
        // Возвращаем активные категории из состояния приложения
        return store.getAppState().categories.filter { it.enabled }
    }

    override fun getSessionRecords(): List<SessionRecord> {
        return store.getSessions()
    }

    override fun getCallContext(): CallContext? {
        return callContext
    }

    override fun isListening(): Boolean {
        return isListening
    }
}
