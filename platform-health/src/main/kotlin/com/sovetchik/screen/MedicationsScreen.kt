package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.health.MedicationItem
import com.sovetchik.core.store.HealthProfileStore
import java.util.UUID

@Composable
fun MedicationsScreen(
    onLogIntake: (MedicationItem, Boolean) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf(HealthProfileStore.getMedications(ctx)) }
    var name by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("") }
    var timeHint by remember { mutableStateOf("08:00, 20:00") }
    var isCritical by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Мои лекарства (таблетница)", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(
            "Записывает список ваших препаратов. Если в голосовой фразе не прозвучит точное название, Оберег покажет этот список для выбора.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название препарата") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = dose, onValueChange = { dose = it }, label = { Text("Доза (5 мг)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = timeHint, onValueChange = { timeHint = it }, label = { Text("Часы приёма") }, singleLine = true, modifier = Modifier.weight(1.2f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = isCritical, onCheckedChange = { isCritical = it })
                    Text("Критический препарат (сообщить близким при пропуске)", fontSize = 14.sp, modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = {
                        val clean = name.trim()
                        if (clean.isNotEmpty()) {
                            val times = timeHint.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            val added = MedicationItem(UUID.randomUUID().toString(), clean, dose.trim(), times, isCritical, true)
                            val updated = items + added
                            items = updated
                            HealthProfileStore.saveMedications(ctx, updated)
                            name = ""; dose = ""; isCritical = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Добавить препарат", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (items.isEmpty()) {
                item { Text("Список препаратов пока пуст.", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(items, key = { it.id }) { med ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val badge = if (med.isCritical) " • важный" else ""
                                    Text("${med.name} ${med.dose}$badge", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    if (med.timesOfDay.isNotEmpty()) {
                                        Text("Часы: ${med.timesOfDay.joinToString(", ")}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                TextButton(onClick = {
                                    val updated = items.filterNot { it.id == med.id }
                                    items = updated
                                    HealthProfileStore.saveMedications(ctx, updated)
                                }) { Text("Удалить") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(onClick = { onLogIntake(med, false) }, modifier = Modifier.weight(1f)) { Text("Принял", fontSize = 14.sp) }
                                OutlinedButton(onClick = { onLogIntake(med, true) }, modifier = Modifier.weight(1f)) { Text("Пропустил", fontSize = 14.sp) }
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("На главный экран", fontSize = 18.sp) }
    }
}
