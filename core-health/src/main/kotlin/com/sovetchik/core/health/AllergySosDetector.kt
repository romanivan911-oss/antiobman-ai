package com.sovetchik.core.health

object AllergySosDetector {
    private val defaultTriggers = listOf("оберег тревога", "помогите аллергия", "срочно автоинжектор", "анафилаксия")

    private fun norm(s: String): String =
        s.lowercase().replace('ё', 'е').replace(Regex("[^a-zа-я0-9 ]"), " ").replace(Regex(" +"), " ").trim()

    fun matchesCodeWord(transcript: String, activeProfiles: Set<HealthProfile>, iceCard: IceCard): Boolean {
        if (!HealthProfileCatalog.canSendAutoAlert(activeProfiles, CaregiverAlertType.ALLERGY_SOS_WITH_ICE)) {
            return false
        }
        val cleanText = norm(transcript)
        if (cleanText.isBlank()) return false
        val custom = norm(iceCard.voiceCodeWord)
        val candidates = buildList {
            if (custom.length >= 4) add(custom)
            addAll(defaultTriggers)
        }
        return candidates.any { trigger -> trigger in cleanText }
    }

    fun buildEmergencyPayload(iceCard: IceCard, triggerPhrase: String = ""): String {
        val parts = mutableListOf("🆘 ТРЕВОГА (АЛЛЕРГИЯ / РИСК АНАФИЛАКСИИ)!")
        if (triggerPhrase.isNotBlank()) parts.add("Кодовая фраза: «$triggerPhrase».")
        if (iceCard.fullName.isNotBlank()) parts.add("Пациент: ${iceCard.fullName}.")
        if (iceCard.allergies.isNotBlank()) parts.add("АЛЛЕРГЕНЫ: ${iceCard.allergies}.")
        if (iceCard.autoInjectorExpiry.isNotBlank()) parts.add("Автоинжектор (срок): ${iceCard.autoInjectorExpiry}.")
        if (iceCard.bystanderInstructions.isNotBlank()) {
            parts.add("ИНСТРУКЦИЯ ДЛЯ ОКРУЖАЮЩИХ: ${iceCard.bystanderInstructions}.")
        } else {
            parts.add("ИНСТРУКЦИЯ ДЛЯ ОКРУЖАЮЩИХ: вызвать 112, проверить наличие автоинжектора в сумке/кармане, уложить с приподнятыми ногами.")
        }
        return parts.joinToString(" ")
    }
}
