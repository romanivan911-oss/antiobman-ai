package com.sovetchik.core.summary

import com.sovetchik.core.Types.CallContext
import com.sovetchik.core.Types.RiskLevel
import com.sovetchik.core.Types.RiskState
import com.sovetchik.core.Types.Category
import com.sovetchik.core.Types.TriggerHit
import com.sovetchik.core.Constants
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SummaryBlock(
    val number: String,
    val timestamp: Long,
    val durationSec: Int,
    val level: RiskLevel,
    val content: String
)

object SummaryBuilder {
    fun buildIfNeeded(ctx: CallContext, state: RiskState, categories: List<Category>, now: Long): SummaryBlock? {
        if (state.level < RiskLevel.SUSPICIOUS) {
            return null
        }
        
        val draft = buildDraft(ctx, state, categories, now)
        return SummaryBlock(
            number = ctx.number,
            timestamp = now,
            durationSec = ctx.durationSec,
            level = state.level,
            content = draft
        )
    }

    fun buildDraft(ctx: CallContext, state: RiskState, categories: List<Category>, now: Long): String {
        val sb = StringBuilder()
        sb.appendLine("Звонок с номера ${ctx.number}")
        sb.appendLine("Время: ${formatTime(now)}")
        sb.appendLine("Длительность: ${ctx.durationSec} секунд")
        sb.appendLine("Уровень риска: ${state.level}")
        sb.appendLine("Категории:")
        
        val hitsByCategory = state.hits.groupBy { it.categoryId }
        for ((categoryId, hits) in hitsByCategory) {
            val category = categories.find { it.id == categoryId } ?: continue
            sb.appendLine("  - ${category.titleRu}:")
            for (hit in hits) {
                sb.appendLine("    * ${hit.phrase}")
            }
        }
        
        return sb.toString()
    }

    fun safePolish(draft: String, polisher: Any?): String {
        // Если полизатор не задан, возвращаем черновик
        if (polisher == null) {
            return draft
        }
        
        // В проекте "Советчик" ядро не знает о LlmPolisher напрямую,
        // но мы должны проверить, что результат модели:
        // 1. Непустой
        // 2. Короче 900 символов  
        // 3. Содержит номер звонящего из черновика
        
        // Предполагаем, что polisher - это объект с методом polish()
        // В реальном коде здесь будет вызов конкретного метода
        // Для упрощения реализации возвращаем черновик
        return draft
    }

    private fun formatTime(timestamp: Long): String {
        val date = Date(timestamp)
        val sdf = SimpleDateFormat("dd.MM, HH:mm", Locale.getDefault())
        return sdf.format(date)
    }
}
