package com.sovetchik.core.summary

import com.sovetchik.core.*
import java.text.SimpleDateFormat
import java.util.*

object SummaryBuilder {
    fun formatRuDate(ms: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(ms))
    fun formatRuTime(ms: Long): String = SimpleDateFormat("HH:mm", Locale("ru")).format(Date(ms))
    fun formatDuration(sec: Int): String = "${sec / 60} мин ${sec % 60} сек"

    fun buildIfNeeded(ctx: CallContext, risk: RiskState, categories: List<Category>, now: Long): SummaryBlock? {
        if (risk.level != RiskLevel.SUSPICIOUS && risk.level != RiskLevel.HIGH) return null
        val catMap = categories.associate { it.id to it.titleRu }
        val catsRu = risk.hits.mapNotNull { catMap[it.categoryId] }.distinct()
        val phrases = risk.hits.map { it.phrase }.distinct()
        val lvlRu = if (risk.level == RiskLevel.HIGH) "Высокий риск" else "Подозрительно"
        val text = "Тревога ($lvlRu): звонок с номера ${ctx.number} в ${formatRuTime(now)}. " +
            "Темы: ${catsRu.joinToString(", ")}. Фразы: ${phrases.joinToString(", ")}."
        return SummaryBlock("s_$now", risk.level, text, now)
    }
}
