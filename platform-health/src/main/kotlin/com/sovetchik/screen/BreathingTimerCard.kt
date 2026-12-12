package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

enum class BreathingPattern(val titleRu: String, val phases: List<Pair<String, Int>>) {
    RELAX_478("4–7–8", listOf("Вдох" to 4, "Задержка" to 7, "Выдох" to 8)),
    BOX_4444("Квадрат", listOf("Вдох" to 4, "Задержка" to 4, "Выдох" to 4, "Пауза" to 4))
}

@Composable
fun BreathingTimerCard(onCompletePractice: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    var pattern by remember { mutableStateOf(BreathingPattern.RELAX_478) }
    var running by remember { mutableStateOf(false) }
    var phaseIdx by remember { mutableStateOf(0) }
    var secLeft by remember { mutableStateOf(pattern.phases.first().second) }
    var cyclesDone by remember { mutableStateOf(0) }

    LaunchedEffect(running, pattern) {
        if (!running) return@LaunchedEffect
        phaseIdx = 0
        secLeft = pattern.phases[0].second
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        while (running) {
            delay(1000L)
            if (!running) break
            if (secLeft > 1) {
                secLeft -= 1
            } else {
                val nextIdx = (phaseIdx + 1) % pattern.phases.size
                if (nextIdx == 0) cyclesDone += 1
                phaseIdx = nextIdx
                secLeft = pattern.phases[nextIdx].second
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🌿 Дыхательная практика", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BreathingPattern.entries.forEach { p ->
                    val selected = p == pattern
                    if (selected) {
                        Button(
                            onClick = { if (!running) { pattern = p; phaseIdx = 0; secLeft = p.phases[0].second } },
                            modifier = Modifier.weight(1f)
                        ) { Text(p.titleRu, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    } else {
                        OutlinedButton(
                            onClick = { if (!running) { pattern = p; phaseIdx = 0; secLeft = p.phases[0].second } },
                            modifier = Modifier.weight(1f)
                        ) { Text(p.titleRu, fontSize = 15.sp) }
                    }
                }
            }

            val currentPhase = pattern.phases.getOrElse(phaseIdx) { pattern.phases[0] }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(currentPhase.first, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("$secLeft сек", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text("Завершено циклов: $cyclesDone", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { running = !running },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text(if (running) "Пауза" else "Начать", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = {
                        running = false
                        val summary = "Дыхательная практика (${pattern.titleRu}, циклов: ${cyclesDone.coerceAtLeast(1)})"
                        cyclesDone = 0
                        phaseIdx = 0
                        secLeft = pattern.phases[0].second
                        onCompletePractice(summary)
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Записать", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
