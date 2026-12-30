package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.sovetchik.core.AppState
import com.sovetchik.core.CONTACT_CALL_ACTION_TAG
import com.sovetchik.core.RiskLevel
import com.sovetchik.core.filterLogSessions
import com.sovetchik.core.isRoutineContactCall
import com.sovetchik.core.summary.SummaryBuilder
import com.sovetchik.platform.ContactsAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LogScreen(state: AppState, onBack: () -> Unit, onClear: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val contacts = remember(context) { ContactsAdapter(context) }
    var showAllCalls by remember { mutableStateOf(false) }
    var contactsVersion by remember { mutableIntStateOf(0) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var contactNamesByNumber by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    DisposableEffect(lifecycleOwner) {
        val lifeObs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(lifeObs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(lifeObs) }
    }

    DisposableEffect(contacts, resumeTick) {
        val observer = contacts.registerObserver { contactsVersion++ }
        onDispose { contacts.unregisterObserver(observer) }
    }

    LaunchedEffect(state.sessions, contactsVersion, resumeTick) {
        val contactNumbers = state.sessions.filter { it.isRoutineContactCall() }.map { it.number }.distinct()
        val resolved = withContext(Dispatchers.IO) {
            contacts.resolveContactNames(contactNumbers)
        }
        contactNamesByNumber = resolved
    }

    val visibleSessions = remember(state.sessions, showAllCalls) {
        filterLogSessions(state.sessions, showAllCalls)
    }
    val hiddenCount = remember(state.sessions) {
        (state.sessions.size - filterLogSessions(state.sessions, showAllCalls = false).size).coerceAtLeast(0)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Журнал проверок", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        if (hiddenCount > 0 || showAllCalls) {
            OutlinedButton(
                onClick = { showAllCalls = !showAllCalls },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(
                    if (showAllCalls) "Скрыть звонки с контактами"
                    else "Показать звонки с контактами (+$hiddenCount)",
                    fontSize = 17.sp
                )
            }
        }
        if (visibleSessions.isEmpty()) {
            Text(
                if (state.sessions.isEmpty()) "Пока нет записей о разговорах"
                else "Проверенных разговоров с незнакомцами пока нет",
                fontSize = 20.sp
            )
            Spacer(Modifier.weight(1f))
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(visibleSessions, key = { it.id }) { rec ->
                    val isContactCall = rec.isRoutineContactCall()
                    val resolvedName = contactNamesByNumber[rec.number]
                    val realActions = remember(rec.actions) { rec.actions.filter { it != CONTACT_CALL_ACTION_TAG } }

                    val (badgeText, badgeColor) = when (rec.level) {
                        RiskLevel.HIGH -> "ОПАСНО" to Color(0xFFB71C1C)
                        RiskLevel.SUSPICIOUS -> "ПОДОЗРИТЕЛЬНО" to Color(0xFFE65100)
                        RiskLevel.ATTENTION -> "ВНИМАНИЕ" to Color(0xFFF57F17)
                        RiskLevel.CALM -> "СПОКОЙНО" to Color(0xFF1B5E20)
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(badgeText, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = badgeColor)
                            if (resolvedName != null) {
                                Text("Контакт: $resolvedName", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                Text("Номер: ${rec.number}", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Text("Номер: ${rec.number}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("Время: ${SummaryBuilder.formatRuDate(rec.startedAt)} ${SummaryBuilder.formatRuTime(rec.startedAt)} (${SummaryBuilder.formatDuration(rec.durationSec)})", fontSize = 18.sp)
                            if (isContactCall) {
                                Text("Разговор с контактом — алармы отключены", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (rec.phrases.isNotEmpty()) {
                                Text("Слова: ${rec.phrases.joinToString(", ")}", fontSize = 18.sp)
                            }
                            if (realActions.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Действия приложения:", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                realActions.forEach { act ->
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
