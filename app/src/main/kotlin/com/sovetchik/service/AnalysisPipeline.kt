package com.sovetchik.service

import android.content.Context

import com.sovetchik.core.*
import com.sovetchik.core.Constants.SUMMARY_DEDUPE_MS
import com.sovetchik.core.policy.match
import com.sovetchik.core.policy.mergeHits
import com.sovetchik.core.policy.tokens
import com.sovetchik.core.score.evaluateState
import com.sovetchik.core.store.StorePort
import com.sovetchik.core.store.appendSession
import com.sovetchik.core.summary.SummaryBuilder
import com.sovetchik.platform.*
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

class AnalysisPipeline(
    private val store: StorePort,
    private val audioCapture: AudioCapture,
    private val primaryAsr: AsrPort,
    private val fallbackAsr: AsrPort? = null,
    private val overlay: OverlayController,
    private val netClient: NetClient,
    private val enableSpeakerFn: () -> Boolean = { true },
    private val disableSpeakerFn: () -> Unit = {},
    private val answerCallFn: () -> Boolean = { true },
    private val onSpeakerHint: (Boolean) -> Unit = {},
    private val onHighAlertUi: (RiskState, Boolean) -> Unit = { _, _ -> },
    private val onPushAlert: (SummaryBlock, List<Caregiver>) -> List<String> = { _, _ -> emptyList() },
    private val gemmaAnalyzer: GemmaAnalyzer? = null,
    private val appContext: Context? = null,
    private val onLiveTranscript: (String) -> Unit = {}
) {
    private var activeSessionId: String? = null
    private var activeAsr: AsrPort? = null
    private var lastTickAt = 0L
    @Volatile private var partialTranscript = ""
    private val fullTranscriptBuilder = StringBuilder()
    @Volatile private var latestTeleprompterReply = ""
    private val recentUtterances = CopyOnWriteArrayList<Pair<Long, String>>()
    private val sessionActions = CopyOnWriteArrayList<String>()
    private var hits: List<TriggerHit> = emptyList()
    private var currentRisk: RiskState = RiskState(RiskLevel.CALM, 0, emptyList(), "Слушаю разговор", "Будьте осторожны")
    private val sentSummaries = mutableMapOf<String, Long>()
    @Volatile private var running = false
    private var tickerThread: Thread? = null
    private val deepfakeDetector = DeepfakeVoiceDetector()

    fun startSession(ctx: CallContext, now: Long = System.currentTimeMillis()): Boolean {
        val speakerOk = enableSpeakerFn()
        onSpeakerHint(!speakerOk)
        answerCallFn()
        activeSessionId = UUID.randomUUID().toString()
        hits = emptyList()
        deepfakeDetector.reset()
        sessionActions.clear()
        partialTranscript = ""
        fullTranscriptBuilder.clear()
        latestTeleprompterReply = ""
        recentUtterances.clear()
        currentRisk = evaluateState(ctx, emptyList(), store.getCategories())
        store.saveCallContext(ctx)
        store.saveRiskState(currentRisk)

        val cb: (String) -> Unit = { text ->
            onTranscriptChunk(text, System.currentTimeMillis())
        }

        activeAsr = when {
            primaryAsr.start(cb) -> primaryAsr
            fallbackAsr?.start(cb) == true -> fallbackAsr
            else -> null
        }
        audioCapture.start()
        gemmaAnalyzer?.prepareAsync()

        overlay.listeningStarted = true
        overlay.showCollapsed(
            if (speakerOk) "🟢 Оберег: слушаю разговор"
            else "🟡 Включите «Динамик» на экране звонка!"
        )

        running = true
        tickerThread = Thread {
            while (running) {
                try {
                    Thread.sleep(Constants.TICK_MS)
                    if (running) onTick(System.currentTimeMillis())
                } catch (_: InterruptedException) {
                    break
                } catch (_: Throwable) {}
            }
        }.apply { isDaemon = true; start() }

        return true
    }

    fun onTranscriptChunk(text: String, now: Long = System.currentTimeMillis()) {
        partialTranscript = text
        if (text.isNotBlank()) fullTranscriptBuilder.append(text).append(' ')
        recentUtterances.add(now to text)
        recentUtterances.removeAll { now - it.first > 15_000L }
        if (text.isNotBlank()) onLiveTranscript(text)
        if (currentRisk.level != RiskLevel.HIGH) {
            val shortText = if (text.length > 45) "..." + text.takeLast(45) else text
            overlay.showCollapsed("🟢 Слышу: $shortText")
        }
        lastTickAt = 0L
        onTick(now)
    }

    fun onTick(now: Long = System.currentTimeMillis()) {
        val ctx = store.getCallContext() ?: return
        if (now - lastTickAt < Constants.TICK_MS && lastTickAt != 0L) return
        lastTickAt = now

        val pcm = audioCapture.takeWindow(1)
        if (pcm.isNotEmpty()) {
            activeAsr?.feed(pcm)
            val dfWarning = deepfakeDetector.feedPcm16(pcm)
            if (dfWarning != null) {
                if ("Подозрение на дипфейк (синтетическая речь)" !in sessionActions) {
                    sessionActions.add("Подозрение на дипфейк (синтетическая речь)")
                }
                overlay.showRedCard(dfWarning)
            }
        }

        val combined = recentUtterances.filter { now - it.first <= 15_000L }.joinToString(" ") { it.second }
        if (appContext != null && combined.isNotBlank()) {
            FamilySecretGuard.checkTranscript(appContext, combined, store.getCaregivers())
        }
        val words = tokens(combined.ifBlank { partialTranscript })
        val cats = store.getCategories()
        val freshHits = match(cats, words, now)
        val merged = mergeHits(hits, freshHits)
        val updatedCtx = ctx.copy(durationSec = ((now - ctx.startedAt) / 1000L).toInt().coerceAtLeast(ctx.durationSec))
        store.saveCallContext(updatedCtx)

        val newRisk = evaluateState(updatedCtx, merged, cats)
        val oldRisk = currentRisk
        hits = merged
        currentRisk = newRisk
        store.saveTriggerHits(merged)
        store.saveRiskState(newRisk)

        if (newRisk.level != oldRisk.level || newRisk.hits.size != oldRisk.hits.size) {
            onStateChanged(oldRisk, newRisk, updatedCtx, now)
        }

        if (newRisk.level != RiskLevel.HIGH && combined.length >= 35) {
            gemmaAnalyzer?.analyzeTranscriptAsync(combined) { aiReason, suggestedReply ->
                if (!running || currentRisk.level == RiskLevel.HIGH) return@analyzeTranscriptAsync
                val tNow = System.currentTimeMillis()
                latestTeleprompterReply = suggestedReply
                val aiHit = TriggerHit("ai_gemma:fraud", "ai_gemma", aiReason, TriggerKind.HARD, tNow)
                val nextHits = mergeHits(hits, listOf(aiHit))
                val nextRisk = RiskState(
                    level = RiskLevel.HIGH,
                    score = 100,
                    hits = nextHits,
                    headlineRu = "🔴 ОПАСНО: ИИ распознал обман",
                    adviceRu = suggestedReply
                )
                hits = nextHits
                currentRisk = nextRisk
                store.saveTriggerHits(nextHits)
                store.saveRiskState(nextRisk)
                onLevelHigh(nextRisk, updatedCtx, tNow)
            }
        }
    }

    fun onStateChanged(old: RiskState, new: RiskState, ctx: CallContext, now: Long) {
        if (new.level == RiskLevel.HIGH) {
            onLevelHigh(new, ctx, now)
        } else if (new.level == RiskLevel.SUSPICIOUS) {
            overlay.showCollapsed("🟠 Подозрительно: ${new.adviceRu}")
            maybeSendSummary(ctx, new, now)
        }
    }

    fun onLevelHigh(state: RiskState, ctx: CallContext, now: Long) {
        val word = state.hits.lastOrNull()?.phrase ?: "опасная просьба"
        val replyHint = latestTeleprompterReply.ifBlank { AiTeleprompter.suggestReply(word) }
        overlay.showRedCard("🔴 ОСТОРОЖНО! Услышано: «$word».\n$replyHint")
        val delivered = maybeSendSummary(ctx, state, now)
        onHighAlertUi(state, delivered)
    }

    private fun maybeSendSummary(ctx: CallContext, state: RiskState, now: Long): Boolean {
        val sid = activeSessionId ?: return false
        val key = "$sid:${state.level.name}"
        val prev = sentSummaries[key]
        if (prev != null && now - prev < SUMMARY_DEDUPE_MS) return true
        val block = SummaryBuilder.buildIfNeeded(ctx, state, store.getCategories(), now) ?: return false
        sentSummaries[key] = now
        val cgs = store.getCaregivers()
        val pushActions = onPushAlert(block, cgs)
        pushActions.forEach { if (it !in sessionActions) sessionActions.add(it) }
        if (netClient.postSummaryAlert(block, cgs)) {
            val tgAct = "Отправлено в Telegram"
            if (tgAct !in sessionActions) sessionActions.add(tgAct)
        }
        return true
    }

    fun stopSession(now: Long = System.currentTimeMillis()) {
        running = false
        tickerThread?.interrupt()
        tickerThread = null
        activeAsr?.stop()
        activeAsr = null
        audioCapture.stop()
        val capturedTranscript = fullTranscriptBuilder.toString().trim()
        val ctxForSummary = store.getCallContext()
        val sidForSummary = activeSessionId
        val wasRiskyCall = currentRisk.level == RiskLevel.HIGH || currentRisk.level == RiskLevel.SUSPICIOUS
        if (wasRiskyCall && capturedTranscript.length >= 25 && gemmaAnalyzer != null && gemmaAnalyzer.isEnabled() && ctxForSummary != null && sidForSummary != null) {
            val durSec = ((now - ctxForSummary.startedAt) / 1000L).toInt().coerceAtLeast(1)
            val cgs = store.getCaregivers()
            gemmaAnalyzer.summarizeCallForCaregiversAsync(capturedTranscript, durSec) { plainSummary ->
                val reportBlock = SummaryBlock(
                    sessionId = "ai_sum_$sidForSummary",
                    level = currentRisk.level,
                    text = "🧠 ИИ-сводка звонка (${ctxForSummary.number}): $plainSummary",
                    createdAt = System.currentTimeMillis()
                )
                onPushAlert(reportBlock, cgs)
                gemmaAnalyzer.release()
            }
        } else {
            gemmaAnalyzer?.release()
        }
        audioCapture.clearBuffer()
        disableSpeakerFn()
        overlay.hide()
        overlay.listeningStarted = false

        val ctx = store.getCallContext()
        val sid = activeSessionId
        if (ctx != null && sid != null) {
            val dur = ((now - ctx.startedAt) / 1000L).toInt().coerceAtLeast(ctx.durationSec)
            val rec = SessionRecord(
                id = sid,
                number = ctx.number,
                startedAt = ctx.startedAt,
                durationSec = dur,
                level = currentRisk.level,
                categoryIds = hits.map { it.categoryId }.distinct(),
                phrases = hits.map { it.phrase }.distinct(),
                actions = sessionActions.toList()
            )
            store.saveAppState(appendSession(store.getAppState(), rec))
        }
        activeSessionId = null
        partialTranscript = ""
        fullTranscriptBuilder.clear()
        latestTeleprompterReply = ""
        recentUtterances.clear()
        sessionActions.clear()
        hits = emptyList()
        deepfakeDetector.reset()
    }
}
