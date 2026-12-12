package com.sovetchik.platform

import android.content.Context
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.StorageService
import java.util.concurrent.atomic.AtomicBoolean

class VoskAsr(private val context: Context) : AsrPort {
    @Volatile private var model: Model? = null
    @Volatile private var recognizer: Recognizer? = null
    private val ready = AtomicBoolean(false)
    private val loading = AtomicBoolean(false)
    @Volatile private var callback: ((String) -> Unit)? = null
    @Volatile private var lastError: String? = null

    init {
        ensureLoaded()
    }

    private fun ensureLoaded() {
        if (ready.get()) {
            callback?.invoke("[Модель готова]")
            return
        }
        if (!loading.compareAndSet(false, true)) return
        callback?.invoke("[Распаковка модели...]")
        StorageService.unpack(
            context,
            "model-ru",
            "vosk-model-ru",
            { loadedModel ->
                model = loadedModel
                recognizer = Recognizer(loadedModel, 16000.0f)
                ready.set(true)
                loading.set(false)
                callback?.invoke("[Готов! Говорите]")
            },
            { err ->
                loading.set(false)
                lastError = err.message ?: "err"
                callback?.invoke("[Ошибка модели: $lastError]")
            }
        )
    }

    override fun start(onPartial: (String) -> Unit): Boolean {
        callback = onPartial
        if (lastError != null) onPartial("[Ошибка модели: $lastError]")
        ensureLoaded()
        return true
    }

    override fun feed(pcm: ShortArray) {
        val rec = recognizer ?: return
        if (!ready.get() || pcm.isEmpty()) return
        try {
            if (rec.acceptWaveForm(pcm, pcm.size)) {
                val text = JSONObject(rec.result).optString("text", "")
                if (text.isNotBlank()) callback?.invoke(text)
            } else {
                val partial = JSONObject(rec.partialResult).optString("partial", "")
                if (partial.isNotBlank()) callback?.invoke(partial)
            }
        } catch (_: Throwable) {}
    }

    override fun stop() {
        callback = null
        try {
            recognizer?.reset()
        } catch (_: Throwable) {}
    }
}
