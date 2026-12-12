package com.sovetchik.core.health

enum class CaregiverAlertType {
    SOS_ONLY,
    MISSED_MORNING_CHECKIN,
    MISSED_CRITICAL_MED,
    LOW_BATTERY_15,
    FALL_NO_RESPONSE,
    NO_LOGS_N_DAYS,
    BP_ABOVE_THRESHOLD_UNCONFIRMED,
    PULSE_OUT_OF_THRESHOLD,
    GLUCOSE_BELOW_THRESHOLD_UNCONFIRMED,
    INHALER_OVER_DAILY_LIMIT,
    TEMP_ABOVE_THRESHOLD_N_HOURS,
    ALLERGY_SOS_WITH_ICE
}

data class HealthProfileSpec(
    val profile: HealthProfile,
    val titleRu: String,
    val trackedBiomarkers: List<Biomarker>,
    val trackedSummaryRu: String,
    val remindersRu: List<String>,
    val defaultCaregiverAlerts: Set<CaregiverAlertType>,
    val caregiverAlertsSummaryRu: String,
    val silentByDefault: Boolean
)

object HealthProfileCatalog {
    val all: List<HealthProfileSpec> = listOf(
        HealthProfileSpec(
            profile = HealthProfile.SENIOR,
            titleRu = "60+, одинокое проживание",
            trackedBiomarkers = listOf(Biomarker.BLOOD_PRESSURE, Biomarker.PULSE, Biomarker.MEDICATION),
            trackedSummaryRu = "АД, пульс, самочувствие, приём лекарств, ответ на утренний вопрос",
            remindersRu = listOf("Измерить АД утром и вечером", "Принять лекарство", "Утренний чек-ин", "Зарядить телефон"),
            defaultCaregiverAlerts = setOf(
                CaregiverAlertType.MISSED_MORNING_CHECKIN,
                CaregiverAlertType.MISSED_CRITICAL_MED,
                CaregiverAlertType.LOW_BATTERY_15,
                CaregiverAlertType.FALL_NO_RESPONSE,
                CaregiverAlertType.SOS_ONLY
            ),
            caregiverAlertsSummaryRu = "Не ответил на утренний вопрос 20 минут; пропущено критическое лекарство; заряд ниже 15%; нажал SOS; телефон резко упал, ответа нет",
            silentByDefault = false
        ),
        HealthProfileSpec(
            profile = HealthProfile.WOMENS_HEALTH,
            titleRu = "Женское здоровье, цикл",
            trackedBiomarkers = listOf(Biomarker.CYCLE_NOTE, Biomarker.MEDICATION),
            trackedSummaryRu = "День цикла, симптомы, энергия, боль, сон, настроение",
            remindersRu = listOf("Отметить начало цикла", "Плановое обследование (по вашей дате)", "Приём препаратов"),
            defaultCaregiverAlerts = emptySet(),
            caregiverAlertsSummaryRu = "Ничего по умолчанию. Можно включить только SOS",
            silentByDefault = true
        ),
        HealthProfileSpec(
            profile = HealthProfile.PREGNANCY,
            titleRu = "Беременность",
            trackedBiomarkers = listOf(Biomarker.BLOOD_PRESSURE, Biomarker.WEIGHT, Biomarker.EDEMA_FLAG, Biomarker.FETAL_MOVEMENT, Biomarker.MEDICATION),
            trackedSummaryRu = "Неделя, АД, вес, отёки (да/нет), счётчик шевелений, витамины, визиты, обменная карта",
            remindersRu = listOf("Измерить АД", "Принять витамины", "Отметить шевеления", "Приём у врача", "Сдать анализы"),
            defaultCaregiverAlerts = setOf(
                CaregiverAlertType.NO_LOGS_N_DAYS,
                CaregiverAlertType.BP_ABOVE_THRESHOLD_UNCONFIRMED,
                CaregiverAlertType.SOS_ONLY
            ),
            caregiverAlertsSummaryRu = "Нет отметок N дней; АД выше вашего порога — предложили связаться с врачом; SOS",
            silentByDefault = false
        ),
        HealthProfileSpec(
            profile = HealthProfile.HYPERTENSION_HEART,
            titleRu = "Гипертония, ССС",
            trackedBiomarkers = listOf(Biomarker.BLOOD_PRESSURE, Biomarker.PULSE, Biomarker.MEDICATION),
            trackedSummaryRu = "АД утро и вечер раздельно, пульс, лекарства, самочувствие",
            remindersRu = listOf("Измерить дважды в день", "Принять таблетку", "Собрать дневник перед приёмом врача"),
            defaultCaregiverAlerts = setOf(
                CaregiverAlertType.BP_ABOVE_THRESHOLD_UNCONFIRMED,
                CaregiverAlertType.PULSE_OUT_OF_THRESHOLD,
                CaregiverAlertType.NO_LOGS_N_DAYS
            ),
            caregiverAlertsSummaryRu = "АД выше порога, человек не подтвердил, что связался с врачом; пульс в покое выше или ниже порога; нет записей N дней",
            silentByDefault = false
        ),
        HealthProfileSpec(
            profile = HealthProfile.DIABETES,
            titleRu = "Диабет 1 и 2 типа",
            trackedBiomarkers = listOf(Biomarker.GLUCOSE, Biomarker.CARBS_XE, Biomarker.INSULIN, Biomarker.MEDICATION),
            trackedSummaryRu = "Глюкоза, ХЕ, доза инсулина или таблетки, время приёма",
            remindersRu = listOf("Измерить сахар", "Принять препарат", "Записать ХЕ", "Повторить измерение через N минут при низком значении"),
            defaultCaregiverAlerts = setOf(
                CaregiverAlertType.GLUCOSE_BELOW_THRESHOLD_UNCONFIRMED,
                CaregiverAlertType.MISSED_CRITICAL_MED,
                CaregiverAlertType.SOS_ONLY
            ),
            caregiverAlertsSummaryRu = "Сахар ниже порога, человек не подтвердил действие; пропущен препарат; SOS",
            silentByDefault = false
        ),
        HealthProfileSpec(
            profile = HealthProfile.NEURO_EPISODES,
            titleRu = "Неврология: эпилепсия, постинсульт, Паркинсон",
            trackedBiomarkers = listOf(Biomarker.EPISODE, Biomarker.MEDICATION),
            trackedSummaryRu = "Журнал приступов вручную (когда, сколько, что было), приём препаратов, сон, падения",
            remindersRu = listOf("Принять противосудорожное", "Отметить приступ", "Визит к врачу", "Проверка запаса препарата"),
            defaultCaregiverAlerts = setOf(
                CaregiverAlertType.MISSED_CRITICAL_MED,
                CaregiverAlertType.FALL_NO_RESPONSE,
                CaregiverAlertType.SOS_ONLY
            ),
            caregiverAlertsSummaryRu = "Пропущен препарат; нажал SOS; телефон резко упал, ответа нет N минут",
            silentByDefault = false
        ),
        HealthProfileSpec(
            profile = HealthProfile.RESPIRATORY,
            titleRu = "Респираторные: астма, ХОБЛ",
            trackedBiomarkers = listOf(Biomarker.INHALER_PUFF, Biomarker.SPO2, Biomarker.MEDICATION),
            trackedSummaryRu = "Нажатия ингалятора (счётчик), сатурация из Health Connect, кашель и одышка по шкале 1–10, базовый препарат",
            remindersRu = listOf("Базовая терапия", "Плановый приём", "Срок годности ингалятора"),
            defaultCaregiverAlerts = setOf(
                CaregiverAlertType.INHALER_OVER_DAILY_LIMIT,
                CaregiverAlertType.MISSED_CRITICAL_MED,
                CaregiverAlertType.SOS_ONLY
            ),
            caregiverAlertsSummaryRu = "Ингалятор чаще N раз за сутки; пропущена базовая терапия; SOS",
            silentByDefault = false
        ),
        HealthProfileSpec(
            profile = HealthProfile.ALLERGY_ANAPHYLAXIS,
            titleRu = "Аллергии, риск анафилаксии",
            trackedBiomarkers = listOf(Biomarker.MEDICATION),
            trackedSummaryRu = "Перечень аллергенов, дата последней реакции, наличие автоинжектора и его срок годности, карта ICE",
            remindersRu = listOf("Проверить срок автоинжектора", "Обновить карту ICE", "Приём антигистаминного"),
            defaultCaregiverAlerts = setOf(CaregiverAlertType.ALLERGY_SOS_WITH_ICE, CaregiverAlertType.SOS_ONLY),
            caregiverAlertsSummaryRu = "SOS, в том числе голосом по кодовому слову. Вместе с тревогой — карта аллергенов и инструкция для окружающих",
            silentByDefault = false
        ),
        HealthProfileSpec(
            profile = HealthProfile.POST_OP_REHAB,
            titleRu = "Реабилитация после операции или травмы",
            trackedBiomarkers = listOf(Biomarker.TEMPERATURE, Biomarker.STEPS, Biomarker.MEDICATION),
            trackedSummaryRu = "Боль по шкале, температура, состояние шва текстом, шаги, препараты курсом",
            remindersRu = listOf("Антибиотик и антикоагулянт по часам", "Измерить температуру", "Ограничение нагрузки", "Визит к врачу"),
            defaultCaregiverAlerts = setOf(
                CaregiverAlertType.TEMP_ABOVE_THRESHOLD_N_HOURS,
                CaregiverAlertType.MISSED_CRITICAL_MED,
                CaregiverAlertType.SOS_ONLY
            ),
            caregiverAlertsSummaryRu = "Температура выше порога N часов; пропущен препарат курса; SOS",
            silentByDefault = false
        ),
        HealthProfileSpec(
            profile = HealthProfile.ANXIETY_SLEEP,
            titleRu = "Паника, стресс, нарушения сна",
            trackedBiomarkers = listOf(Biomarker.EPISODE, Biomarker.BREATHING_PRACTICE, Biomarker.MEDICATION),
            trackedSummaryRu = "Эпизоды (когда, сколько длилось), применение дыхательной техники, сон, настроение, триггеры",
            remindersRu = listOf("Дыхательная практика", "Дневник сна", "Препараты, если назначены"),
            defaultCaregiverAlerts = emptySet(),
            caregiverAlertsSummaryRu = "Ничего по умолчанию. SOS",
            silentByDefault = true
        )
    )

    fun byProfile(profile: HealthProfile): HealthProfileSpec = all.first { it.profile == profile }

    fun canSendAutoAlert(activeProfiles: Set<HealthProfile>, alertType: CaregiverAlertType): Boolean {
        if (activeProfiles.isEmpty()) return alertType == CaregiverAlertType.SOS_ONLY
        return activeProfiles.any { p -> alertType in byProfile(p).defaultCaregiverAlerts }
    }
}
