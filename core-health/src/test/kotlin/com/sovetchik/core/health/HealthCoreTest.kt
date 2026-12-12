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
}
