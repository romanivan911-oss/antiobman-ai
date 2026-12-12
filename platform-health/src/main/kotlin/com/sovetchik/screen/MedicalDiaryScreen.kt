package com.sovetchik.screen
import com.sovetchik.platform.WearableState
import com.sovetchik.platform.WearableBridge
import com.sovetchik.platform.HealthConnectBridge

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.store.HealthEntry
import com.sovetchik.core.store.MedicalDiaryStore
import com.sovetchik.core.store.MedicationEntry
import com.sovetchik.platform.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun MedicalDiaryScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tagsScroll = rememberScrollState()
    var tab by remember { mutableIntStateOf(0) } // 0 = Давление, 1 = Лекарства
    var entries by remember { mutableStateOf(MedicalDiaryStore.loadAll(ctx)) }
    var meds by remember { mutableStateOf(MedicalDiaryStore.loadMeds(ctx)) }

    var sysText by remember { mutableStateOf("120") }
    var diaText by remember { mutableStateOf("80") }
    val watchBpm = WearableState.lastBpm
    var pulseText by remember { mutableStateOf(if (watchBpm > 0) watchBpm.toString() else "72") }
    var selectedTag by remember { mutableStateOf("") }
    var customNote by remember { mutableStateOf("") }
    var medName by remember { mutableStateOf("") }

    var voiceBusy by remember { mutableStateOf(false) }
    var errMsg by remember { mutableStateOf<String?>(null) }
    var redFlagBanner by remember { mutableStateOf<String?>(null) }
    var periodSummary by remember { mutableStateOf<HealthSummaryResult?>(null) }
    var aiBusy by remember { mutableStateOf(false) }
    val df = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Дневник здоровья", fontSize = 23.sp, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { tab = 0; errMsg = null },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (tab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (tab == 0) Color.White else MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Давление и пульс", fontSize = 15.sp, fontWeight = FontWeight.Bold) }

            Button(
                onClick = { tab = 1; errMsg = null },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (tab == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (tab == 1) Color.White else MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Приём лекарств", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }

        redFlagBanner?.let { banner ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFB71C1C))) {
                Column(Modifier.padding(10.dp)) {
                    Text(banner, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { redFlagBanner = null }, contentPadding = PaddingValues(0.dp)) { Text("Скрыть", color = Color.White) }
                }
            }
        }

        if (tab == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = sysText, onValueChange = { sysText = it.filter(Char::isDigit).take(3); errMsg = null }, label = { Text("Верхнее", fontSize = 14.sp) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = diaText, onValueChange = { diaText = it.filter(Char::isDigit).take(3); errMsg = null }, label = { Text("Нижнее", fontSize = 14.sp) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = pulseText, onValueChange = { pulseText = it.filter(Char::isDigit).take(3); errMsg = null }, label = { Text("Пульс", fontSize = 14.sp) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { scope.launch { tagsScroll.animateScrollTo((tagsScroll.value - 240).coerceAtLeast(0)) } }, modifier = Modifier.size(32.dp)) {
                    Text("◀", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).horizontalScroll(tagsScroll)) {
                    listOf("Норма", "Голова", "Слабость", "Боль в груди", "Одышка", "Онемение").forEach { tag ->
                        FilterChip(selected = selectedTag == tag, onClick = { selectedTag = if (selectedTag == tag) "" else tag }, label = { Text(tag, fontSize = 14.sp) })
                    }
                }
                IconButton(onClick = { scope.launch { tagsScroll.animateScrollTo((tagsScroll.value + 240).coerceAtMost(tagsScroll.maxValue)) } }, modifier = Modifier.size(32.dp)) {
                    Text("▶", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }

            OutlinedTextField(value = customNote, onValueChange = { customNote = it }, label = { Text("Заметка к замеру", fontSize = 14.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())

            FilledTonalButton(
                onClick = {
                    if (!voiceBusy) scope.launch {
                        voiceBusy = true; errMsg = null
                        VoiceNoteHelper.recordAndParse(ctx)
                            .onSuccess { res ->
                                res.sys?.let { sysText = it.toString() }
                                res.dia?.let { diaText = it.toString() }
                                res.pulse?.let { pulseText = it.toString() }
                                if (res.note.isNotBlank()) customNote = if (customNote.isBlank()) res.note else "$customNote, ${res.note}"
                            }
                            .onFailure { e -> errMsg = e.message }
                        voiceBusy = false
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text(if (voiceBusy) "Слушаю голос (6 сек)..." else "Голосовой ввод (надиктовать)", fontSize = 17.sp, fontWeight = FontWeight.Bold) }

            errMsg?.let { Text(it, color = Color(0xFFB71C1C), fontSize = 14.sp) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val s = sysText.toIntOrNull() ?: 0; val d = diaText.toIntOrNull() ?: 0; val p = pulseText.toIntOrNull() ?: 0
                        if (s !in 60..260 || d !in 30..180 || p !in 30..230) errMsg = "Проверьте цифры давления и пульса"
                        else {
                            val combined = listOf(selectedTag, customNote.trim()).filter { it.isNotBlank() }.joinToString(": ")
                            val item = HealthEntry(
                                id = UUID.randomUUID().toString(),
                                timestampMs = System.currentTimeMillis(),
                                sys = s,
                                dia = d,
                                pulse = p,
                                note = combined,
                                spo2 = HealthConnectBridge.lastSpo2Percent,
                                hrvRmssd = WearableState.lastRmssdMs,
                                stressLevel = WearableState.lastStressLevel.takeIf { WearableState.lastRmssdMs != null },
                                steps = HealthConnectBridge.todayStepsCount
                            )
                            entries = MedicalDiaryStore.addEntry(ctx, item)
                            redFlagBanner = HealthAiSummarizer.checkImmediateRedFlag(item)
                            selectedTag = ""; customNote = ""; errMsg = null
                        }
                    },
                    modifier = Modifier.weight(1.3f).height(50.dp), shape = RoundedCornerShape(14.dp)
                ) { Text("Записать", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }

                OutlinedButton(
                    onClick = {
                        if (!aiBusy) scope.launch {
                            aiBusy = true
                            periodSummary = HealthAiSummarizer.buildPeriodSummary(ctx, entries, CommonStoreAdapter(ctx).getState().events, 7, false)
                            aiBusy = false
                        }
                    },
                    modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp)
                ) { Text(if (aiBusy) "Анализ..." else "🧠 Итоги (7 дн.)", fontSize = 15.sp) }
            }

            periodSummary?.let { sum ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f))) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Сводка за период${if (sum.usedGemma) " (Gemma 4)" else ""}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { periodSummary = null }, contentPadding = PaddingValues(0.dp)) { Text("Закрыть") }
                        }
                        sum.bullets.forEach { b -> Text(b, fontSize = 13.sp) }
                        Text(sum.recommendation, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("PDF врачу:", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                listOf(7, 14, 30).forEach { days ->
                    OutlinedButton(
                        onClick = {
                            if (!aiBusy) scope.launch {
                                aiBusy = true
                                val clinSum = HealthAiSummarizer.buildPeriodSummary(ctx, entries, CommonStoreAdapter(ctx).getState().events, days, true)
                                aiBusy = false
                                MedicalPdfGenerator.shareReportPdf(ctx, entries, days, clinSum)
                            }
                        },
                        modifier = Modifier.weight(1f).height(40.dp), contentPadding = PaddingValues(4.dp), shape = RoundedCornerShape(10.dp)
                    ) { Text("$days дн.", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(entries) { item ->
                    val high = item.sys >= 140 || item.dia >= 90
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (high) Color(0xFFFFEBEE) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${item.sys} / ${item.dia} мм  •  ❤️ ${item.pulse}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (high) Color(0xFFB71C1C) else MaterialTheme.colorScheme.onSurface)
                                Text("${df.format(Date(item.timestampMs))}${if (item.note.isNotBlank()) " • ${item.note}" else ""}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

            val extraVitals = buildList {
                item.spo2?.let { add("SpO₂: ${String.format("%.1f", it)}%") }
                item.hrvRmssd?.let { add("HRV: ${it.toInt()} мс (${item.stressLevel ?: ""})") }
                item.steps?.let { add("Шаги: $it") }
            }
            if (extraVitals.isNotEmpty()) {
                Text(
                    text = extraVitals.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

                            TextButton(onClick = { entries = MedicalDiaryStore.removeEntry(ctx, item.id) }) { Text("Удалить", fontSize = 13.sp) }
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = medName,
                onValueChange = { medName = it; errMsg = null },
                label = { Text("Название препарата и дозировка", fontSize = 15.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FilledTonalButton(
                onClick = {
                    if (!voiceBusy) scope.launch {
                        voiceBusy = true; errMsg = null
                        VoiceNoteHelper.recordAndParse(ctx)
                            .onSuccess { res ->
                                if (res.note.isNotBlank()) medName = res.note
                            }
                            .onFailure { e -> errMsg = e.message }
                        voiceBusy = false
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text(if (voiceBusy) "Слушаю голос (6 сек)..." else "Голосовой ввод (надиктовать)", fontSize = 17.sp, fontWeight = FontWeight.Bold) }

            errMsg?.let { Text(it, color = Color(0xFFB71C1C), fontSize = 14.sp) }

            Button(
                onClick = {
                    val clean = medName.trim()
                    if (clean.isBlank()) errMsg = "Введите или надиктуйте название лекарства"
                    else {
                        meds = MedicalDiaryStore.addMed(ctx, MedicationEntry(UUID.randomUUID().toString(), System.currentTimeMillis(), clean))
                        medName = ""; errMsg = null
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Записать приём лекарства", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(meds) { m ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("💊 ${m.name}", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Принято: ${df.format(Date(m.timestampMs))}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { meds = MedicalDiaryStore.removeMed(ctx, m.id) }) { Text("Удалить", fontSize = 13.sp) }
                        }
                    }
                }
            }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("На главный экран", fontSize = 18.sp) }
    }
}
