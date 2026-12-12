package com.sovetchik.core.health

sealed class DraftCard {
    data class MeasurementCard(
        val biomarker: Biomarker,
        val value1: Double,
        val value2: Double? = null,
        val source: MeasurementSource = MeasurementSource.LIVE,
        val thresholdWarning: String? = null,
        val confirmed: Boolean = false
    ) : DraftCard()

    data class MedicationCard(
        val rawMention: String,
        val resolvedMedication: MedicationItem? = null,
        val candidates: List<MedicationItem> = emptyList(),
        val missed: Boolean = false,
        val source: MeasurementSource = MeasurementSource.LIVE,
        val confirmed: Boolean = false
    ) : DraftCard() {
        val needsClarification: Boolean get() = resolvedMedication == null
    }

    data class CaregiverMessageCard(
        val recipientHint: String,
        val messageText: String,
        val contradictionWarning: String? = null,
        val includeMeasurements: Boolean = false,
        val confirmed: Boolean = false
    ) : DraftCard()
}

object DraftCardBuilder {
    fun buildFromTranscript(
        transcript: String,
        medications: List<MedicationItem>,
        bpThreshold: UserThreshold?
    ): List<DraftCard> {
        val low = transcript.lowercase()
        val cards = mutableListOf<DraftCard>()
        val isRetro = listOf("утром забыл", "вчера", "утром не выпил", "забыл выпить").any { it in low }
        val src = if (isRetro) MeasurementSource.RETROSPECTIVE else MeasurementSource.LIVE

        // 1. Карточка лекарства
        val medKeywords = listOf("таблетк", "лекарств", "препарат", "капсул", "выпил", "выпить")
        if (medKeywords.any { it in low }) {
            val activeMeds = medications.filter { it.active }
            val matched = activeMeds.firstOrNull { it.name.lowercase() in low }
            cards.add(
                DraftCard.MedicationCard(
                    rawMention = transcript,
                    resolvedMedication = matched,
                    candidates = if (matched == null) activeMeds else listOf(matched),
                    missed = listOf("забыл", "пропустил", "не выпил").any { it in low },
                    source = src
                )
            )
        }

        // 2. Карточка давления (ищем пару чисел вроде 150 на 95 или 150/95)
        var bpCheck: ThresholdCheckResult? = null
        val bpMatch = Regex("([0-9]{2,3})[ /]+(?:на[ /]+)?([0-9]{2,3})").find(low)
        if (bpMatch != null) {
            val sys = bpMatch.groupValues[1].toDoubleOrNull()
            val dia = bpMatch.groupValues[2].toDoubleOrNull()
            if (sys != null && dia != null && sys in 60.0..260.0 && dia in 30.0..180.0) {
                val m = Measurement("draft", Biomarker.BLOOD_PRESSURE, sys, dia, recordedAtMs = 0L, source = src)
                val check = RuleEngine.check(m, bpThreshold)
                bpCheck = check
                cards.add(
                    DraftCard.MeasurementCard(
                        biomarker = Biomarker.BLOOD_PRESSURE,
                        value1 = sys,
                        value2 = dia,
                        source = src,
                        thresholdWarning = if (check.exceeded) check.messageRu else null
                    )
                )
            }
        }

        // 3. Карточка сообщения близким
        val msgTriggers = listOf("напиши", "сообщи", "отправь", "скажи дочк", "скажи сын")
        if (msgTriggers.any { it in low }) {
            val msgPart = transcript.substringAfter("что", transcript).trim().trimEnd('.')
            val contradiction = if (RuleEngine.messageContradictsMeasurement(msgPart, bpCheck)) {
                "Внимание: показатели выше вашего порога (${bpThreshold?.labelRu ?: ""}). Уточните текст перед отправкой."
            } else null
            cards.add(
                DraftCard.CaregiverMessageCard(
                    recipientHint = "Близким",
                    messageText = msgPart,
                    contradictionWarning = contradiction
                )
            )
        }
        return cards
    }

    fun canCommitAll(cards: List<DraftCard>): Boolean {
        if (cards.isEmpty()) return false
        return cards.all { card ->
            when (card) {
                is DraftCard.MeasurementCard -> card.confirmed
                is DraftCard.MedicationCard -> card.confirmed && !card.needsClarification
                is DraftCard.CaregiverMessageCard -> card.confirmed
            }
        }
    }
}
