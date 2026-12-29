package com.sovetchik.screen.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PhoneSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    fun openIntent(intent: Intent, fallback: Intent? = null) {
        val ok = runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
        if (!ok && fallback != null) runCatching { ctx.startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp)) { Text("← Назад", fontSize = 17.sp) }
            Text("Настройки телефона", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Button(onClick = { openIntent(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), appDetails) }, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Спец. возможности (звонок)", fontSize = 18.sp)
        }
        Button(onClick = { openIntent(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), appDetails) }, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Доступ к уведомлениям (СМС)", fontSize = 18.sp)
        }
        Button(onClick = { openIntent(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), appDetails) }, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Автозапуск и экономия батареи", fontSize = 18.sp)
        }
        Button(onClick = { openIntent(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")), appDetails) }, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Поверх других окон", fontSize = 18.sp)
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp)) { Text("Назад", fontSize = 20.sp) }
    }
}
