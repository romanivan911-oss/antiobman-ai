package com.sovetchik.screen.settings

import android.content.Context

object AiPromptsStore {
    private const val PREFS = "sovetchik_ai_prompts"

    const val DEFAULT_SMS_PROMPT = "Разбери сообщение простыми словами в 3 пунктах: 1) Вердикт (🔴 МОШЕННИКИ / 🟡 ПОДОЗРИТЕЛЬНО / 🟢 БЕЗОПАСНО), 2) В чём уловка, 3) Что делать."
    const val DEFAULT_CALL_PROMPT = "Ты — ИИ-защитник пожилого человека от телефонных мошенников. Оцени реплику собеседника на скрытый обман, давление, запугивание или выманивание денег/кодов. Ответь строго: РИСК: НИЗКИЙ/СРЕДНИЙ/ВЫСОКИЙ и 1 короткое объяснение."
    const val DEFAULT_FALL_PROMPT = "Датчик зафиксировал падение или отсутствие активности пожилого человека. По звуку и распознанной речи сформулируй ОДНО короткое предложение на русском языке для родственников о состоянии человека (без воды)."
    const val DEFAULT_HEALTH_PROMPT = "Проанализируй дневник самоконтроля давления, пульса и приёма лекарств. КАТЕГОРИЧЕСКИ ЗАПРЕЩЕНО ставить диагнозы и назначать препараты. Пиши только сухие факты, временные паттерны (утро/вечер) и корреляции с симптомами. Выдай 3–4 пункта со знака •."

    fun getCallPrompt(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("call", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_CALL_PROMPT

    fun setCallPrompt(ctx: Context, v: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("call", v.trim()).apply()
    }

    fun getSmsPrompt(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("sms", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_SMS_PROMPT

    fun setSmsPrompt(ctx: Context, v: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("sms", v.trim()).apply()
    }

    fun getFallPrompt(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("fall", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_FALL_PROMPT

    fun setFallPrompt(ctx: Context, v: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("fall", v.trim()).apply()
    }

    fun getHealthPrompt(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("health", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_HEALTH_PROMPT

    fun setHealthPrompt(ctx: Context, v: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("health", v.trim()).apply()
    }
}
