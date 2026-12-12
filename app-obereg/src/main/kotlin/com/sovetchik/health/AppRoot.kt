package com.sovetchik.health

import android.Manifest
import android.content.*
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import com.sovetchik.core.common.*
import com.sovetchik.core.common.CommonConstants.MAX_CAREGIVERS
import com.sovetchik.core.common.AlertMessage as SummaryBlock
import com.sovetchik.core.common.EventRecord as SessionRecord
import com.sovetchik.core.common.AlertSeverity as RiskLevel
import com.sovetchik.core.health.*
import com.sovetchik.core.store.*
import com.sovetchik.platform.*
import com.sovetchik.screen.*
import com.sovetchik.screen.settings.*
import com.sovetchik.service.SeniorGuardService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun AppRoot(store: CommonStoreAdapter, context: Context, initialSharedText: String = "") {
    var state by remember { mutableStateOf(store.getState()) }
    var activeProfiles by remember { mutableStateOf(HealthProfileStore.getActiveProfiles(context)) }
    var screen by remember { mutableStateOf(if (state.onboardingDone) "main" else "onboarding") }
    var alertMsg by remember { mutableStateOf<String?>(null) }
    var alertTitle by remember { mutableStateOf("🆘 СООБЩЕНИЕ БЛИЗКИМ ОТПРАВЛЕНО") }
    var seniorAlarmReason by remember { mutableStateOf<String?>(null) }
    var seniorGuardOn by remember { mutableStateOf(context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).getBoolean("senior_guard", true)) }
    var sosVisible by remember { mutableStateOf(context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).getBoolean("sos_visible", true)) }
    val rootScope = rememberCoroutineScope()
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    LaunchedEffect(seniorGuardOn) {
        val i = Intent(context, SeniorGuardService::class.java)
        if (seniorGuardOn) { try { ContextCompat.startForegroundService(context, i) } catch (_: Throwable) {} }
        else { try { context.stopService(i) } catch (_: Throwable) {} }
        while (seniorGuardOn) {
            SeniorGuardService.pendingReason?.let { SeniorGuardService.pendingReason = null; seniorAlarmReason = it }
            delay(1000L)
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (screen) {
            "onboarding" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                Onboarding {
                    state = state.copy(onboardingDone = true).also { store.saveState(it) }
                    perms.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.ACCESS_FINE_LOCATION))
                    screen = "profiles"
                }
            }
            "profiles" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                ProfileSelectorScreen {
                    activeProfiles = HealthProfileStore.getActiveProfiles(context)
                    screen = "main"
                }
            }
            "main" -> Box(Modifier.fillMaxSize()) {
                MainScreen(
                    caregiversCount = state.caregivers.size,
                    maxCaregivers = MAX_CAREGIVERS,
                    seniorGuardOn = seniorGuardOn,
                    activeProfiles = activeProfiles,
                    onProfiles = { screen = "profiles" },
                    onSettings = { state = store.getState(); screen = "settings" },
                    onLog = { state = store.getState(); screen = "log" },
                    onMedDiary = { screen = "med_diary" },
                    onMedications = { screen = "medications" },
                    onIceCard = { screen = "ice_card" },
                    onQuickRecord = { biomarker, value1, note ->
                        val now = System.currentTimeMillis()
                        val all = HealthProfileStore.addMeasurement(context, Measurement(UUID.randomUUID().toString(), biomarker, value1, recordedAtMs = now, note = note))
                        val dayAgo = now - 24L * 60 * 60 * 1000
                        val label = when (biomarker) {
                            Biomarker.GLUCOSE -> "Сахар: $value1 ммоль/л ($note)"
                            Biomarker.INHALER_PUFF -> {
                                val count24h = all.count { it.biomarker == Biomarker.INHALER_PUFF && it.recordedAtMs >= dayAgo }
                                if (count24h > 4 && HealthProfileCatalog.canSendAutoAlert(activeProfiles, CaregiverAlertType.INHALER_OVER_DAILY_LIMIT)) {
                                    AlertNotifier.showHighAlertPush(context, SummaryBlock("inh_$now", RiskLevel.URGENT, "Ингалятор использован $count24h раз за 24 часа.", now), state.caregivers)
                                }
                                "Ингалятор: +1 (за 24 ч: $count24h)"
                            }
                            Biomarker.FETAL_MOVEMENT -> "Шевеления: +1 (за 24 ч: ${all.count { it.biomarker == Biomarker.FETAL_MOVEMENT && it.recordedAtMs >= dayAgo }})"
                            Biomarker.TEMPERATURE -> "Температура: $value1 °C ($note)"
                            Biomarker.CYCLE_NOTE -> "Отметка цикла и самочувствия"
                            Biomarker.EPISODE -> "Эпизод / приступ записан вручную"
                            Biomarker.BREATHING_PRACTICE -> "Дыхательная практика записана"
                            else -> "Запись: $value1"
                        }
                        state = state.copy(events = state.events + SessionRecord("m_$now", "Дневник профиля", now, 0, RiskLevel.CALM, listOf(biomarker.name), listOf(label))).also { store.saveState(it) }
                        alertTitle = "Записано"
                        alertMsg = label
                    },
                    onRecordSplitBp = { sys, dia, pulse, isEvening ->
                        val now = System.currentTimeMillis()
                        val slot = if (isEvening) "Вечер" else "Утро"
                        MedicalDiaryStore.addEntry(context, HealthEntry(UUID.randomUUID().toString(), now, sys, dia, pulse, "$slot (Гипертония)"))
                        val bpCheck = RuleEngine.check(Measurement("bp_$now", Biomarker.BLOOD_PRESSURE, sys.toDouble(), dia.toDouble(), recordedAtMs = now, isEvening = isEvening), UserThreshold(Biomarker.BLOOD_PRESSURE, maxAllowed = 140.0, maxSecondary = 90.0, labelRu = "140/90"))
                        val pulseOut = HypertensionSplitCalculator.isPulseOutOfRange(pulse)
                        if (pulseOut && HealthProfileCatalog.canSendAutoAlert(activeProfiles, CaregiverAlertType.PULSE_OUT_OF_THRESHOLD)) {
                            AlertNotifier.showHighAlertPush(context, SummaryBlock("pulse_$now", RiskLevel.URGENT, "Пульс в покое вышел за порог: $pulse уд/мин ($slot).", now), state.caregivers)
                        }
                        val noteLine = "$slot: АД $sys/$dia, пульс $pulse" + (if (bpCheck.exceeded) " — ${bpCheck.messageRu}" else "") + (if (pulseOut) " — пульс вне порога (50–100)" else "")
                        state = state.copy(events = state.events + SessionRecord("bp_$now", "АД ($slot)", now, 0, if (bpCheck.exceeded || pulseOut) RiskLevel.URGENT else RiskLevel.CALM, listOf("hypertension_split"), listOf(noteLine))).also { store.saveState(it) }
                        alertTitle = "Записано ($slot)"
                        alertMsg = noteLine
                    },
                    onCommitVoiceCards = { confirmedCards ->
                        val now = System.currentTimeMillis()
                        val logNotes = mutableListOf<String>()
                        var bpSummary = ""
                        for (card in confirmedCards) {
                            when (card) {
                                is DraftCard.MeasurementCard -> {
                                    val s = card.value1.toInt(); val d = card.value2?.toInt() ?: 0
                                    val retroNote = if (card.source == MeasurementSource.RETROSPECTIVE) "Задним числом" else "Голосовой ввод"
                                    MedicalDiaryStore.addEntry(context, HealthEntry(UUID.randomUUID().toString(), now, s, d, 0, retroNote))
                                    bpSummary = "$s/$d (порог 140/90)"
                                    logNotes.add("Записано АД: $bpSummary")
                                }
                                is DraftCard.MedicationCard -> {
                                    val med = card.resolvedMedication
                                    val medName = med?.name ?: "Препарат"
                                    val tag = if (card.missed) "Пропуск: $medName" else "Приём: $medName"
                                    val retro = if (card.source == MeasurementSource.RETROSPECTIVE) " (задним числом)" else ""
                                    logNotes.add("$tag$retro")
                                    if (card.missed && med?.isCritical == true && HealthProfileCatalog.canSendAutoAlert(activeProfiles, CaregiverAlertType.MISSED_CRITICAL_MED)) {
                                        AlertNotifier.showHighAlertPush(context, SummaryBlock("med_$now", RiskLevel.URGENT, "Пропущен критический препарат: $medName$retro.", now), state.caregivers)
                                        logNotes.add("Сообщили близким о пропуске: $medName")
                                    }
                                }
                                is DraftCard.CaregiverMessageCard -> {
                                    val finalBody = if (card.includeMeasurements && bpSummary.isNotBlank()) "${card.messageText} [Показатели: $bpSummary]" else card.messageText
                                    AlertNotifier.showHighAlertPush(context, SummaryBlock("voice_$now", RiskLevel.ATTENTION, finalBody, now), state.caregivers)
                                    logNotes.add("Сообщили близким: $finalBody")
                                }
                            }
                        }
                        if (logNotes.isNotEmpty()) {
                            state = state.copy(events = state.events + SessionRecord("voice_$now", "Голосовая запись", now, 0, RiskLevel.CALM, listOf("voice_cards"), logNotes)).also { store.saveState(it) }
                            alertTitle = "Записано в дневник"
                            alertMsg = logNotes.joinToString("\n")
                        }
                    },
                    onVoiceCodeWordSos = { spokenPhrase ->
                        val now = System.currentTimeMillis()
                        val payload = AllergySosDetector.buildEmergencyPayload(IceCardStore.load(context), spokenPhrase)
                        val b = SummaryBlock("allergy_voice_$now", RiskLevel.URGENT, payload, now)
                        val acts = AlertNotifier.showHighAlertPush(context, b, state.caregivers)
                        alertTitle = "🆘 ТРЕВОГА ПО КОДОВОМУ СЛОВУ ОТПРАВЛЕНА"
                        alertMsg = payload + if (acts.isNotEmpty()) "\n\n" + acts.joinToString("\n") else ""
                        state = state.copy(events = state.events + SessionRecord("allergy_voice_$now", "Голосовой SOS (Аллергия)", now, 0, RiskLevel.URGENT, listOf("allergy_voice_sos"), listOf(spokenPhrase), acts)).also { store.saveState(it) }
                    },
                    sosEnabled = sosVisible
                ) {
                    val now = System.currentTimeMillis()
                    val text = if (HealthProfile.ALLERGY_ANAPHYLAXIS in activeProfiles) {
                        AllergySosDetector.buildEmergencyPayload(IceCardStore.load(context))
                    } else {
                        "🆘 Нажата кнопка ПОМОЩЬ (SOS) в «Оберег: Здоровье»."
                    }
                    val b = SummaryBlock("sos_$now", RiskLevel.URGENT, text, now)
                    val acts = AlertNotifier.showHighAlertPush(context, b, state.caregivers)
                    alertTitle = "🆘 СООБЩЕНИЕ БЛИЗКИМ ОТПРАВЛЕНО"
                    alertMsg = b.text + if (acts.isNotEmpty()) "\n\n" + acts.joinToString("\n") else ""
                    state = state.copy(events = state.events + SessionRecord("sos_$now", "SOS", now, 0, RiskLevel.URGENT, listOf("manual_sos"), listOf("SOS"), acts)).also { store.saveState(it) }
                }
                alertMsg?.let { msg ->
                    AlertDialog(onDismissRequest = { alertMsg = null }, title = { Text(alertTitle, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB71C1C)) }, text = { Text(msg, fontSize = 18.sp) }, confirmButton = { TextButton(onClick = { alertMsg = null }) { Text("Понятно", fontSize = 20.sp) } })
                }
            }
            "med_diary" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { MedicalDiaryScreen { screen = "main" } }
            "medications" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                MedicationsScreen(
                    onLogIntake = { med, missed ->
                        val now = System.currentTimeMillis()
                        val note = if (missed) "Пропуск: ${med.name} ${med.dose}".trim() else "Приём: ${med.name} ${med.dose}".trim()
                        HealthProfileStore.addMeasurement(context, Measurement(UUID.randomUUID().toString(), Biomarker.MEDICATION, if (missed) 0.0 else 1.0, recordedAtMs = now, note = note))
                        val acts = if (missed && med.isCritical && HealthProfileCatalog.canSendAutoAlert(activeProfiles, CaregiverAlertType.MISSED_CRITICAL_MED)) {
                            AlertNotifier.showHighAlertPush(context, SummaryBlock("med_$now", RiskLevel.URGENT, "Пропущен критический препарат: ${med.name}.", now), state.caregivers)
                        } else emptyList()
                        state = state.copy(events = state.events + SessionRecord("med_$now", "Таблетница", now, 0, if (missed && med.isCritical) RiskLevel.URGENT else RiskLevel.CALM, listOf("medication"), listOf(note), acts)).also { store.saveState(it) }
                        alertTitle = if (missed) "Отмечен пропуск" else "Приём записан"
                        alertMsg = note + if (acts.isNotEmpty()) "\nСообщили близким." else ""
                    },
                    onBack = { screen = "main" }
                )
            }
            "ice_card" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { IceCardScreen { screen = "main" } }
            "settings" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                SettingsHome(
                    sosVisible,
                    { v -> sosVisible = v; context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).edit().putBoolean("sos_visible", v).apply() },
                    seniorGuardOn,
                    { v -> seniorGuardOn = v; context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).edit().putBoolean("senior_guard", v).apply() },
                    { seniorAlarmReason = "Тест: резкий удар и неподвижность"; screen = "main" },
                    { screen = "ice_card" },
                    { screen = "wearable" },
                    { screen = "caregivers" },
                    { try { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {} },
                    { screen = "help" },
                    { screen = "main" }
                )
            }
            "wearable" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                WearableScreen(
                    { if (seniorGuardOn) { try { context.stopService(Intent(context, SeniorGuardService::class.java)); ContextCompat.startForegroundService(context, Intent(context, SeniorGuardService::class.java)) } catch (_: Throwable) {} }; screen = "settings" },
                    { seniorAlarmReason = "Пульс с часов превысил заданный вами порог: 148 уд/мин"; screen = "main" }
                )
            }
            "caregivers" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                CaregiversScreen(
                    state,
                    { n, c -> state = state.copy(caregivers = CaregiverRules.add(state.caregivers, n, c)).also { store.saveState(it) } },
                    { id -> state = state.copy(caregivers = CaregiverRules.remove(state.caregivers, id)).also { store.saveState(it) } },
                    { screen = "settings" }
                )
            }
            "log" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                EventLogScreen(state.events, { screen = "main" }, { state = state.copy(events = emptyList()).also { store.saveState(it) } })
            }
            "help" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { HelpScreen { screen = "settings" } }
        }

        seniorAlarmReason?.let { reason ->
            SeniorAlarmOverlay(
                reason = reason,
                onCancelSafe = { seniorAlarmReason = null },
                onTimeoutAlert = {
                    val now = System.currentTimeMillis()
                    val baseText = "🚨 ТРЕВОГА: $reason. Ответа на напоминание нет — сообщаем близким."
                    val block = SummaryBlock("fall_$now", RiskLevel.URGENT, baseText, now)
                    val acts = AlertNotifier.showHighAlertPush(context, block, state.caregivers)
                    seniorAlarmReason = null
                    alertTitle = "🚨 СООБЩЕНИЕ БЛИЗКИМ ОТПРАВЛЕНО"
                    alertMsg = baseText + "\n\n🎙️ Записываем звуковую обстановку (7 сек)..."
                    rootScope.launch {
                        val rep = AudioHealthVerifier.assessEnvironment(context)
                        val full = "$baseText $rep"
                        val fb = SummaryBlock("fall_audio_$now", RiskLevel.URGENT, full, System.currentTimeMillis())
                        val a2 = AlertNotifier.showHighAlertPush(context, fb, state.caregivers)
                        val all = (acts + a2).distinct()
                        alertMsg = full + if (all.isNotEmpty()) "\n\n" + all.joinToString("\n") else ""
                        state = state.copy(events = state.events + SessionRecord("fall_$now", "Контроль удара", now, 7, RiskLevel.URGENT, listOf("senior_guard"), listOf(reason, rep), all)).also { store.saveState(it) }
                    }
                }
            )
        }
    }
}
