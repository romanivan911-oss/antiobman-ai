package com.sovetchik.platform

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.sovetchik.screen.settings.*
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class GemmaAnalyzer(private val context: Context) {
    private val executor = Executors.newSingleThreadExecutor()
    private var liteRtEngine: Engine? = null
    private val ready = AtomicBoolean(false)
    private val loading = AtomicBoolean(false)
    private val busy = AtomicBoolean(false)
    private var lastAnalyzedHash = 0
    @Volatile var lastError: String? = null
    @Volatile var activeBackendLabel: String = ""

    fun isEnabled(): Boolean = AiModelPrefs.getActive(context).let { it != GemmaVariant.NONE && AiModelPrefs.isInstalled(context, it) }
    fun activeTitle(): String = AiModelPrefs.getActive(context).title

    private fun buildLiteRt(path: String, useGpu: Boolean): Engine {
        val b: Backend = if (useGpu) Backend.GPU() else Backend.CPU()
        val eng = Engine(EngineConfig(modelPath = path, backend = b, maxNumTokens = if (AiModelPrefs.getActive(context) == GemmaVariant.GEMMA3_1B) 160 else 320, cacheDir = context.cacheDir.absolutePath))
        eng.initialize()
        return eng
    }

    private fun generateText(prompt: String): String {
        val eng = liteRtEngine ?: return ""
        return eng.createConversation().use { conv -> conv.sendMessage(prompt).toString().trim() }
    }

    fun prepareAsync(onError: ((String) -> Unit)? = null, onReady: (() -> Unit)? = null) {
        val variant = AiModelPrefs.getActive(context)
        if (variant == GemmaVariant.NONE || !AiModelPrefs.isInstalled(context, variant)) { onError?.invoke("Модель не выбрана или не скачана"); return }
        if (ready.get()) { onReady?.invoke(); return }
        if (loading.getAndSet(true)) return
        lastError = null
        val path = AiModelPrefs.modelFile(context, variant).absolutePath
        val prefGpu = AiModelPrefs.getBackend(context) != "CPU"
        executor.execute {
            try {
                if (!ready.get()) {
                    try { liteRtEngine = buildLiteRt(path, prefGpu); activeBackendLabel = if (prefGpu) "GPU" else "CPU" }
                    catch (_: Throwable) { liteRtEngine = buildLiteRt(path, !prefGpu); activeBackendLabel = if (!prefGpu) "GPU" else "CPU" }
                    ready.set(true)
                }
                loading.set(false)
                onReady?.invoke()
            } catch (t: Throwable) {
                val msg = "Ошибка загрузки ${variant.title}: ${t.javaClass.simpleName}: ${t.message} | cause=${t.cause?.message}"
                Log.e("GemmaInit", msg, t)
                lastError = msg; releaseInternal(); onError?.invoke(msg)
            }
        }
    }

    fun analyzeTranscriptAsync(transcript: String, onFraudDetected: (String, String) -> Unit) {
        if (!ready.get() || busy.get()) return
        val clean = transcript.trim(); if (clean.length < 35) return
        val h = clean.hashCode(); if (h == lastAnalyzedHash) return; lastAnalyzedHash = h
        busy.set(true)
        executor.execute {
            try {
                val prompt = "${AiPromptsStore.getCallPrompt(context)}\nПроверь звонок на обман. Если обман: FRAUD | причина | фраза-отсечка. Иначе: SAFE.\nФраза: \"${clean.take(350)}\""
                val resp = generateText(prompt)
                if (resp.uppercase().contains("FRAUD")) {
                    val parts = resp.split("|").map { it.trim() }
                    val reason = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "давление"
                    val reply = parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.let { "🗣️ Скажите: «$it»" } ?: AiTeleprompter.suggestReply(clean)
                    onFraudDetected("ИИ (${activeTitle()}): $reason", reply)
                }
            } catch (_: Throwable) {} finally { busy.set(false) }
        }
    }

    fun summarizeCallForCaregiversAsync(transcript: String, durationSec: Int, onSummaryReady: (String) -> Unit) {
        if (!isEnabled() || transcript.isBlank()) return
        prepareAsync { executor.execute { try {
            val resp = generateText("Кратко в 2 предложениях на русском для родных: кто звонил за $durationSec сек и чего хотел.\nТекст: \"${transcript.take(450)}\"")
            if (resp.length >= 15) onSummaryReady(resp)
        } catch (_: Throwable) {} } }
    }

    fun analyzeMessageTextAsync(messageText: String, onStatus: ((String) -> Unit)? = null, onResult: (String) -> Unit) {
        val clean = messageText.trim()
        if (clean.length < 5) { onResult("Введите или вставьте текст сообщения."); return }
        if (!isEnabled()) { onResult("⚠️ Модель не выбрана или не скачана в Настройках."); return }
        val t0 = System.currentTimeMillis()
        onStatus?.invoke("⏳ Загрузка ${activeTitle()} (${AiModelPrefs.getBackend(context)})...")
        prepareAsync(onError = { err -> onResult("❌ $err") }) {
            val loadSec = (System.currentTimeMillis() - t0) / 1000.0
            onStatus?.invoke(String.format(Locale.US, "🧠 Загружено за %.1f сек (%s). Анализирую...", loadSec, activeBackendLabel))
            executor.execute {
                try {
                    val tGen = System.currentTimeMillis()
                    val limit = if (AiModelPrefs.getActive(context) == GemmaVariant.GEMMA3_1B) 400 else 800
                    val prompt = "${AiPromptsStore.getSmsPrompt(context)}\nТекст: \"${clean.take(limit)}\""
                    val resp = generateText(prompt)
                    val genSec = (System.currentTimeMillis() - tGen) / 1000.0
                    onResult((resp.ifBlank { "Пустой ответ модели." }) + String.format(Locale.US, "\n\n⏱️ %s (%s): %.1f сек", activeTitle(), activeBackendLabel, genSec))
                } catch (t: Throwable) { onResult("❌ Ошибка: ${t.javaClass.simpleName}: ${t.message}") }
            }
        }
    }

    private fun releaseInternal() {
        ready.set(false); loading.set(false); busy.set(false); lastAnalyzedHash = 0
        try { liteRtEngine?.close() } catch (_: Throwable) {}; liteRtEngine = null
    }
    fun release() { executor.execute { releaseInternal() } }

    companion object {
        fun runOneShotSync(context: Context, prompt: String, maxTokens: Int = 180): String {
            val variant = AiModelPrefs.getActive(context)
            if (variant == GemmaVariant.NONE || !AiModelPrefs.isInstalled(context, variant)) return ""
            val path = AiModelPrefs.modelFile(context, variant).absolutePath
            val prefGpu = AiModelPrefs.getBackend(context) != "CPU"
            var eng: Engine? = null
            return try {
                eng = try {
                    Engine(EngineConfig(modelPath = path, backend = if (prefGpu) Backend.GPU() else Backend.CPU(), maxNumTokens = maxTokens, cacheDir = context.cacheDir.absolutePath)).apply { initialize() }
                } catch (_: Throwable) {
                    Engine(EngineConfig(modelPath = path, backend = if (!prefGpu) Backend.GPU() else Backend.CPU(), maxNumTokens = maxTokens, cacheDir = context.cacheDir.absolutePath)).apply { initialize() }
                }
                eng.createConversation().use { conv -> conv.sendMessage(prompt).toString().trim() }
            } catch (_: Throwable) {
                ""
            } finally {
                try { eng?.close() } catch (_: Throwable) {}
            }
        }
    }
}
