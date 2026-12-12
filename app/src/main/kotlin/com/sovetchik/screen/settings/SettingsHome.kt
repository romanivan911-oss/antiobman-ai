package com.sovetchik.screen.settings


import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsHome(
    sosEnabled: Boolean = true,
    onToggleSos: (Boolean) -> Unit = {},
    seniorGuardEnabled: Boolean = true,
    onToggleSeniorGuard: (Boolean) -> Unit = {},
    onTestFall: () -> Unit = {},
    onAiModel: () -> Unit = {},
    onWearable: () -> Unit = {},
    onCategories: () -> Unit = {},
    onCaregivers: () -> Unit = {},
    onPermissions: () -> Unit = {},
    onAccessibilityMic: () -> Unit = {},
    onNotificationAccess: () -> Unit = {},
    onHelp: () -> Unit = {},
    onTestAlert: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Настройки", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))

        Button(onClick = onCategories, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Категории и слова", fontSize = 20.sp)
        }
        Button(onClick = onCaregivers, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Близкие (опекуны)", fontSize = 20.sp)
        }
        if (false) {
            Button(onClick = onWearable, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
                Text("Умные часы и пульс", fontSize = 20.sp)
            }
        }
        Button(onClick = onAiModel, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Умный анализ (ИИ)", fontSize = 20.sp)
        }
        Button(onClick = onPermissions, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Разрешения телефона", fontSize = 20.sp)
        }
        Button(onClick = onAccessibilityMic, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Микрофон в звонке", fontSize = 20.sp)
        }
        Button(onClick = onNotificationAccess, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Защита СМС-кодов и ссылок", fontSize = 20.sp)
        }

        if (false) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Охрана 24/7: падение и Датчик жизни", fontSize = 18.sp, modifier = Modifier.weight(1f))
                    Switch(checked = seniorGuardEnabled, onCheckedChange = onToggleSeniorGuard)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Кнопка «ПОМОЩЬ (SOS)» на экране", fontSize = 18.sp, modifier = Modifier.weight(1f))
                Switch(checked = sosEnabled, onCheckedChange = onToggleSos)
            }
        }

        Button(onClick = onHelp, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Ответы на вопросы", fontSize = 20.sp)
        }
        if (false) {
            OutlinedButton(onClick = onTestFall, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
                Text("Тест падения (таймер 10 сек)", fontSize = 20.sp)
            }
        }
        OutlinedButton(onClick = onTestAlert, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Проверить тревогу звонка (тест)", fontSize = 20.sp)
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("На главный экран", fontSize = 20.sp)
        }
    }
}
