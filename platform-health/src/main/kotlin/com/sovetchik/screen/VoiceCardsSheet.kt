package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.health.*

@Composable
fun VoiceCardsPanel(
    transcript: String,
    initialCards: List<DraftCard>,
    onCommit: (List<DraftCard>) -> Unit,
    onDismiss: () -> Unit
) {
    var cards by remember(initialCards) { mutableStateOf(initialCards) }
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Проверьте перед записью", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Услышано: «$transcript»", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            cards.forEachIndexed { idx, card ->
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (card) {
                            is DraftCard.MedicationCard -> {
                                val title = if (card.missed) "Пропуск приёма препарата" else "Приём препарата"
                                val retro = if (card.source == MeasurementSource.RETROSPECTIVE) " (задним числом)" else ""
                                Text("$title$retro", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                if (card.needsClarification) {
                                    Text("Уточните — какой именно препарат?", fontSize = 15.sp, color = Color(0xFFB71C1C), fontWeight = FontWeight.SemiBold)
                                    if (card.candidates.isEmpty()) {
                                        Text("Список препаратов пуст — добавьте в таблетницу или уберите карточку.", fontSize = 14.sp)
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                            card.candidates.forEach { med ->
                                                OutlinedButton(onClick = { cards = cards.mapIndexed { i, c -> if (i == idx && c is DraftCard.MedicationCard) c.copy(resolvedMedication = med, confirmed = true) else c } }) { Text(med.name, fontSize = 14.sp) }
                                            }
                                        }
                                    }
                                } else {
                                    Text("Препарат: ${card.resolvedMedication?.name}", fontSize = 16.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!card.needsClarification) {
                                        Button(onClick = { cards = cards.mapIndexed { i, c -> if (i == idx && c is DraftCard.MedicationCard) c.copy(confirmed = true) else c } }) { Text(if (card.confirmed) "Подтверждено" else "Верно") }
                                    }
                                    TextButton(onClick = { cards = cards.filterIndexed { i, _ -> i != idx } }) { Text("Убрать") }
                                }
                            }
                            is DraftCard.MeasurementCard -> {
                                val retro = if (card.source == MeasurementSource.RETROSPECTIVE) " (задним числом)" else ""
                                Text("Измерение давления$retro", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("${card.value1.toInt()} / ${card.value2?.toInt() ?: 0}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                card.thresholdWarning?.let { Text(it, fontSize = 14.sp, color = Color(0xFFB71C1C), fontWeight = FontWeight.SemiBold) }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { cards = cards.mapIndexed { i, c -> if (i == idx && c is DraftCard.MeasurementCard) c.copy(confirmed = true) else c } }) { Text(if (card.confirmed) "Подтверждено" else "Верно") }
                                    TextButton(onClick = { cards = cards.filterIndexed { i, _ -> i != idx } }) { Text("Убрать") }
                                }
                            }
                            is DraftCard.CaregiverMessageCard -> {
                                Text("Сообщение близким", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Текст: «${card.messageText}»", fontSize = 15.sp)
                                val warn = card.contradictionWarning
                                if (warn != null) {
                                    Text(warn, fontSize = 14.sp, color = Color(0xFFB71C1C), fontWeight = FontWeight.SemiBold)
                                    Button(onClick = { cards = cards.mapIndexed { i, c -> if (i == idx && c is DraftCard.CaregiverMessageCard) c.copy(includeMeasurements = true, confirmed = true) else c } }, modifier = Modifier.fillMaxWidth()) { Text("Добавить к сообщению показатели", fontSize = 14.sp) }
                                    OutlinedButton(onClick = { cards = cards.mapIndexed { i, c -> if (i == idx && c is DraftCard.CaregiverMessageCard) c.copy(includeMeasurements = false, confirmed = true) else c } }, modifier = Modifier.fillMaxWidth()) { Text("Отправить как есть", fontSize = 14.sp) }
                                    TextButton(onClick = { cards = cards.filterIndexed { i, _ -> i != idx } }, modifier = Modifier.fillMaxWidth()) { Text("Не отправлять", fontSize = 14.sp) }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { cards = cards.mapIndexed { i, c -> if (i == idx && c is DraftCard.CaregiverMessageCard) c.copy(confirmed = true) else c } }) { Text(if (card.confirmed) "Подтверждено" else "Верно") }
                                        TextButton(onClick = { cards = cards.filterIndexed { i, _ -> i != idx } }) { Text("Не отправлять") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val ready = DraftCardBuilder.canCommitAll(cards)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onCommit(cards) }, enabled = ready, modifier = Modifier.weight(1.4f).height(52.dp)) { Text("Записать подтверждённое", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(0.8f).height(52.dp)) { Text("Отмена", fontSize = 15.sp) }
            }
        }
    }
}
