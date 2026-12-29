package com.sovetchik.platform

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.sovetchik.core.Caregiver
import com.sovetchik.core.Constants.SOS_ATTEMPT_TIMEOUT_MS
import com.sovetchik.core.SummaryBlock
import com.sovetchik.core.policy.activePhoneCaregivers
import com.sovetchik.core.policy.sosCallPlan
import com.sovetchik.service.AnalysisService
import com.sovetchik.service.PipelineState
import java.util.concurrent.atomic.AtomicBoolean

object SosCaller {
    private val inProgress = AtomicBoolean(false)

    fun startSosSequence(
        context: Context,
        caregivers: List<Caregiver>,
        sosBlock: SummaryBlock,
        onFinished: (String, List<String>) -> Unit
    ) {
        val enabled = activePhoneCaregivers(caregivers)
        if (enabled.isEmpty() || !inProgress.compareAndSet(false, true)) return
        Thread {
            val actions = mutableListOf<String>()
            val overlay = OverlayController(context)
            try {
                if (PipelineState.isRunning) { AnalysisService.stop(context); Thread.sleep(400L) }
                if (HangupController.hangUp(context)) { actions.add("Активный вызов сброшен"); Thread.sleep(900L) }
                var answeredBy: Caregiver? = null
                for ((idx, cgIdx) in sosCallPlan(caregivers).withIndex()) {
                    val cg = enabled.getOrNull(cgIdx) ?: continue
                    val phone = cg.chatId.trim()
                    overlay.showInfoBanner("Звоним близкому: ${cg.name}", "#1565C0", SOS_ATTEMPT_TIMEOUT_MS + 2000L, 21f)
                    actions.add("Попытка ${idx + 1}: вызов ${cg.name} ($phone)")
                    val t0 = System.currentTimeMillis()
                    placeCall(context, phone)
                    waitEnd(context, SOS_ATTEMPT_TIMEOUT_MS)
                    if (wasAnswered(context, t0)) { answeredBy = cg; actions.add("Разговор состоялся: ${cg.name}"); break }
                    HangupController.hangUp(context); Thread.sleep(800L)
                }
                if (answeredBy != null) {
                    val second = enabled.firstOrNull { it.id != answeredBy.id }
                    if (second != null) overlay.showInfoBanner("Позвонить ${second.name}", "#2E7D32", 20_000L, 21f) else overlay.hide()
                    onFinished("Дозвонились до близкого: ${answeredBy.name}.", actions)
                } else {
                    overlay.hide()
                    val push = AlertNotifier.showHighAlertPush(context, sosBlock, caregivers)
                    actions.addAll(push)
                    onFinished(sosBlock.text + "\n\nНикто не ответил — отправлены пуш и СМС.\n" + push.joinToString("\n"), actions)
                }
            } catch (_: Throwable) {
                overlay.hide()
                val push = AlertNotifier.showHighAlertPush(context, sosBlock, caregivers)
                onFinished(sosBlock.text + "\n\n" + push.joinToString("\n"), actions + push)
            } finally { inProgress.set(false) }
        }.apply { isDaemon = true; start() }
    }

    private fun placeCall(ctx: Context, phone: String) {
        val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val act = if (ok) Intent.ACTION_CALL else Intent.ACTION_DIAL
        runCatching { ctx.startActivity(Intent(act, Uri.parse("tel:$phone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    @Suppress("DEPRECATION")
    private fun waitEnd(ctx: Context, timeoutMs: Long) {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val end = System.currentTimeMillis() + timeoutMs
        var offhook = false
        while (System.currentTimeMillis() < end) {
            Thread.sleep(500L)
            val st = runCatching { tm?.callState ?: TelephonyManager.CALL_STATE_IDLE }.getOrDefault(TelephonyManager.CALL_STATE_IDLE)
            if (st == TelephonyManager.CALL_STATE_OFFHOOK) offhook = true
            else if (offhook && st == TelephonyManager.CALL_STATE_IDLE) { Thread.sleep(700L); return }
        }
    }

    private fun wasAnswered(ctx: Context, sinceMs: Long): Boolean {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return false
        return runCatching {
            val p = arrayOf(CallLog.Calls.TYPE, CallLog.Calls.DURATION)
            ctx.contentResolver.query(CallLog.Calls.CONTENT_URI, p, "${CallLog.Calls.DATE} >= ?", arrayOf((sinceMs - 2000L).toString()), "${CallLog.Calls.DATE} DESC")?.use { c ->
                while (c.moveToNext()) if (c.getInt(0) == CallLog.Calls.OUTGOING_TYPE && c.getLong(1) > 0L) return@runCatching true
                false
            } ?: false
        }.getOrDefault(false)
    }
}
