package com.sovetchik.screen.settings

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.sovetchik.service.CallGuardAccessibilityService
import com.sovetchik.service.OtpNotificationListener

data class PermItem(val title: String, val desc: String, val source: String, val perm: String?, val granted: Boolean)

fun permissionState(ctx: Context): List<PermItem> {
    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    val notifOk = if (Build.VERSION.SDK_INT >= 33) has(Manifest.permission.POST_NOTIFICATIONS) else true
    return listOf(
        PermItem("RECORD_AUDIO — Микрофон", "Слушать разговор и распознавать опасные фразы; аудио не пишется, только поток в ОЗУ", "Онбординг", Manifest.permission.RECORD_AUDIO, has(Manifest.permission.RECORD_AUDIO)),
        PermItem("READ_PHONE_STATE — Состояние телефона", "Понимать, что идёт звонок, и включать защиту", "Онбординг", Manifest.permission.READ_PHONE_STATE, has(Manifest.permission.READ_PHONE_STATE)),
        PermItem("READ_CALL_LOG — Журнал звонков", "Номер звонящего и проверка, ответило ли доверенное лицо", "Онбординг", Manifest.permission.READ_CALL_LOG, has(Manifest.permission.READ_CALL_LOG)),
        PermItem("READ_CONTACTS — Контакты", "Понять, что номер — доверенный (свой человек), а не незнакомец", "Онбординг", Manifest.permission.READ_CONTACTS, has(Manifest.permission.READ_CONTACTS)),
        PermItem("SEND_SMS — Отправка СМС", "Авто-СМС доверенным лицам при тревоге и SOS", "Онбординг", Manifest.permission.SEND_SMS, has(Manifest.permission.SEND_SMS)),
        PermItem("POST_NOTIFICATIONS — Уведомления", "Тревога и статус защиты", "Онбординг", if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null, notifOk),
        PermItem("CALL_PHONE — Исходящие вызовы", "Автодозвон доверенному лицу по кнопке SOS", "Отдельно", Manifest.permission.CALL_PHONE, has(Manifest.permission.CALL_PHONE)),
        PermItem("ANSWER_PHONE_CALLS — Приём вызова", "Принять звонок и включить громкую при авто-защите", "Отдельно", Manifest.permission.ANSWER_PHONE_CALLS, has(Manifest.permission.ANSWER_PHONE_CALLS)),
        PermItem("SYSTEM_ALERT_WINDOW — Поверх окон", "Баннер предупреждения поверх экрана", "Особый доступ", null, Settings.canDrawOverlays(ctx)),
        PermItem("MODIFY_AUDIO_SETTINGS / WAKE_LOCK / FOREGROUND_SERVICE / INTERNET / VIBRATE", "Громкая связь, пробуждение экрана, работа в фоне, отправка сводки и вибросигнал", "Автоматически", null, true)
    )
}

fun isAccessibilityEnabled(ctx: Context): Boolean {
    val expected = ComponentName(ctx, CallGuardAccessibilityService::class.java).flattenToShortString()
    val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) || it.endsWith("CallGuardAccessibilityService") }
}

fun isNotificationListenerEnabled(ctx: Context): Boolean {
    val expected = ComponentName(ctx, OtpNotificationListener::class.java).flattenToString()
    val enabled = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners").orEmpty()
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) || it.endsWith("OtpNotificationListener") }
}

@Composable
fun PermissionsScreen(onBack: () -> Unit = {}) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val reqPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val items = remember(tick) { permissionState(ctx) }
    val accOk = remember(tick) { isAccessibilityEnabled(ctx) }
    val notifListenerOk = remember(tick) { isNotificationListenerEnabled(ctx) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp)) { Text("← Назад", fontSize = 17.sp) }
            Text("Разрешения и доступы", fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Разрешения приложения", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                items.forEach { item ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text((if (item.granted) "✅ " else "❌ ") + item.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("${item.desc} (${item.source})", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!item.granted) {
                            OutlinedButton(onClick = {
                                if (item.perm != null) reqPerm.launch(item.perm)
                                else runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            }) { Text("Дать") }
                        }
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("2. Специальные доступы", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text((if (accOk) "✅ " else "❌ ") + "Спецвозможности (защита при открытии банка в звонке)", fontSize = 15.sp, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Открыть") }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text((if (notifListenerOk) "✅ " else "❌ ") + "Доступ к уведомлениям (защита СМС-кодов)", fontSize = 15.sp, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Открыть") }
                }
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp)) { Text("Назад", fontSize = 20.sp) }
    }
}
