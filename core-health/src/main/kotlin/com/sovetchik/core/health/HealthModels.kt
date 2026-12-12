package com.sovetchik.core.health

import kotlinx.serialization.Serializable

@Serializable
enum class HealthProfile {
    SENIOR,
    WOMENS_HEALTH,
    PREGNANCY,
    HYPERTENSION_HEART,
    DIABETES,
    NEURO_EPISODES,
    RESPIRATORY,
    ALLERGY_ANAPHYLAXIS,
    POST_OP_REHAB,
    ANXIETY_SLEEP
}

@Serializable
enum class Biomarker {
    BLOOD_PRESSURE,
    PULSE,
    GLUCOSE,
    CARBS_XE,
    INSULIN,
    SPO2,
    STEPS,
    WEIGHT,
    TEMPERATURE,
    INHALER_PUFF,
    FETAL_MOVEMENT,
    EDEMA_FLAG,
    CYCLE_NOTE,
    EPISODE,
    BREATHING_PRACTICE,
    MEDICATION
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
    val isCritical: Boolean = false,
    val active: Boolean = true
)

@Serializable
data class IceCard(
    val fullName: String = "",
    val bloodType: String = "",
    val allergies: String = "",
    val lastReactionDate: String = "",
    val autoInjectorExpiry: String = "",
    val bystanderInstructions: String = "",
    val voiceCodeWord: String = "оберег тревога",
    val conditions: String = "",
    val medications: String = ""
)
