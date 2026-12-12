package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Onboarding(onFinish: () -> Unit = {}) {
    var agreed by remember { mutableStateOf(true) }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text("Советник", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text(
            "Помощник во время телефонных разговоров. Подскажет, если собеседник просит код из СМС, деньги или доступ к телефону.",
            fontSize = 20.sp
        )
        Text("• Запись разговора никуда не сохраняется\n• Звонки не блокируются\n• Решение всегда за вами", fontSize = 20.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = agreed, onCheckedChange = { agreed = it })
            Spacer(Modifier.width(8.dp))
            Text("Понятно, включить помощника", fontSize = 20.sp)
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onFinish,
            enabled = agreed,
            modifier = Modifier.fillMaxWidth().height(64.dp)
        ) {
            Text("Начать работу", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
