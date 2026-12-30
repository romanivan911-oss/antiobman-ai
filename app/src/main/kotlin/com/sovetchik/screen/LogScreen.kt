package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.AppState
import com.sovetchik.core.RiskLevel
import com.sovetchik.core.summary.SummaryBuilder

@Composable
fun LogScreen(state: AppState, onBack: () -> Unit, onClear: () -> Unit) {
    var showAllCalls by remember { mutableStateOf(false) }
    val visibleSessions = remember(state.sessions, showAllCalls) {
        val base = if (showAllCalls) {
            state.sessions
        } else {
            state.sessions.filter { it.level != RiskLevel.CALM || it.categoryIds.isNotEmpty() || it.phrases.isNotEmpty() }
        }
        base.reversed()
    }
    val hiddenCount = (state.sessions.size - visibleSessions.size).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Журнал проверок", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        if (state.sessions.isNotEmpty()) {
            OutlinedButton(
                onClick = { showAllCalls = !showAllCalls },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(
                    if (showAllCalls) "Показать только проверки и тревоги"
                    else if (hiddenCount > 0) "Показать все звонки (+$hiddenCount спокойных)"
                    else "Показаны все записи",
                    fontSize = 17.sp
                )
            }
        }
        if (visibleSessions.isEmpty()) {
            Text(
                if (state.sessions.isEmpty()) "Пока нет записей о разговорах"
                else "Подозрительных разговоров не зафиксировано",
                fontSize = 20.sp
            )
            Spacer(Modifier.weight(1f))
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(visibleSessions) { rec ->
                    val (badgeText, badgeColor) = when (rec.level) {
                        RiskLevel.HIGH -> "ОПАСНО" to Color(0xFFB71C1C)
                        RiskLevel.SUSPICIOUS -> "ПОДОЗРИТЕЛЬНО" to Color(0xFFE65100)
                        RiskLevel.ATTENTION -> "ВНИМАНИЕ" to Color(0xFFF57F17)
                        RiskLevel.CALM -> "СПОКОЙНО" to Color(0xFF1B5E20)
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(badgeText, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = badgeColor)
                            Text("Номер: ${rec.number}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("Время: ${SummaryBuilder.formatRuDate(rec.startedAt)} ${SummaryBuilder.formatRuTime(rec.startedAt)} (${SummaryBuilder.formatDuration(rec.durationSec)})", fontSize = 18.sp)
                            if (rec.phrases.isNotEmpty()) {
                                Text("Слова: ${rec.phrases.joinToString(", ")}", fontSize = 18.sp)
                            }
                            if (rec.actions.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Действия приложения:", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                rec.actions.forEach { act ->
                                    Text("• $act", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (state.sessions.isNotEmpty()) {
            OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Очистить журнал", fontSize = 20.sp)
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(64.dp)) {
            Text("Назад", fontSize = 20.sp)
        }
    }
}
