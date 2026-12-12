package com.sovetchik.screen

import androidx.compose.foundation.clickable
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
import com.sovetchik.core.health.HealthProfile
import com.sovetchik.core.health.HealthProfileCatalog
import com.sovetchik.core.store.HealthProfileStore

@Composable
fun ProfileSelectorScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var selected by remember { mutableStateOf(HealthProfileStore.getActiveProfiles(ctx)) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Профиль здоровья", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "Выберите один или несколько подходящих профилей — Оберег подстроит кнопки записи, напоминания и правила сообщений близким.",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(HealthProfileCatalog.all) { spec ->
                val isChecked = spec.profile in selected
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        val next = if (isChecked && selected.size > 1) selected - spec.profile else selected + spec.profile
                        selected = next
                        HealthProfileStore.setActiveProfiles(ctx, next)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isChecked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    val next = if (!checked && selected.size > 1) selected - spec.profile else selected + spec.profile
                                    selected = next
                                    HealthProfileStore.setActiveProfiles(ctx, next)
                                }
                            )
                            Text(spec.titleRu, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        }
                        Text("Записываем: ${spec.trackedSummaryRu}", fontSize = 14.sp)
                        Text("Напоминаем: ${spec.remindersRu.joinToString(", ")}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Близким: ${spec.caregiverAlertsSummaryRu}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Button(
            onClick = {
                HealthProfileStore.setActiveProfiles(ctx, selected)
                onDone()
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) { Text("Применить профиль (${selected.size})", fontSize = 19.sp, fontWeight = FontWeight.Bold) }
    }
}
