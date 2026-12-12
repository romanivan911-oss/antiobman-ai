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
import com.sovetchik.platform.VoiceNoteHelper
import com.sovetchik.screen.VoiceCardsPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    caregiversCount: Int = 0,
    maxCaregivers: Int = 3,
    seniorGuardOn: Boolean = true,
    onSettings: () -> Unit = {},
    onLog: () -> Unit = {},
    onMedDiary: () -> Unit = {},
    onIceCard: () -> Unit = {},
    onCommitVoiceCards: (List<DraftCard>) -> Unit = {},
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

    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets.safeDrawing) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(14.dp))
            Text("Оберег • Здоровье", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                if (seniorGuardOn) "Контроль удара и чек-ина включён" else "Контроль удара и чек-ина выключен",
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text("Близкие: $caregiversCount из $maxCaregivers", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))

            if (sosEnabled) {
                Box(
                    Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFFC62828))
                        .pointerInput(Unit) { detectTapGestures(onPress = { holding = true; tryAwaitRelease(); holding = false }) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fill).align(Alignment.CenterStart).background(Color(0xFF8E0000)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (holding) "Удерживайте..." else "🆘 ПОМОЩЬ (SOS)", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Сообщит близким • держите 2 сек", fontSize = 14.sp, color = Color.White.copy(alpha = 0.9f))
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
                                val bpTh = UserThreshold(Biomarker.BLOOD_PRESSURE, maxAllowed = 140.0, maxSecondary = 90.0, labelRu = "140/90")
                                val built = DraftCardBuilder.buildFromTranscript(res.note, emptyList(), bpTh)
                                if (built.isEmpty()) {
                                    voiceError = "Услышано: «${res.note}». Назовите давление, лекарство или сообщение близким."
                                } else {
                                    draftTranscript = res.note
                                    draftCards = built
                                }
                            }
                            .onFailure { e -> voiceError = e.message }
                        listening = false
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    if (listening) "🎙️ Слушаю (6 сек)..." else "🎙️ Сказать Оберегу",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            voiceError?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, fontSize = 14.sp, color = Color(0xFFB71C1C), textAlign = TextAlign.Center)
            }

            if (draftTranscript != null && draftCards.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                VoiceCardsPanel(
                    transcript = draftTranscript ?: "",
                    initialCards = draftCards,
                    onCommit = { confirmed ->
                        onCommitVoiceCards(confirmed)
                        draftTranscript = null
                        draftCards = emptyList()
                    },
                    onDismiss = {
                        draftTranscript = null
                        draftCards = emptyList()
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onMedDiary, modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp), shape = RoundedCornerShape(18.dp)) {
                Text("❤️ Дневник и сводка для врача", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = onIceCard, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), shape = RoundedCornerShape(18.dp)) {
                Text("🪪 Экстренная карта (ICE)", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(14.dp))
            OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp)) { Text("Настройки", fontSize = 19.sp) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onLog, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp)) { Text("Журнал событий", fontSize = 19.sp) }
            Spacer(Modifier.height(16.dp))
        }
    }
}
