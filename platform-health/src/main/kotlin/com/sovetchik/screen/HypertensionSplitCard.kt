package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.health.*
import com.sovetchik.core.store.MedicalDiaryStore
import java.util.Calendar

@Composable
fun HypertensionSplitCard(
    onRecordBp: (sys: Int, dia: Int, pulse: Int, isEvening: Boolean) -> Unit
) {
    val ctx = LocalContext.current
    val defaultEvening = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 16 }
    var isEvening by remember { mutableStateOf(defaultEvening) }
    var sysText by remember { mutableStateOf("") }
    var diaText by remember { mutableStateOf("") }
    var pulseText by remember { mutableStateOf("") }
    var refreshKey by remember { mutableStateOf(0) }

    val splitLine = remember(refreshKey) {
        val cutoff = System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000
        val ms = MedicalDiaryStore.loadAll(ctx).filter { it.timestampMs >= cutoff }.map { e ->
            val eveningFlag = e.note.contains("Вечер", ignoreCase = true) ||
                (!e.note.contains("Утро", ignoreCase = true) && Calendar.getInstance().apply { timeInMillis = e.timestampMs }.get(Calendar.HOUR_OF_DAY) >= 16)
            Measurement(e.id, Biomarker.BLOOD_PRESSURE, e.sys.toDouble(), e.dia.toDouble(), recordedAtMs = e.timestampMs, isEvening = eveningFlag)
        }
        val th = UserThreshold(Biomarker.BLOOD_PRESSURE, maxAllowed = 140.0, maxSecondary = 90.0, labelRu = "140/90")
        HypertensionSplitCalculator.calculate(ms, th).toDoctorSummaryLine()
    }

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("❤️ Гипертония: АД Утро / Вечер", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(splitLine, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (!isEvening) {
                    Button(onClick = { isEvening = false }, modifier = Modifier.weight(1f)) { Text("🌅 Утро", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { isEvening = true }, modifier = Modifier.weight(1f)) { Text("🌆 Вечер", fontSize = 15.sp) }
                } else {
                    OutlinedButton(onClick = { isEvening = false }, modifier = Modifier.weight(1f)) { Text("🌅 Утро", fontSize = 15.sp) }
                    Button(onClick = { isEvening = true }, modifier = Modifier.weight(1f)) { Text("🌆 Вечер", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = sysText, onValueChange = { sysText = it }, label = { Text("Сист.") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = diaText, onValueChange = { diaText = it }, label = { Text("Диаст.") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = pulseText, onValueChange = { pulseText = it }, label = { Text("Пульс") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Button(
                onClick = {
                    val s = sysText.toIntOrNull() ?: 0
                    val d = diaText.toIntOrNull() ?: 0
                    val p = pulseText.toIntOrNull() ?: 70
                    if (s in 60..260 && d in 30..180 && p in 30..230) {
                        onRecordBp(s, d, p, isEvening)
                        sysText = ""; diaText = ""; pulseText = ""
                        refreshKey += 1
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Записать ${if (isEvening) "вечерний" else "утренний"} замер", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
