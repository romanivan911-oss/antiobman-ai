package com.sovetchik.core.health

import kotlin.test.*

class HealthCoreTest {
    private val th140 = UserThreshold(Biomarker.BLOOD_PRESSURE, maxAllowed = 140.0, maxSecondary = 90.0, labelRu = "140/90")
    private val meds = listOf(
        MedicationItem("1", "Амлодипин", "5 мг", isCritical = true),
        MedicationItem("2", "Бисопролол", "2.5 мг")
    )

    @Test
    fun allTenProfilesMatchSpecification() {
        assertEquals(10, HealthProfileCatalog.all.size)
        assertTrue(HealthProfileCatalog.byProfile(HealthProfile.WOMENS_HEALTH).silentByDefault)
        assertTrue(HealthProfileCatalog.byProfile(HealthProfile.ANXIETY_SLEEP).silentByDefault)
        assertFalse(HealthProfileCatalog.canSendAutoAlert(setOf(HealthProfile.WOMENS_HEALTH), CaregiverAlertType.NO_LOGS_N_DAYS))
        assertTrue(HealthProfileCatalog.canSendAutoAlert(setOf(HealthProfile.SENIOR), CaregiverAlertType.MISSED_CRITICAL_MED))
        assertTrue(HealthProfileCatalog.canSendAutoAlert(setOf(HealthProfile.DIABETES), CaregiverAlertType.GLUCOSE_BELOW_THRESHOLD_UNCONFIRMED))
    }

    @Test
    fun ambiguousMedicationBlocksCommitUntilClarified() {
        val cards = DraftCardBuilder.buildFromTranscript(
            "Утром забыл выпить ту белую таблетку, давление 150 на 95, напиши дочке что всё нормально",
            meds,
            th140
        )
        assertEquals(3, cards.size)
        val medCard = cards.filterIsInstance<DraftCard.MedicationCard>().single()
        assertTrue(medCard.needsClarification)
        assertEquals(MeasurementSource.RETROSPECTIVE, medCard.source)
        val msgCard = cards.filterIsInstance<DraftCard.CaregiverMessageCard>().single()
        assertNotNull(msgCard.contradictionWarning)
        assertFalse(DraftCardBuilder.canCommitAll(cards))
    }

    @Test
    fun summaryGuardRejectsInventedNumbersAndMedicalVerbs() {
        val facts = PeriodFacts(
            biomarkerLabelRu = "АД",
            thresholdLabelRu = "140/90",
            readingsTotal = 10,
            withinThresholdCount = 8,
            outOfThresholdCount = 2,
            outDates = listOf("10.12 20:15", "11.12 21:00"),
            outInEveningCount = 2,
            missedOrRetrospectiveMedCount = 1
        )
        val hallucinated = "За период проведено 10 замеров, выявлено 7 случаев повышения, рекомендую принять лекарство."
        val safe = SummaryGuard.sanitize(hallucinated, facts)
        assertEquals(facts.toTemplateText(), safe)
    }

    @Test
    fun seniorCheckInAndBatteryRulesWork() {
        val senior = setOf(HealthProfile.SENIOR)
        val quiet = setOf(HealthProfile.WOMENS_HEALTH)

        // 1. В 09:00 показывает утренний вопрос
        assertEquals(SeniorTriggerAction.SHOW_MORNING_PROMPT, SeniorCheckInPolicy.evaluateCheckIn(senior, SeniorMonitorState(), 1000L, 9, "2026-12-13"))
        // 2. Через 20 минут без ответа отправляет близким
        val prompted = SeniorMonitorState(morningPromptSentAtMs = 1000L)
        assertEquals(SeniorTriggerAction.ALERT_CAREGIVERS_MISSED_CHECKIN, SeniorCheckInPolicy.evaluateCheckIn(senior, prompted, 1000L + 20 * 60 * 1000L, 9, "2026-12-13"))
        // 3. Батарея 14% без зарядки -> тревога близким 1 раз за цикл
        assertEquals(SeniorTriggerAction.ALERT_CAREGIVERS_LOW_BATTERY, SeniorCheckInPolicy.evaluateBattery(senior, SeniorMonitorState(), 14, false))
        assertEquals(SeniorTriggerAction.NONE, SeniorCheckInPolicy.evaluateBattery(senior, SeniorMonitorState(lowBatteryAlertedInCycle = true), 12, false))
        // 4. Для профиля Женское здоровье — не срабатывает
        assertEquals(SeniorTriggerAction.NONE, SeniorCheckInPolicy.evaluateBattery(quiet, SeniorMonitorState(), 10, false))
    }

    @Test
    fun allergyCodeWordTriggersSosWithIceCard() {
        val ice = IceCard(
            fullName = "Иванова Мария Петровна",
            allergies = "Арахис, укусы ос",
            autoInjectorExpiry = "10.2027",
            bystanderInstructions = "Ввести эпинефрин в наружную поверхность бедра и вызвать 112",
            voiceCodeWord = "красный маяк"
        )
        val allergyProfile = setOf(HealthProfile.ALLERGY_ANAPHYLAXIS)
        val quietProfile = setOf(HealthProfile.ANXIETY_SLEEP)

        // Личное кодовое слово срабатывает для профиля аллергии
        assertTrue(AllergySosDetector.matchesCodeWord("Пожалуйста красный маяк скорее", allergyProfile, ice))
        // Не срабатывает для профиля Паника/сон (приватность по умолчанию)
        assertFalse(AllergySosDetector.matchesCodeWord("красный маяк", quietProfile, ice))

        val payload = AllergySosDetector.buildEmergencyPayload(ice, "красный маяк")
        assertTrue(payload.contains("Арахис, укусы ос"))
        assertTrue(payload.contains("эпинефрин"))
    }

    @Test
    fun morningEveningBpStatsAndPulseThresholdWork() {
        val list = listOf(
            Measurement("m1", Biomarker.BLOOD_PRESSURE, 130.0, 80.0, recordedAtMs = 1000L, isEvening = false),
            Measurement("m2", Biomarker.BLOOD_PRESSURE, 134.0, 84.0, recordedAtMs = 2000L, isEvening = false),
            Measurement("e1", Biomarker.BLOOD_PRESSURE, 150.0, 95.0, recordedAtMs = 3000L, isEvening = true)
        )
        val stats = HypertensionSplitCalculator.calculate(list, th140)
        assertEquals(2, stats.morningCount)
        assertEquals(132, stats.morningAvgSys)
        assertEquals(82, stats.morningAvgDia)
        assertEquals(1, stats.eveningCount)
        assertEquals(150, stats.eveningAvgSys)
        assertEquals(95, stats.eveningAvgDia)
        assertEquals(1, stats.outOfThresholdCount)
        assertTrue(stats.toDoctorSummaryLine().contains("утро: 132/82"))
        assertTrue(stats.toDoctorSummaryLine().contains("вечер: 150/95"))
        assertTrue(HypertensionSplitCalculator.isPulseOutOfRange(112))
        assertFalse(HypertensionSplitCalculator.isPulseOutOfRange(72))
    }
}
