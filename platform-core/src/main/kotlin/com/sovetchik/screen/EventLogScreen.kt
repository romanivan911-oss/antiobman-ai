package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.common.EventRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EventLogScreen(events: List<EventRecord>, onBack: () -> Unit, onClear: () -> Unit) {
    val df = SimpleDateFormat("dd.MM HH:mm", Locale("ru"))
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Журнал событий", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        if (events.isEmpty()) {
            Text("Пока нет записей", fontSize = 20.sp)
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(events.reversed()) { ev ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${df.format(Date(ev.startedAt))} • ${ev.source}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            if (ev.notes.isNotEmpty()) Text(ev.notes.joinToString("; "), fontSize = 16.sp)
                            if (ev.actions.isNotEmpty()) Text(ev.actions.joinToString("; "), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Очистить журнал", fontSize = 18.sp) }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(60.dp)) { Text("Назад", fontSize = 20.sp) }
    }
}
