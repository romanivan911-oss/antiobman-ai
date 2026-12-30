package com.sovetchik.core.score

import com.sovetchik.core.*

fun hasHardHit(hits: List<TriggerHit>): Boolean = hits.any { it.kind == TriggerKind.HARD }

fun levelFromScore(score: Int): RiskLevel = when {
    score < 20 -> RiskLevel.CALM
    score < 40 -> RiskLevel.ATTENTION
    score < 70 -> RiskLevel.SUSPICIOUS
    else -> RiskLevel.HIGH
}

fun headlineFor(level: RiskLevel, hits: List<TriggerHit>): String = when (level) {
    RiskLevel.CALM -> "Слушаю разговор"
    RiskLevel.ATTENTION -> "Незнакомый номер — будьте внимательны"
    RiskLevel.SUSPICIOUS -> "Подозрительный разговор"
    RiskLevel.HIGH -> "ОСТОРОЖНО! Похоже на мошенников!"
}

fun adviceFor(level: RiskLevel, hits: List<TriggerHit>): String = when (level) {
    RiskLevel.CALM -> "Опасных фраз не обнаружено."
    RiskLevel.ATTENTION -> "Не спешите. Не сообщайте личные данные незнакомцам."
    RiskLevel.SUSPICIOUS -> "Никому не переводите деньги и не диктуйте данные карты."
    RiskLevel.HIGH -> "Положите трубку! Не называйте коды из СМС и не переводите деньги."
}

fun evaluateState(ctx: CallContext, hits: List<TriggerHit>, categories: List<Category>): RiskState {
    val weightMap = categories.associate { it.id to it.weight }
    var score = 0
    if (!ctx.isContact) {
        score += 20
        for (h in hits) score += weightMap[h.categoryId] ?: 30
    } else {
        for (h in hits.filter { it.kind == TriggerKind.HARD }) score += weightMap[h.categoryId] ?: 100
    }
    if (ctx.isBlacklisted) score += 50

    val hitCats = hits.map { it.categoryId }.toSet()
    val isolationCombo = !ctx.isContact && "isolation" in hitCats && hitCats.any { it != "isolation" }
    val pressureTargets = setOf("bank", "money", "credit", "hard_codes")
    val pressureCombo = !ctx.isContact && ctx.durationSec >= 180 && ("urgency" in hitCats) && hitCats.any { it in pressureTargets }

    if (hasHardHit(hits) || isolationCombo || pressureCombo || score >= 100) score = 100
    val level = levelFromScore(score)
    return RiskState(level, score, hits, headlineFor(level, hits), adviceFor(level, hits))
}
