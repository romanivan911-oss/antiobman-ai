package com.sovetchik.health

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.sovetchik.core.health.*
import com.sovetchik.core.store.HealthProfileStore
import com.sovetchik.platform.VoiceNoteHelper
import com.sovetchik.screen.IceCardStore
import com.sovetchik.screen.VoiceCardsPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    caregiversCount: Int = 0,
    maxCaregivers: Int = 3,
    seniorGuardOn: Boolean = true,
    activeProfiles: Set<HealthProfile> = setOf(HealthProfile.SENIOR),
    onProfiles: () -> Unit = {},
    onSettings: () -> Unit = {},
    onLog: () -> Unit = {},
    onMedDiary: () -> Unit = {},
    onMedications: () -> Unit = {},
    onIceCard: () -> Unit = {},
    onQuickRecord: (Biomarker, Double, String) -> Unit = { _, _, _ -> },
    onCommitVoiceCards: (List<DraftCard>) -> Unit = {},
    onVoiceCodeWordSos: (String) -> Unit = {},
    sosEnabled: Boolean = true,
    onSos: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var holding by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var draftTranscript by remember { mutableStateOf<String?>(null) }
    var draftCards by remember { mutableStateOf<List<DraftCard>>(emptyList()) }
    var quickInput by remember { mutableStateOf("") }
    var quickNote by remember { mutableStateOf("") }

    val fill by animateFloatAsState(if (holding) 1f else 0f, tween(if (holding) 2000 else 150, easing = LinearEasing), label = "sosFill")
    LaunchedEffect(holding) {
        if (holding) {
            delay(2000L)
            if (holding) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                holding = false
                onSos()
            }
        }
    }

    val profileNames = remember(activeProfiles) {
        activeProfiles.joinToString(" • ") { HealthProfileCatalog.byProfile(it).titleRu }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets.safeDrawing) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(14.dp))
            Text("Оберег • Здоровье", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(profileNames, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text("Близкие: $caregiversCount из $maxCaregivers", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))

            if (sosEnabled) {
                val sosLabel = if (HealthProfile.ALLERGY_ANAPHYLAXIS in activeProfiles) "🆘 ПОМОЩЬ (SOS + КАРТА АЛЛЕРГЕНОВ)" else "🆘 ПОМОЩЬ (SOS)"
                Box(
                    Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFFC62828))
                        .pointerInput(Unit) { detectTapGestures(onPress = { holding = true; tryAwaitRelease(); holding = false }) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fill).align(Alignment.CenterStart).background(Color(0xFF8E0000)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (holding) "Удерживайте..." else sosLabel, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                        Text("Сообщит близким • держите 2 сек", fontSize = 13.sp, color = Color.White.copy(alpha = 0.9f))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            Button(
                onClick = {
                    if (!listening) scope.launch {
                        listening = true
                        voiceError = null
                        VoiceNoteHelper.recordAndParse(ctx)
                            .onSuccess { res ->
                                val iceCard = IceCardStore.load(ctx)
                                if (AllergySosDetector.matchesCodeWord(res.note, activeProfiles, iceCard)) {
                                    onVoiceCodeWordSos(res.note)
                                } else {
                                    val bpTh = UserThreshold(Biomarker.BLOOD_PRESSURE, maxAllowed = 140.0, maxSecondary = 90.0, labelRu = "140/90")
                                    val meds = HealthProfileStore.getMedications(ctx)
                                    val built = DraftCardBuilder.buildFromTranscript(res.note, meds, bpTh)
                                    if (built.isEmpty()) {
                                        voiceError = "Услышано: «${res.note}». Назовите показатель, лекарство или сообщение близким."
                                    } else {
                                        draftTranscript = res.note
                                        draftCards = built
                                    }
                                }
                            }
                            .onFailure { e -> voiceError = e.message }
                        listening = false
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 74.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(if (listening) "🎙️ Слушаю (6 сек)..." else "🎙️ Сказать Оберегу", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }

            voiceError?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, fontSize = 14.sp, color = Color(0xFFB71C1C), textAlign = TextAlign.Center)
            }

            if (draftTranscript != null && draftCards.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                VoiceCardsPanel(
                    transcript = draftTranscript ?: "",
                    initialCards = draftCards,
                    onCommit = { confirmed -> onCommitVoiceCards(confirmed); draftTranscript = null; draftCards = emptyList() },
                    onDismiss = { draftTranscript = null; draftCards = emptyList() }
                )
            }
            if (HealthProfile.DIABETES in activeProfiles) {
                Spacer(Modifier.height(10.dp))
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Диабет: запись сахара / ХЕ / инсулина", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = quickInput, onValueChange = { quickInput = it }, label = { Text("Глюкоза (ммоль/л)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = quickNote, onValueChange = { quickNote = it }, label = { Text("ХЕ / доза инсулина или таблетки") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(onClick = {
                            val v = quickInput.replace(",", ".").toDoubleOrNull()
                            if (v != null) { onQuickRecord(Biomarker.GLUCOSE, v, quickNote); quickInput = ""; quickNote = "" }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Записать сахар") }
                    }
                }
            }

            if (HealthProfile.RESPIRATORY in activeProfiles) {
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { onQuickRecord(Biomarker.INHALER_PUFF, 1.0, "Нажатие ингалятора") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("💨 Записать нажатие ингалятора (+1)", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }

            if (HealthProfile.PREGNANCY in activeProfiles) {
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { onQuickRecord(Biomarker.FETAL_MOVEMENT, 1.0, "Отметка шевеления") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("👶 Отметить шевеление (+1)", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }

            if (HealthProfile.POST_OP_REHAB in activeProfiles) {
                Spacer(Modifier.height(10.dp))
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Реабилитация: температура и шов", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = quickInput, onValueChange = { quickInput = it }, label = { Text("Температура (°C)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = quickNote, onValueChange = { quickNote = it }, label = { Text("Боль (1–10) и состояние шва") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(onClick = {
                            val v = quickInput.replace(",", ".").toDoubleOrNull()
                            if (v != null) { onQuickRecord(Biomarker.TEMPERATURE, v, quickNote); quickInput = ""; quickNote = "" }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Записать температуру") }
                    }
                }
            }

            if (HealthProfile.WOMENS_HEALTH in activeProfiles) {
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { onQuickRecord(Biomarker.CYCLE_NOTE, 1.0, "Отметка цикла и самочувствия") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("🌸 Отметить день цикла / самочувствие", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }

            if (HealthProfile.NEURO_EPISODES in activeProfiles) {
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { onQuickRecord(Biomarker.EPISODE, 1.0, "Запись эпизода вручную") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("🧠 Записать эпизод / приступ вручную", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }

            if (HealthProfile.ANXIETY_SLEEP in activeProfiles) {
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { onQuickRecord(Biomarker.BREATHING_PRACTICE, 1.0, "Дыхательная практика выполнена") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("🌿 Записать дыхательную практику", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }

            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onMedDiary, modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp), shape = RoundedCornerShape(18.dp)) {
                Text("❤️ Дневник и сводка для врача", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = onMedications, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = RoundedCornerShape(18.dp)) {
                Text("💊 Мои лекарства (таблетница)", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = onIceCard, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = RoundedCornerShape(18.dp)) {
                Text("🪪 Экстренная карта (ICE)", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onProfiles, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp)) {
                Text("👤 Профиль здоровья (${activeProfiles.size})", fontSize = 18.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onSettings, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("Настройки", fontSize = 17.sp) }
                OutlinedButton(onClick = onLog, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("Журнал", fontSize = 17.sp) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
