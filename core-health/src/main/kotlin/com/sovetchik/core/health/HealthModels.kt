package com.sovetchik.core.health

import kotlinx.serialization.Serializable

@Serializable
enum class HealthProfile {
    SENIOR, HYPERTENSION_HEART, DIABETES, PREGNANCY, WOMENS_HEALTH, NEURO_EPISODES, RESPIRATORY, ANXIETY_SLEEP
}

@Serializable
enum class Biomarker {
    BLOOD_PRESSURE, PULSE, GLUCOSE, CARBS_XE, INSULIN, SPO2, STEPS, WEIGHT, CYCLE_NOTE, EPISODE, MEDICATION
}

@Serializable
enum class MeasurementSource { LIVE, RETROSPECTIVE }

@Serializable
data class Measurement(
    val id: String,
    val biomarker: Biomarker,
    val value1: Double,
    val value2: Double? = null,
    val textValue: String = "",
    val recordedAtMs: Long,
    val source: MeasurementSource = MeasurementSource.LIVE,
    val isEvening: Boolean = false,
    val note: String = ""
)

@Serializable
data class UserThreshold(
    val biomarker: Biomarker,
    val minAllowed: Double? = null,
    val maxAllowed: Double? = null,
    val maxSecondary: Double? = null,
    val labelRu: String
)

@Serializable
data class MedicationItem(
    val id: String,
    val name: String,
    val dose: String = "",
    val timesOfDay: List<String> = emptyList(),
    val active: Boolean = true
)

@Serializable
data class IceCard(
    val fullName: String = "",
    val bloodType: String = "",
    val allergies: String = "",
    val conditions: String = "",
    val medications: String = ""
)
